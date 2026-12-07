package com.strrs.ai;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Converts a free-text traffic scenario into deterministic symbolic facts.
 * No model, GPU or network call is required.
 */
@Component
public class KeywordExtractor {

    private static final Set<String> STOPWORDS = Set.of(
            "a", "an", "the", "i", "me", "my", "we", "our", "you", "your", "he", "she", "it", "they",
            "was", "were", "is", "are", "am", "be", "been", "being", "do", "did", "does", "have", "had",
            "has", "will", "would", "can", "could", "should", "may", "might", "must", "to", "of", "in",
            "on", "at", "for", "with", "without", "by", "from", "as", "and", "or", "but", "so", "because",
            "while", "when", "there", "here", "this", "that", "these", "those", "then", "than", "just",
            "very", "also", "not", "no", "if", "about", "into", "through", "behind", "near", "before",
            "after", "up", "down", "out", "over", "under", "again", "once", "only", "other", "some",
            "any", "all", "both", "each", "more", "most", "such", "own", "same", "too", "now", "please"
    );

    private static final Set<String> DOMAIN_TERMS = Set.of(
            "traffic", "road", "street", "vehicle", "drive", "driving", "driver", "signal", "light",
            "red", "green", "yellow", "amber", "zebra", "crossing", "pedestrian", "junction",
            "intersection", "highway", "expressway", "speed", "overspeed", "speeding", "helmet",
            "seatbelt", "seat", "belt", "licence", "license", "insurance", "insured", "parking",
            "parked", "ambulance", "police", "emergency", "drunk", "alcohol", "mobile", "phone",
            "lane", "horn", "pillion", "triple", "roundabout", "challan", "fine", "penalty", "section",
            "motor", "act", "rule", "bike", "motorcycle", "scooter", "car", "truck", "lorry", "bus",
            "auto", "rickshaw", "taxi", "cab", "stop", "one-way", "wrong", "side"
    );

    private static final Set<String> UNRELATED_TOPICS = Set.of(
            "capital", "france", "paris", "weather", "recipe", "cricket", "football", "movie", "cinema",
            "stock", "share", "market", "python", "javascript", "programming", "mathematics", "physics",
            "history", "president", "prime", "minister", "election", "constitution", "exam", "result"
    );

    private static final Set<String> KEY_PHRASES = Set.of(
            "red light", "green light", "yellow light", "amber light", "traffic signal", "stop line",
            "seat belt", "seatbelt", "no helmet", "without helmet", "helmet", "wrong side", "one way",
            "one-way", "zebra crossing", "pedestrian crossing", "no parking", "give way",
            "emergency vehicle", "ambulance", "police officer", "traffic police", "mobile phone",
            "triple riding", "drunk driving", "drink driving", "speed limit", "school zone",
            "roundabout", "highway", "expressway", "insurance", "licence", "license"
    );

    public ScenarioFacts extract(String rawScenario) {
        String original = rawScenario == null ? "" : rawScenario.trim();
        String text = original.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        String compact = " " + text + " ";

        String vehicleType = vehicleType(text);
        String signalState = signalState(text);
        String emergencyContext = emergencyContext(text);
        String locationType = locationType(text);
        boolean necessityClaim = containsAny(text, "to save a life", "medical emergency", "rushing to hospital",
                "life threatening", "genuine emergency", "had to", "necessary to", "no other option");
        boolean complianceIndicated = containsAny(text, "stopped at", "obeyed", "wore a helmet",
                "wearing a helmet", "wearing a seat belt", "seat belt on", "within the speed limit",
                "was on green", "green signal", "waited for the green", "followed the rule");

        LinkedHashSet<String> actions = detectActions(text);
        String primaryCategory = primaryCategory(actions, signalState, locationType);

        List<String> keywords = keywords(text);
        List<String> domainSignals = DOMAIN_TERMS.stream().filter(compact::contains).sorted().toList();

        boolean unrelated = UNRELATED_TOPICS.stream().anyMatch(compact::contains);
        boolean outOfScope = domainSignals.isEmpty()
                || (unrelated && actions.isEmpty() && !complianceIndicated && signalState.equals("NONE"));

        Ambiguity ambiguity;
        if (actions.isEmpty() && !complianceIndicated) {
            ambiguity = Ambiguity.HIGH;
        } else if (actions.size() > 1 || !"NONE".equals(emergencyContext) || necessityClaim
                || "UNKNOWN".equals(vehicleType)) {
            ambiguity = Ambiguity.MEDIUM;
        } else {
            ambiguity = Ambiguity.LOW;
        }

        return new ScenarioFacts(
                original,
                text,
                vehicleType,
                signalState,
                emergencyContext,
                locationType,
                actions,
                keywords,
                ambiguity,
                primaryCategory,
                outOfScope,
                complianceIndicated,
                necessityClaim,
                domainSignals
        );
    }

