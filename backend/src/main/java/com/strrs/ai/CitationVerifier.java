package com.strrs.ai;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ensures a response can cite only sections that exist in the retrieved,
 * active database rule set. Hallucinated citations are removed.
 */
@Component
public class CitationVerifier {

    private static final Pattern SECTION_PATTERN = Pattern.compile(
            "(?i)(?:section|sec\\.?|s\\.?)\\s*([0-9]{1,3}\\s*[A-Za-z]?)");

    public VerificationResult verify(Collection<String> cited, List<RetrievedRule> retrieved) {
        if (cited == null || cited.isEmpty()) {
            return new VerificationResult(Set.of(), 0.0, List.of());
        }
        Set<String> available = new LinkedHashSet<>();
        for (RetrievedRule rule : retrieved) {
            available.add(rule.rule().getSectionNo().toLowerCase(Locale.ROOT));
        }

        Set<String> verified = new LinkedHashSet<>();
        List<String> rejected = new ArrayList<>();
        int matches = 0;
        for (String citation : cited) {
            String canonical = canonicalSection(citation);
            String matched = available.stream()
                    .filter(section -> matches(section, canonical))
                    .findFirst()
                    .orElse(null);
            if (matched != null) {
                matches++;
                retrieved.stream()
                        .filter(r -> r.rule().getSectionNo().equalsIgnoreCase(matched))
                        .findFirst()
                        .ifPresent(r -> verified.add(r.rule().getSectionNo()));
            } else {
                rejected.add(citation);
            }
        }
        double validity = cited.isEmpty() ? 0.0 : (double) matches / cited.size();
        return new VerificationResult(verified, round(validity), rejected);
    }

    public boolean isKnownSection(String sectionNo, List<RetrievedRule> retrieved) {
        return retrieved.stream().anyMatch(r -> matches(r.rule().getSectionNo(), canonicalSection(sectionNo)));
    }

    private String canonicalSection(String value) {
        if (value == null) {
            return "";
        }
        Matcher matcher = SECTION_PATTERN.matcher(value);
        if (matcher.find()) {
            return matcher.group(1).replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
        }
        return value.toLowerCase(Locale.ROOT)
                .replaceAll("(?i)section|sec\\.?|s\\.?", "")
                .replaceAll("[^a-z0-9]", "");
    }

    private boolean matches(String available, String canonical) {
        String cleanAvailable = available.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        if (cleanAvailable.equals(canonical)) {
            return true;
        }
        return canonical.matches(".*(?<![0-9])" + Pattern.quote(cleanAvailable) + "(?![0-9]).*");
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    public record VerificationResult(Set<String> verifiedSections, double validity, List<String> rejectedCitations) {
    }
}
