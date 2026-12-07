package com.strrs.ai;

public record ConfidenceResult(
        double score,
        String band,
        double retrievalStrength,
        double citationValidity,
        double verdictConsistency,
        double ambiguityFactor,
        String ambiguity
) {
}
