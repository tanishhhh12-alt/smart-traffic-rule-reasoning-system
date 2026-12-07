package com.strrs.ai;

import com.strrs.entity.Verdict;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Calibrated confidence = 100 * (0.35R + 0.30C + 0.20V + 0.15A), rounded to one decimal.
 * The model's self-reported certainty is never used directly.
 */
@Component
public class ConfidenceScorer {

    private static final double W_RETRIEVAL = 0.35;
    private static final double W_CITATION = 0.30;
    private static final double W_VERDICT = 0.20;
    private static final double W_AMBIGUITY = 0.15;

    public ConfidenceResult score(List<RetrievedRule> retrieved,
                                  double citationValidity,
                                  Verdict finalVerdict,
                                  Verdict symbolicVerdict,
                                  Ambiguity ambiguity) {
        double retrieval = retrievalStrength(retrieved);
        double citation = clamp(citationValidity);
        double verdict = verdictConsistency(finalVerdict, symbolicVerdict);
        double ambiguityFactor = ambiguity == null ? 0.3 : ambiguity.factor();

        double raw = 100.0 * (W_RETRIEVAL * retrieval
                + W_CITATION * citation
                + W_VERDICT * verdict
                + W_AMBIGUITY * ambiguityFactor);
        double score = Math.round(raw * 10.0) / 10.0;
        return new ConfidenceResult(
                score,
                band(score),
                round(retrieval),
                round(citation),
                round(verdict),
                round(ambiguityFactor),
                ambiguity == null ? Ambiguity.HIGH.name() : ambiguity.name()
        );
    }

    public double retrievalStrength(List<RetrievedRule> retrieved) {
        if (retrieved == null || retrieved.isEmpty()) {
            return 0.0;
        }
        double best = retrieved.get(0).relevance();
        double top = retrieved.stream().limit(3).mapToDouble(RetrievedRule::relevance).average().orElse(0.0);
        return clamp(0.6 * best + 0.4 * top);
    }

    public double verdictConsistency(Verdict finalVerdict, Verdict symbolicVerdict) {
        if (finalVerdict == null || symbolicVerdict == null) {
            return 0.55;
        }
        if (finalVerdict == symbolicVerdict) {
            return 1.0;
        }
        if (finalVerdict == Verdict.UNCERTAIN || symbolicVerdict == Verdict.UNCERTAIN) {
            return 0.55;
        }
        return 0.35;
    }

    public String band(double score) {
        if (score >= 80) {
            return "High";
        }
        if (score >= 60) {
            return "Medium";
        }
        return "Low";
    }

    public Ambiguity worst(Ambiguity first, Ambiguity second) {
        if (first == null) {
            return second == null ? Ambiguity.HIGH : second;
        }
        if (second == null) {
            return first;
        }
        return first.factor() <= second.factor() ? first : second;
    }

    private double clamp(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
