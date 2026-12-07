package com.strrs.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.strrs.ai.Ambiguity;
import com.strrs.ai.CitationVerifier;
import com.strrs.ai.ConfidenceResult;
import com.strrs.ai.ConfidenceScorer;
import com.strrs.ai.KeywordExtractor;
import com.strrs.ai.LlmAnswer;
import com.strrs.ai.LlmClient;
import com.strrs.ai.LlmClientRouter;
import com.strrs.ai.PromptBuilder;
import com.strrs.ai.RetrievedRule;
import com.strrs.ai.RuleRetriever;
import com.strrs.ai.ScenarioFacts;
import com.strrs.ai.SymbolicConclusion;
import com.strrs.ai.SymbolicReasoner;
import com.strrs.dto.AiDtos;
import com.strrs.dto.RuleDtos;
import com.strrs.entity.AiQueryHistory;
import com.strrs.entity.Feedback;
import com.strrs.entity.Penalty;
import com.strrs.entity.QueryRuleId;
import com.strrs.entity.QueryRuleMap;
import com.strrs.entity.TrafficRule;
import com.strrs.entity.TrafficSign;
import com.strrs.entity.User;
import com.strrs.entity.Verdict;
import com.strrs.entity.Violation;
import com.strrs.exception.BadRequestException;
import com.strrs.repository.AiQueryHistoryRepository;
import com.strrs.repository.PenaltyRepository;
import com.strrs.repository.QueryRuleMapRepository;
import com.strrs.repository.TrafficSignRepository;
import com.strrs.repository.ViolationRepository;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class ReasoningService {

    private static final Logger log = LoggerFactory.getLogger(ReasoningService.class);

    public static final String DISCLAIMER = "Educational guidance only. STRRS is not a substitute for official legal "
            + "advice, a challan decision, or a ruling by a court or traffic authority. Always verify the latest "
            + "gazette notification and any state-specific rule that applies to you.";

    private final KeywordExtractor keywordExtractor;
    private final RuleRetriever ruleRetriever;
    private final SymbolicReasoner symbolicReasoner;
    private final CitationVerifier citationVerifier;
    private final ConfidenceScorer confidenceScorer;
    private final PromptBuilder promptBuilder;
    private final LlmClientRouter llmClientRouter;
    private final AiQueryHistoryRepository historyRepository;
    private final ViolationRepository violationRepository;
    private final PenaltyRepository penaltyRepository;
    private final TrafficSignRepository signRepository;
    private final QueryRuleMapRepository queryRuleMapRepository;
    private final CurrentUserService currentUserService;
    private final ObjectMapper objectMapper;
    private final int maxRetries;

    public ReasoningService(KeywordExtractor keywordExtractor,
                            RuleRetriever ruleRetriever,
                            SymbolicReasoner symbolicReasoner,
                            CitationVerifier citationVerifier,
                            ConfidenceScorer confidenceScorer,
                            PromptBuilder promptBuilder,
                            LlmClientRouter llmClientRouter,
                            AiQueryHistoryRepository historyRepository,
                            ViolationRepository violationRepository,
                            PenaltyRepository penaltyRepository,
                            TrafficSignRepository signRepository,
                            QueryRuleMapRepository queryRuleMapRepository,
                            CurrentUserService currentUserService,
                            ObjectMapper objectMapper,
                            @Value("${strrs.ai.max-retries:1}") int maxRetries) {
        this.keywordExtractor = keywordExtractor;
        this.ruleRetriever = ruleRetriever;
        this.symbolicReasoner = symbolicReasoner;
        this.citationVerifier = citationVerifier;
        this.confidenceScorer = confidenceScorer;
        this.promptBuilder = promptBuilder;
        this.llmClientRouter = llmClientRouter;
        this.historyRepository = historyRepository;
        this.violationRepository = violationRepository;
        this.penaltyRepository = penaltyRepository;
        this.signRepository = signRepository;
        this.queryRuleMapRepository = queryRuleMapRepository;
        this.currentUserService = currentUserService;
        this.objectMapper = objectMapper;
        this.maxRetries = Math.max(0, Math.min(2, maxRetries));
    }

    @Transactional
    public AiDtos.ReasoningResponse ask(String scenario) {
        long started = System.currentTimeMillis();
        String normalizedInput = scenario == null ? "" : scenario.trim().replaceAll("\\s+", " ");
        if (normalizedInput.length() < 10) {
            throw new BadRequestException("Please describe the scenario in at least 10 characters");
        }
        if (normalizedInput.length() > 1000) {
            throw new BadRequestException("Scenario cannot exceed 1000 characters");
        }

        User user = currentUserService.requireUser();
        ScenarioFacts facts = keywordExtractor.extract(normalizedInput);

        List<RetrievedRule> retrieved = facts.outOfScope()
                ? List.of()
                : ruleRetriever.retrieve(facts);
        SymbolicConclusion symbolic = symbolicReasoner.reason(facts, retrieved);

        LlmRun llmRun = runLlmIfConfigured(facts, retrieved);
        Verdict verdict = llmRun.used ? llmRun.answerVerdict : symbolic.verdict();
        if (verdict == null) {
            verdict = symbolic.verdict();
        }

        List<ReasoningStepSource> stepSource = new ArrayList<>();
        List<String> exceptions = symbolic.exceptions();
        String correctAction = symbolic.correctAction();
        List<String> safety = symbolic.safetyRecommendations();
        Set<String> verifiedSections = new LinkedHashSet<>();
        double citationValidity = verdict == Verdict.UNCERTAIN ? 0.0 : (retrieved.isEmpty() ? 0.0 : 1.0);
        Ambiguity ambiguity = facts.ambiguity();
        boolean llmFallback = llmRun.fallback;
        String fallbackNotice = llmRun.notice;
        String modelName = "SYMBOLIC_ENGINE";

        if (llmRun.used) {
            CitationVerifier.VerificationResult verification =
                    citationVerifier.verify(llmRun.answer.applicableSections(), retrieved);
            if (verification.verifiedSections().isEmpty()) {
                llmFallback = true;
                verdict = symbolic.verdict();
                fallbackNotice = "The AI response did not cite a verified section from the retrieved rule set, so the "
                        + "deterministic symbolic answer is shown instead.";
            } else {
                verifiedSections.addAll(verification.verifiedSections());
                citationValidity = verdict == Verdict.UNCERTAIN ? 0.0 : verification.validity();
                modelName = llmRun.client.providerName() + ":" + llmRun.client.modelName();
                if (!verification.rejectedCitations().isEmpty()) {
                    String prefix = "Unverified citations were removed: "
                            + String.join(", ", verification.rejectedCitations()) + ". ";
                    fallbackNotice = fallbackNotice == null ? prefix : fallbackNotice + " " + prefix;
                }
                if (llmRun.answer.reasoningSteps() != null && !llmRun.answer.reasoningSteps().isEmpty()) {
                    for (LlmAnswer.Step step : llmRun.answer.reasoningSteps()) {
                        String section = sanitiseSection(step.rule(), retrieved, symbolic);
                        stepSource.add(new ReasoningStepSource(
                                step.step(),
                                blankTo(step.fact(), "The scenario fact was considered."),
                                section,
                                blankTo(step.condition(), "The rule condition was applied."),
                                blankTo(step.inference(), "The rule was applied to the facts.")
                        ));
                    }
                }
                if (llmRun.answer.exceptions() != null && !llmRun.answer.exceptions().isEmpty()) {
                    exceptions = cleanList(llmRun.answer.exceptions());
                }
                if (llmRun.answer.correctAction() != null && !llmRun.answer.correctAction().isBlank()) {
                    correctAction = llmRun.answer.correctAction().trim();
                }
                if (llmRun.answer.safetyRecommendations() != null
                        && !llmRun.answer.safetyRecommendations().isEmpty()) {
                    safety = cleanList(llmRun.answer.safetyRecommendations());
                }
                Ambiguity llmAmbiguity = parseAmbiguity(llmRun.answer.selfAssessedAmbiguity());
                ambiguity = confidenceScorer.worst(facts.ambiguity(), llmAmbiguity);
                verdict = llmRun.answerVerdict;
            }
        }

        List<TrafficRule> applicable = applicableRules(facts, retrieved, symbolic, verifiedSections);
        List<PenaltyViewSource> penaltySources = penaltySources(applicable, facts, verdict);
        List<TrafficSign> signs = relatedSigns(applicable, retrieved);

        List<AiDtos.ReasoningStep> reasoningSteps = stepSource.isEmpty()
                ? symbolic.steps()
                : stepSource.stream()
                        .sorted(Comparator.comparingInt(ReasoningStepSource::order))
                        .map(s -> new AiDtos.ReasoningStep(
                                s.order(), s.fact(), s.rule(), s.condition(), s.inference()))
                        .toList();

        ConfidenceResult confidence = confidenceScorer.score(
                retrieved,
                citationValidity,
                verdict,
                symbolic.verdict(),
                ambiguity
        );

        long latencyMs = Math.max(0, System.currentTimeMillis() - started);
        AiDtos.ExtractedFacts factDto = new AiDtos.ExtractedFacts(
                facts.vehicleType(),
                facts.signalState(),
                facts.emergencyContext(),
                facts.locationType(),
                new ArrayList<>(facts.actions()),
                facts.keywords(),
                facts.ambiguity().name(),
                facts.primaryCategory()
        );

        List<AiDtos.PenaltyView> penalties = penaltySources.stream()
                .map(PenaltyViewSource::view)
                .toList();
        AiDtos.PenaltyView primaryPenalty = penalties.isEmpty() ? null : penalties.get(0);
        List<AiDtos.SignView> signViews = signs.stream().map(this::toSignView).toList();

        AiQueryHistory history = new AiQueryHistory();
        history.setUser(user);
        history.setScenarioText(normalizedInput);
        history.setResponseJson("{}");
        history.setVerdict(verdict);
        history.setConfidenceScore(BigDecimal.valueOf(confidence.score()));
        history.setModelName(modelName);
        history.setLatencyMs((int) latencyMs);
        history = historyRepository.save(history);

        AiDtos.ReasoningResponse response = new AiDtos.ReasoningResponse(
                history.getId(),
                normalizedInput,
                factDto,
                verdict.name(),
                confidence.score(),
                confidence.band(),
                new AiDtos.ConfidenceBreakdown(
                        confidence.retrievalStrength(),
                        confidence.citationValidity(),
                        confidence.verdictConsistency(),
                        confidence.ambiguityFactor(),
                        confidence.ambiguity()
                ),
                applicable.stream().map(rule -> toRuleRef(rule, retrieved)).toList(),
                reasoningSteps,
                exceptions,
                penalties,
                primaryPenalty,
                correctAction,
                safety,
                signViews,
                modelName,
                (int) latencyMs,
                facts.outOfScope(),
                llmFallback,
                fallbackNotice,
                symbolic.suggestions(),
                DISCLAIMER,
                history.getCreatedAt() == null ? LocalDateTime.now() : history.getCreatedAt()
        );

        try {
            history.setResponseJson(objectMapper.writeValueAsString(response));
        } catch (Exception ex) {
            throw new IllegalStateException("Could not store the reasoning response", ex);
        }
        historyRepository.save(history);
        saveRuleMap(history.getId(), applicable, retrieved);
        return response;
    }

    private LlmRun runLlmIfConfigured(ScenarioFacts facts, List<RetrievedRule> retrieved) {
        Optional<LlmClient> clientOptional = llmClientRouter.active();
        if (clientOptional.isEmpty() || facts.outOfScope() || retrieved.isEmpty()) {
            return LlmRun.notUsed();
        }
        LlmClient client = clientOptional.get();
        String systemPrompt = promptBuilder.buildSystemPrompt(retrieved);
        String userPrompt = promptBuilder.buildUserPrompt(facts, facts.original());

        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            try {
                String raw = client.complete(systemPrompt, userPrompt);
                LlmAnswer answer = parseAnswer(raw);
                Verdict verdict = parseVerdict(answer.verdict());
                if (verdict == null) {
                    throw new IllegalArgumentException("The AI response did not contain a valid verdict");
                }
                if (answer.applicableSections() == null || answer.applicableSections().isEmpty()) {
                    throw new IllegalArgumentException("The AI response did not cite an applicable section");
                }
                return new LlmRun(true, false, null, client, answer, verdict);
            } catch (Exception ex) {
                log.info("LLM attempt {} of {} failed: {}", attempt + 1, maxRetries + 1, ex.getMessage());
            }
        }
        return new LlmRun(false, true,
                "The optional AI provider was unavailable or returned an invalid response. "
                        + "The deterministic symbolic engine and verified database rules were used instead.",
                client, null, null);
    }

    private LlmAnswer parseAnswer(String raw) throws Exception {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Empty AI response");
        }
        String cleaned = raw.replace("```json", "").replace("```", "").trim();
        int start = cleaned.indexOf('{');
        int end = cleaned.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new IllegalArgumentException("No JSON object found in AI response");
        }
        return objectMapper.readValue(cleaned.substring(start, end + 1), LlmAnswer.class);
    }

    private Verdict parseVerdict(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Verdict.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private Ambiguity parseAmbiguity(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Ambiguity.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return Ambiguity.MEDIUM;
        }
    }

    private String sanitiseSection(String section, List<RetrievedRule> retrieved, SymbolicConclusion symbolic) {
        if (section == null || section.isBlank()) {
            return primarySection(retrieved, symbolic);
        }
        return citationVerifier.isKnownSection(section, retrieved)
                ? section.replaceAll("(?i)section", "").trim()
                : primarySection(retrieved, symbolic);
    }

    private String primarySection(List<RetrievedRule> retrieved, SymbolicConclusion symbolic) {
        if (!symbolic.applicableRules().isEmpty()) {
            return symbolic.applicableRules().get(0).getSectionNo();
        }
        return retrieved.isEmpty() ? "-" : retrieved.get(0).rule().getSectionNo();
    }

    private List<TrafficRule> applicableRules(ScenarioFacts facts, List<RetrievedRule> retrieved,
                                              SymbolicConclusion symbolic, Set<String> verifiedSections) {
        LinkedHashMap<Long, TrafficRule> rules = new LinkedHashMap<>();
        if (!verifiedSections.isEmpty()) {
            retrieved.stream()
                    .filter(r -> verifiedSections.contains(r.rule().getSectionNo()))
                    .forEach(r -> rules.putIfAbsent(r.rule().getId(), r.rule()));
        }
        symbolic.applicableRules().forEach(rule -> rules.putIfAbsent(rule.getId(), rule));
        if (rules.isEmpty()) {
            retrieved.stream().limit(2).forEach(r -> rules.putIfAbsent(r.rule().getId(), r.rule()));
        }
        return rules.values().stream().limit(4).toList();
    }

    private List<PenaltyViewSource> penaltySources(List<TrafficRule> applicable, ScenarioFacts facts,
                                                   Verdict verdict) {
        if (verdict != Verdict.ILLEGAL && verdict != Verdict.CONDITIONAL) {
            return List.of();
        }
        List<Long> ruleIds = applicable.stream().map(TrafficRule::getId).toList();
        if (ruleIds.isEmpty()) {
            return List.of();
        }
        List<Violation> violations = violationRepository.findByRuleIdIn(ruleIds);
        if (violations.isEmpty()) {
            return List.of();
        }
        Map<Long, Integer> ruleOrder = new LinkedHashMap<>();
        for (int i = 0; i < applicable.size(); i++) {
            ruleOrder.put(applicable.get(i).getId(), i);
        }
        violations.sort(Comparator.comparingInt(v -> ruleOrder.getOrDefault(v.getRule().getId(), 99)));

        List<Violation> selected = violations.stream()
                .filter(v -> matchesAction(v.getName(), facts.actions()))
                .toList();
        if (selected.isEmpty()) {
            TrafficRule primary = applicable.get(0);
            selected = violations.stream()
                    .filter(v -> v.getRule().getId().equals(primary.getId()))
                    .limit(1)
                    .toList();
        }
        if (selected.isEmpty()) {
            selected = violations.stream().limit(1).toList();
        }

        List<Long> violationIds = selected.stream().map(Violation::getId).toList();
        Map<Long, List<Penalty>> byViolation = new LinkedHashMap<>();
        for (Penalty penalty : penaltyRepository.findByViolationIdIn(violationIds)) {
            byViolation.computeIfAbsent(penalty.getViolation().getId(), k -> new ArrayList<>()).add(penalty);
        }

        List<PenaltyViewSource> result = new ArrayList<>();
        for (Violation violation : selected) {
            List<Penalty> choices = byViolation.getOrDefault(violation.getId(), List.of());
            if (choices.isEmpty()) {
                continue;
            }
            Penalty chosen = choosePenalty(choices, facts.vehicleType());
            result.add(new PenaltyViewSource(toPenaltyView(chosen)));
            if (result.size() >= 3) {
                break;
            }
        }
        return result;
    }

    private Penalty choosePenalty(List<Penalty> penalties, String vehicleType) {
        String wanted = vehicleType == null ? "ALL" : vehicleType;
        return penalties.stream()
                .filter(p -> p.getVehicleType().equalsIgnoreCase(wanted))
                .findFirst()
                .orElseGet(() -> penalties.stream()
                        .filter(p -> "ALL".equalsIgnoreCase(p.getVehicleType()))
                        .findFirst()
                        .orElse(penalties.get(0)));
    }

    private boolean matchesAction(String violationName, Set<String> actions) {
        if (violationName == null || actions.isEmpty()) {
            return false;
        }
        String name = violationName.toLowerCase(Locale.ROOT);
        for (String action : actions) {
            boolean match = switch (action) {
                case "CROSSED_SIGNAL" -> name.contains("signal") || name.contains("red light");
                case "SPEEDING" -> name.contains("speed");
                case "NO_HELMET" -> name.contains("helmet");
                case "NO_SEATBELT" -> name.contains("seat belt") || name.contains("seatbelt");
                case "DRINK_DRIVING" -> name.contains("drunk") || name.contains("drink") || name.contains("alcohol");
                case "WRONG_SIDE" -> name.contains("wrong side") || name.contains("dangerous");
                case "NO_GIVE_WAY" -> name.contains("emergency") || name.contains("give way");
                case "MOBILE_USE" -> name.contains("mobile") || name.contains("dangerous");
                case "TRIPLE_RIDING" -> name.contains("pillion") || name.contains("triple");
                case "NO_INSURANCE" -> name.contains("insurance");
                case "NO_LICENCE" -> name.contains("licence") || name.contains("license");
                case "DANGEROUS_PARKING" -> name.contains("parking");
                case "ZEBRA_VIOLATION" -> name.contains("zebra") || name.contains("pedestrian");
                case "HORN" -> name.contains("horn");
                case "DANGEROUS_DRIVING" -> name.contains("dangerous");
                default -> false;
            };
            if (match) {
                return true;
            }
        }
        return false;
    }

    private List<TrafficSign> relatedSigns(List<TrafficRule> applicable, List<RetrievedRule> retrieved) {
        List<Long> ids = new ArrayList<>(applicable.stream().map(TrafficRule::getId).toList());
        if (ids.isEmpty()) {
            ids = retrieved.stream().limit(3).map(r -> r.rule().getId()).toList();
        }
        if (ids.isEmpty()) {
            return List.of();
        }
        return signRepository.findByRuleIdIn(ids).stream().limit(6).toList();
    }

    private AiDtos.PenaltyView toPenaltyView(Penalty penalty) {
        Violation violation = penalty.getViolation();
        return new AiDtos.PenaltyView(
                penalty.getId(),
                violation.getId(),
                violation.getName(),
                violation.getSeverity().name(),
                penalty.getVehicleType(),
                penalty.getFirstOffenceFine(),
                penalty.getRepeatOffenceFine(),
                penalty.getImprisonment(),
                penalty.getLicenceAction(),
                penalty.getNotes(),
                violation.getRule().getSectionNo(),
                violation.getRule().getTitle()
        );
    }

    private AiDtos.SignView toSignView(TrafficSign sign) {
        TrafficRule rule = sign.getRule();
        return new AiDtos.SignView(
                sign.getId(),
                sign.getName(),
                sign.getCategory().name(),
                sign.getMeaning(),
                sign.getImageUrl(),
                rule == null ? null : rule.getId(),
                rule == null ? null : rule.getSectionNo()
        );
    }

    private RuleDtos.RuleRef toRuleRef(TrafficRule rule, List<RetrievedRule> retrieved) {
        double relevance = retrieved.stream()
                .filter(r -> r.rule().getId().equals(rule.getId()))
                .mapToDouble(RetrievedRule::relevance)
                .findFirst()
                .orElse(0.5);
        return new RuleDtos.RuleRef(
                rule.getId(),
                rule.getActName(),
                rule.getSectionNo(),
                rule.getTitle(),
                rule.getCategory(),
                rule.getDescription(),
                rule.getLegalText(),
                rule.getExceptions(),
                rule.getSourceUrl(),
                relevance
        );
    }

    private void saveRuleMap(Long queryId, List<TrafficRule> applicable, List<RetrievedRule> retrieved) {
        Set<Long> saved = new LinkedHashSet<>();
        for (TrafficRule rule : applicable) {
            if (saved.add(rule.getId())) {
                double relevance = retrieved.stream()
                        .filter(r -> r.rule().getId().equals(rule.getId()))
                        .mapToDouble(RetrievedRule::relevance)
                        .findFirst()
                        .orElse(0.5);
                queryRuleMapRepository.save(new QueryRuleMap(
                        new QueryRuleId(queryId, rule.getId()),
                        BigDecimal.valueOf(Math.round(relevance * 1000.0) / 10.0)
                ));
            }
        }
    }

    private List<String> cleanList(Collection<String> values) {
        return values.stream()
                .filter(v -> v != null && !v.isBlank())
                .map(String::trim)
                .limit(8)
                .toList();
    }

    private String blankTo(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private record LlmRun(
            boolean used,
            boolean fallback,
            String notice,
            LlmClient client,
            LlmAnswer answer,
            Verdict answerVerdict
    ) {
        static LlmRun notUsed() {
            return new LlmRun(false, false, null, null, null, null);
        }
    }

    private record ReasoningStepSource(int order, String fact, String rule, String condition, String inference) {
    }

    private record PenaltyViewSource(AiDtos.PenaltyView view) {
    }
}
