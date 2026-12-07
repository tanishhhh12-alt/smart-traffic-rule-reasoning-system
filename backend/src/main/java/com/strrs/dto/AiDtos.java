package com.strrs.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class AiDtos {

    private AiDtos() {
    }

    public record AskRequest(
            @NotBlank(message = "Scenario is required")
            @Size(min = 10, max = 1000, message = "Scenario must be between 10 and 1000 characters")
            String scenario
    ) {
    }

    public record ExtractedFacts(
            String vehicleType,
            String signalState,
            String emergencyContext,
            String locationType,
            List<String> actions,
            List<String> keywords,
            String ambiguity,
            String primaryCategory
    ) {
    }

    public record ConfidenceBreakdown(
            double retrievalStrength,
            double citationValidity,
            double verdictConsistency,
            double ambiguityFactor,
            String ambiguity
    ) {
    }

    public record ReasoningStep(
            int step,
            String fact,
            String rule,
            String condition,
            String inference
    ) {
    }

    public record PenaltyView(
            Long id,
            Long violationId,
            String violationName,
            String severity,
            String vehicleType,
            BigDecimal firstOffenceFine,
            BigDecimal repeatOffenceFine,
            String imprisonment,
            String licenceAction,
            String notes,
            String ruleSection,
            String ruleTitle
    ) {
    }

    public record SignView(
            Long id,
            String name,
            String category,
            String meaning,
            String imageUrl,
            Long ruleId,
            String ruleSection
    ) {
    }

    public record ReasoningResponse(
            Long id,
            String scenarioText,
            ExtractedFacts facts,
            String verdict,
            double confidenceScore,
            String confidenceBand,
            ConfidenceBreakdown confidenceBreakdown,
            List<RuleDtos.RuleRef> applicableRules,
            List<ReasoningStep> reasoningSteps,
            List<String> exceptions,
            List<PenaltyView> penalties,
            PenaltyView primaryPenalty,
            String correctAction,
            List<String> safetyRecommendations,
            List<SignView> relatedSigns,
            String modelName,
            int latencyMs,
            boolean outOfScope,
            boolean llmFallback,
            String fallbackNotice,
            List<String> suggestions,
            String disclaimer,
            LocalDateTime createdAt
    ) {
    }

    public record HistoryItem(
            Long id,
            String scenarioText,
            String verdict,
            double confidenceScore,
            String category,
            String vehicleType,
            String modelName,
            int latencyMs,
            LocalDateTime createdAt
    ) {
    }
}
