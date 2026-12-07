package com.strrs.ai;

import com.strrs.entity.TrafficRule;
import com.strrs.repository.TrafficRuleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Deterministic retrieval combining symbolic predicate matching, keyword
 * coverage and (on MySQL) a FULLTEXT candidate set. It intentionally works
 * over a small curated rule base so it is fast and memory-light.
 */
@Component
public class RuleRetriever {

    private static final Logger log = LoggerFactory.getLogger(RuleRetriever.class);

    private final TrafficRuleRepository ruleRepository;
    private final int topK;
    private final boolean mysql;

    public RuleRetriever(TrafficRuleRepository ruleRepository,
                         @Value("${strrs.ai.top-k:5}") int topK,
                         @Value("${spring.datasource.url:}") String datasourceUrl) {
        this.ruleRepository = ruleRepository;
        this.topK = Math.max(1, Math.min(10, topK));
        this.mysql = datasourceUrl != null && datasourceUrl.startsWith("jdbc:mysql");
    }

    public List<RetrievedRule> retrieve(ScenarioFacts facts) {
        List<TrafficRule> all = ruleRepository.findByActiveTrueOrderByIdAsc();
        if (all.isEmpty()) {
            return List.of();
        }

        Map<Long, TrafficRule> candidates = new LinkedHashMap<>();
        all.forEach(rule -> candidates.put(rule.getId(), rule));

        if (mysql && !facts.normalized().isBlank()) {
            try {
                for (TrafficRule rule : ruleRepository.fullTextSearch(facts.normalized())) {
                    candidates.putIfAbsent(rule.getId(), rule);
                }
            } catch (RuntimeException ex) {
                log.debug("FULLTEXT retrieval unavailable, using keyword fallback: {}", ex.getMessage());
            }
        }

        List<RetrievedRule> scored = new ArrayList<>();
        for (TrafficRule rule : candidates.values()) {
            double score = score(rule, facts);
            if (score > 0.08) {
                scored.add(new RetrievedRule(rule, round(score)));
            }
        }
        scored.sort(Comparator.comparingDouble(RetrievedRule::relevance).reversed()
                .thenComparing(r -> r.rule().getId()));

        List<RetrievedRule> result = new ArrayList<>(scored.stream().limit(topK).toList());
        ensureEmergencyRule(result, candidates, facts);
        return result.stream()
                .sorted(Comparator.comparingDouble(RetrievedRule::relevance).reversed())
                .toList();
    }

    private void ensureEmergencyRule(List<RetrievedRule> result, Map<Long, TrafficRule> candidates,
                                     ScenarioFacts facts) {
        if (!facts.hasEmergencyContext()) {
            return;
        }
        boolean present = result.stream().anyMatch(r -> "EMERGENCY".equals(r.rule().getCategory()));
        if (present) {
            return;
        }
        candidates.values().stream()
                .filter(r -> "EMERGENCY".equals(r.getCategory()))
                .findFirst()
                .ifPresent(rule -> result.add(new RetrievedRule(rule, 0.55)));
    }

    private double score(TrafficRule rule, ScenarioFacts facts) {
        String haystack = (rule.getSectionNo() + " " + rule.getTitle() + " " + rule.getDescription() + " "
                + nullSafe(rule.getKeywords()) + " " + rule.getCategory() + " " + nullSafe(rule.getExceptions()))
                .toLowerCase(Locale.ROOT);

        double score = 0.0;
        int matched = 0;
        for (String keyword : facts.keywords()) {
            if (keyword.length() < 2) {
                continue;
            }
            if (haystack.contains(keyword)) {
                score += keyword.contains(" ") ? 0.16 : 0.09;
                matched++;
                if (matched >= 6) {
                    break;
                }
            }
        }
        score = Math.min(0.48, score);

        if (rule.getCategory().equalsIgnoreCase(facts.primaryCategory())) {
            score += 0.30;
        }

        Set<String> actions = facts.actions();
        if (actions.contains("CROSSED_SIGNAL")) {
            if ("SIGNAL".equals(rule.getCategory())) {
                score += 0.34;
            }
            if (haystack.contains("red light") || haystack.contains("signal")) {
                score += 0.08;
            }
        }
        if (actions.contains("NO_GIVE_WAY") && "EMERGENCY".equals(rule.getCategory())) {
            score += 0.36;
        }
        if (actions.contains("SPEEDING") && "SPEED".equals(rule.getCategory())) {
            score += 0.24;
        }
        if ((actions.contains("NO_HELMET") || actions.contains("NO_SEATBELT")) && "SAFETY".equals(rule.getCategory())) {
            score += 0.24;
        }
        if (actions.contains("DRINK_DRIVING") && "SAFETY".equals(rule.getCategory())
                && haystack.contains("drunk")) {
            score += 0.30;
        }
        if (actions.contains("DANGEROUS_PARKING") && "PARKING".equals(rule.getCategory())) {
            score += 0.26;
        }
        if ((actions.contains("NO_LICENCE") || actions.contains("NO_INSURANCE")) && "LICENCE".equals(rule.getCategory())) {
            score += 0.20;
        }

        if (facts.hasEmergencyContext() && "EMERGENCY".equals(rule.getCategory())) {
            score += 0.30;
        }
        if (facts.hasPoliceDirection() && haystack.contains("police")) {
            score += 0.10;
        }
        if (facts.hasSignalMalfunction() && haystack.contains("malfunction")) {
            score += 0.10;
        }
        if ("ZEBRA_CROSSING".equals(facts.locationType()) && haystack.contains("zebra")) {
            score += 0.12;
        }
        if ("SCHOOL_ZONE".equals(facts.locationType()) && haystack.contains("school")) {
            score += 0.12;
        }

        return Math.max(0.0, Math.min(0.98, score));
    }

    private String nullSafe(String value) {
        return value == null ? "" : value;
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
