package com.strrs.ai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record LlmAnswer(
        List<String> facts,
        @JsonProperty("applicable_sections") List<String> applicableSections,
        @JsonProperty("reasoning_steps") List<Step> reasoningSteps,
        List<String> exceptions,
        String verdict,
        @JsonProperty("correct_action") String correctAction,
        @JsonProperty("safety_recommendations") List<String> safetyRecommendations,
        @JsonProperty("self_assessed_ambiguity") String selfAssessedAmbiguity
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Step(
            int step,
            String fact,
            String rule,
            String condition,
            String inference
    ) {
    }
}