    private LinkedHashSet<String> detectActions(String text) {
        LinkedHashSet<String> actions = new LinkedHashSet<>();

        boolean redSignalCrossed = (containsAny(text, "crossed", "cross", "jumped", "jump", "ran", "run",
                "drove through", "went through", "ignored", "did not stop", "didn't stop", "proceeded")
                && containsAny(text, "red light", "red signal", "red", "signal", "stop line"))
                || containsAny(text, "signal jump", "red light violation", "jumped the signal");
        if (redSignalCrossed) {
            actions.add("CROSSED_SIGNAL");
        }
        if (containsAny(text, "speeding", "overspeed", "over speed", "excess speed", "speed limit",
                "drove fast", "driving fast", "racing", "at high speed")) {
            actions.add("SPEEDING");
        }
        if (containsAny(text, "without helmet", "without a helmet", "no helmet", "not wearing a helmet",
                "not wearing helmet", "didn't wear a helmet", "didn't wear helmet", "did not wear a helmet",
                "did not wear helmet", "helmet not worn", "no protective headgear")) {
            actions.add("NO_HELMET");
        }
        if (containsAny(text, "without seat belt", "without seatbelt", "no seat belt", "no seatbelt",
                "not wearing a seat belt", "not wearing a seatbelt", "didn't wear a seat belt",
                "did not wear a seat belt")) {
            actions.add("NO_SEATBELT");
        }
        if (containsAny(text, "drunk", "drink driving", "drunken", "alcohol", "liquor", "under the influence")) {
            actions.add("DRINK_DRIVING");
        }
        if (containsAny(text, "wrong side", "wrong-side", "opposite direction", "against the flow")) {
            actions.add("WRONG_SIDE");
        }
        if (containsAny(text, "did not give way", "didn't give way", "failed to give way", "no give way",
                "blocked the ambulance", "obstructed the ambulance", "did not make way", "didn't make way")
                || (containsAny(text, "give way", "make way") && containsAny(text, "ambulance", "emergency vehicle", "siren"))) {
            actions.add("NO_GIVE_WAY");
        }
        if (containsAny(text, "mobile phone", "mobile", "phone", "texting", "talking on the phone",
                "using the phone", "cell phone")) {
            actions.add("MOBILE_USE");
        }
        if (containsAny(text, "triple riding", "three people on", "three persons on", "three on a bike",
                "three riders", "more than one pillion", "two pillion")) {
            actions.add("TRIPLE_RIDING");
        }
        if (containsAny(text, "no insurance", "without insurance", "uninsured", "insurance expired",
                "expired insurance", "not insured")) {
            actions.add("NO_INSURANCE");
        }
        if (containsAny(text, "without licence", "without license", "no licence", "no license",
                "expired licence", "expired license", "unlicensed", "learner licence", "learner license")) {
            actions.add("NO_LICENCE");
        }
        if (containsAny(text, "no parking", "no-parking", "double parked", "double parking",
                "parked illegally", "illegal parking", "blocking the road", "parked in a no")) {
            actions.add("DANGEROUS_PARKING");
        }
        if (containsAny(text, "zebra crossing", "pedestrian crossing", "pedestrian", "footpath crossing")
                && containsAny(text, "did not stop", "didn't stop", "ignored", "drove over", "failed to stop",
                "no right of way", "did not give way")) {
            actions.add("ZEBRA_VIOLATION");
        }
        if (containsAny(text, "blew the horn", "honking", "horn", "pressure horn")) {
            actions.add("HORN");
        }
        if (containsAny(text, "dangerous driving", "reckless", "rash driving", "dangerously")) {
            actions.add("DANGEROUS_DRIVING");
        }
        return actions;
    }

