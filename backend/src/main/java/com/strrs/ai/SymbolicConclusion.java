package com.strrs.ai;

import com.strrs.dto.AiDtos.ReasoningStep;
import com.strrs.entity.TrafficRule;
import com.strrs.entity.Verdict;

import java.util.List;

public record SymbolicConclusion(
        Verdict verdict,
        List<ReasoningStep> steps,
        List<String> exceptions,
        String correctAction,
        List<String> safetyRecommendations,
        List<TrafficRule> applicableRules,
        String rationale,
        List<String> suggestions
) {
}