    private String vehicleType(String text) {
        if (containsAny(text, "ambulance driver", "driving an ambulance", "driving the ambulance",
                "i was in an ambulance", "my ambulance")) {
            return "AMBULANCE";
        }
        if (containsAny(text, "bike", "motorcycle", "motor cycle", "scooter", "two wheeler", "two-wheeler")) {
            return "TWO_WHEELER";
        }
        if (containsAny(text, "truck", "lorry", "bus", "container", "hmv", "heavy vehicle", "tanker")) {
            return "HMV";
        }
        if (containsAny(text, "car", "auto", "rickshaw", "van", "jeep", "taxi", "cab", "lmv", "suv")) {
            return "LMV";
        }
        return "UNKNOWN";
    }

    private String signalState(String text) {
        if (containsAny(text, "not working", "not functioning", "malfunction", "signal failure", "signal was off",
                "signal failed", "broken signal")) {
            return "MALFUNCTION";
        }
        if (containsAny(text, "red light", "red signal", "red")) {
            return "RED";
        }
        if (containsAny(text, "yellow light", "yellow signal", "amber")) {
            return "YELLOW";
        }
        if (containsAny(text, "green light", "green signal", "green")) {
            return "GREEN";
        }
        return "NONE";
    }

    private String emergencyContext(String text) {
        boolean police = containsAny(text, "police officer", "traffic police", "policeman", "police constable",
                "officer directed", "officer waved", "police directed", "police was directing", "cop directed",
                "traffic constable");
        if (police) {
            return "POLICE_DIRECTION";
        }
        if (containsAny(text, "ambulance", "fire brigade", "fire engine", "emergency vehicle", "siren",
                "paramedic")) {
            return "AMBULANCE_NEARBY";
        }
        return "NONE";
    }

    private String locationType(String text) {
        if (containsAny(text, "zebra", "pedestrian crossing", "footpath crossing")) {
            return "ZEBRA_CROSSING";
        }
        if (containsAny(text, "junction", "intersection", "crossroads", "crossing")) {
            return "INTERSECTION";
        }
        if (containsAny(text, "highway", "expressway", "national highway", "nh-", "nh ")) {
            return "HIGHWAY";
        }
        if (containsAny(text, "one way", "one-way")) {
            return "ONE_WAY";
        }
        if (containsAny(text, "roundabout", "circle")) {
            return "ROUNDABOUT";
        }
        if (containsAny(text, "school", "school zone")) {
            return "SCHOOL_ZONE";
        }
        if (containsAny(text, "parking", "parked")) {
            return "PARKING_ZONE";
        }
        return "UNKNOWN";
    }

    private String primaryCategory(Set<String> actions, String signalState, String locationType) {
        for (String action : actions) {
            String category = switch (action) {
                case "CROSSED_SIGNAL", "ZEBRA_VIOLATION" -> "SIGNAL";
                case "SPEEDING", "DANGEROUS_DRIVING" -> "SPEED";
                case "NO_HELMET", "NO_SEATBELT", "TRIPLE_RIDING", "DRINK_DRIVING", "MOBILE_USE",
                        "WRONG_SIDE" -> "SAFETY";
                case "NO_LICENCE", "NO_INSURANCE" -> "LICENCE";
                case "DANGEROUS_PARKING", "HORN" -> "PARKING";
                case "NO_GIVE_WAY" -> "EMERGENCY";
                default -> "SIGNAL";
            };
            if (category != null) {
                return category;
            }
        }
        if (!"NONE".equals(signalState)) {
            return "SIGNAL";
        }
        if ("ZEBRA_CROSSING".equals(locationType)) {
            return "SAFETY";
        }
        return "SIGNAL";
    }

    private List<String> keywords(String text) {
        LinkedHashSet<String> keywords = new LinkedHashSet<>();
        for (String phrase : KEY_PHRASES) {
            if (text.contains(phrase)) {
                keywords.add(phrase);
            }
        }
        Arrays.stream(text.split("[^a-z0-9-]+"))
                .filter(token -> !token.isBlank())
                .filter(token -> token.length() >= 2)
                .filter(token -> !STOPWORDS.contains(token))
                .forEach(keywords::add);
        return keywords.stream().limit(30).collect(Collectors.toList());
    }

    private boolean containsAny(String text, String... needles) {
        for (String needle : needles) {
            if (Pattern.compile("(?<![a-z0-9])" + Pattern.quote(needle) + "(?![a-z0-9])")
                    .matcher(text).find()) {
                return true;
            }
        }
        return false;
    }
}
