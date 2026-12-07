package com.strrs.ai;

import com.strrs.dto.AiDtos.ReasoningStep;
import com.strrs.entity.TrafficRule;
import com.strrs.entity.Verdict;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Symbolic rule evaluator: Fact -> Rule -> Condition/Exception -> Inference.
 * The evaluator is deterministic and never invents a section or a fine.
 */
@Component
public class SymbolicReasoner {

    private static final List<String> DEFAULT_SUGGESTIONS = List.of(
            "Mention the signal state (red, green, amber or not working).",
            "Include your vehicle type (bike, car, truck or ambulance).",
            "Describe the location (junction, highway, zebra crossing) and what you did.",
            "Mention any police direction, emergency vehicle or genuine necessity."
    );

    public SymbolicConclusion reason(ScenarioFacts facts, List<RetrievedRule> retrieved) {
        if (facts.outOfScope()) {
            return new SymbolicConclusion(
                    Verdict.UNCERTAIN,
                    List.of(new ReasoningStep(1,
                            "The scenario is not recognisably about Indian road traffic.",
                            "-",
                            "No traffic rule can be selected without traffic facts.",
                            "The system stops instead of inventing an answer.")),
                    List.of(),
                    "Describe a traffic situation, for example: 'I crossed a red signal on a bike while an ambulance was behind me.'",
                    List.of("For unrelated questions, consult an appropriate general source."),
                    List.of(),
                    "The scenario is outside the traffic-law knowledge base.",
                    List.of("This assistant only reasons about Indian road traffic rules and penalties.")
            );
        }

        if (retrieved.isEmpty()) {
            return new SymbolicConclusion(
                    Verdict.UNCERTAIN,
                    List.of(new ReasoningStep(1,
                            "No rule in the verified knowledge base matched the scenario.",
                            "-",
                            "Retrieval did not find a sufficiently relevant provision.",
                            "The system returns UNCERTAIN rather than creating a rule.")),
                    List.of(),
                    "Rephrase the scenario with the road, vehicle, signal and action.",
                    List.of("Do not rely on this response for legal compliance."),
                    List.of(),
                    "No relevant rule was retrieved.",
                    DEFAULT_SUGGESTIONS
            );
        }

        List<TrafficRule> applicable = selectApplicable(facts, retrieved);
        TrafficRule primary = applicable.isEmpty() ? retrieved.get(0).rule() : applicable.get(0);

        if (facts.actions().isEmpty()) {
            if (facts.complianceIndicated()) {
                return compliant(facts, primary, applicable);
            }
            return uncertainWithRules(facts, primary, applicable);
        }

        List<String> exceptions = collectExceptions(applicable, facts);
        List<String> safety = safetyRecommendations(facts);
        String correctAction = correctAction(facts);
        Verdict verdict = combineVerdicts(facts);

        List<ReasoningStep> steps = new ArrayList<>();
        int step = 1;

        steps.add(new ReasoningStep(step++,
                factsSummary(facts),
                primary.getSectionNo(),
                "The provision applies because the scenario matches its subject: " + primary.getTitle() + ".",
                "The rule is applicable and its obligation or prohibition must be evaluated."));

        if (isRecognisedException(facts)) {
            TrafficRule exceptionRule = findEmergencyRule(applicable, retrieved, facts);
            steps.add(new ReasoningStep(step++,
                    exceptionFact(facts),
                    exceptionRule == null ? primary.getSectionNo() : exceptionRule.getSectionNo(),
                    exceptionCondition(facts),
                    exceptionInference(facts)));
        } else {
            steps.add(new ReasoningStep(step++,
                    "No police direction, signal failure or recognised necessity is described.",
                    primary.getSectionNo(),
                    "The known exceptions are: " + abbreviated(primary.getExceptions()) + ". None is established on these facts.",
                    "The conduct is assessed as an unjustified violation."));
        }

        steps.add(new ReasoningStep(step++,
                "The described conduct is " + actionLabel(facts.firstAction()) + ".",
                primary.getSectionNo(),
                "The " + (verdict == Verdict.LEGAL ? "exception" : "prohibition")
                        + " governs this conduct: " + primary.getTitle() + ".",
                verdictExplanation(facts, verdict)));

        steps.add(new ReasoningStep(step,
                "The system checked the database for a linked violation and penalty.",
                primary.getSectionNo(),
                "Penalty amounts must come from the official penalties table, not from an AI guess.",
                verdict == Verdict.ILLEGAL || verdict == Verdict.CONDITIONAL
                        ? "A penalty may apply if the authority records the violation; the amount is shown from the database."
                        : "No penalty is recommended when the conduct is lawful or the facts are insufficient."));

        return new SymbolicConclusion(
                verdict,
                steps,
                exceptions,
                correctAction,
                safety,
                applicable,
                verdictExplanation(facts, verdict),
                DEFAULT_SUGGESTIONS
        );
    }

    private SymbolicConclusion compliant(ScenarioFacts facts, TrafficRule primary, List<TrafficRule> applicable) {
        List<ReasoningStep> steps = List.of(
                new ReasoningStep(1,
                        factsSummary(facts),
                        primary.getSectionNo(),
                        "The facts indicate compliance with the rule: " + primary.getTitle() + ".",
                        "No prohibited action is identified."),
                new ReasoningStep(2,
                        "The scenario does not describe a violation.",
                        primary.getSectionNo(),
                        "Obligations are met when the driver obeys the signal, wears required safety gear and gives way where required.",
                        "The described conduct is consistent with the law.")
        );
        return new SymbolicConclusion(
                Verdict.LEGAL,
                steps,
                collectExceptions(applicable, facts),
                "Continue to follow the applicable rule and remain attentive to other road users.",
                List.of("Keep a safe following distance.",
                        "Check mirrors and blind spots before changing lanes.",
                        "Never assume another road user has seen you.",
                        "Follow the directions of a police officer if one is present."),
                applicable,
                "The described conduct appears consistent with the rule.",
                DEFAULT_SUGGESTIONS
        );
    }

    private SymbolicConclusion uncertainWithRules(ScenarioFacts facts, TrafficRule primary,
                                                  List<TrafficRule> applicable) {
        return new SymbolicConclusion(
                Verdict.UNCERTAIN,
                List.of(
                        new ReasoningStep(1,
                                factsSummary(facts),
                                primary.getSectionNo(),
                                "A related rule exists, but the scenario does not clearly state whether a prohibited act occurred.",
                                "The system cannot decide legality from the available facts."),
                        new ReasoningStep(2,
                                "The missing detail is the driver's action or the signal/road context.",
                                primary.getSectionNo(),
                                "A conclusion requires facts that satisfy or breach the rule condition.",
                                "Ask the user for the missing facts instead of guessing.")
                ),
                collectExceptions(applicable, facts),
                "Add the missing action, signal state or location to get a more reliable answer.",
                List.of("When in doubt, stop in a safe place and follow the visible sign or officer's direction."),
                applicable,
                "There are relevant rules, but the facts are insufficient for a verdict.",
                DEFAULT_SUGGESTIONS
        );
    }

    private List<TrafficRule> selectApplicable(ScenarioFacts facts, List<RetrievedRule> retrieved) {
        LinkedHashSet<TrafficRule> selected = new LinkedHashSet<>();
        retrieved.stream()
                .filter(r -> r.rule().getCategory().equalsIgnoreCase(facts.primaryCategory()))
                .limit(3)
                .forEach(r -> selected.add(r.rule()));
        retrieved.stream().limit(2).forEach(r -> selected.add(r.rule()));
        if (facts.hasEmergencyContext()) {
            retrieved.stream()
                    .filter(r -> "EMERGENCY".equals(r.rule().getCategory()))
                    .findFirst()
                    .ifPresent(r -> selected.add(r.rule()));
        }
        return selected.stream().limit(4).toList();
    }

    private Verdict combineVerdicts(ScenarioFacts facts) {
        boolean conditional = false;
        for (String action : facts.actions()) {
            Verdict verdict = evaluateAction(facts, action);
            if (verdict == Verdict.ILLEGAL) {
                return Verdict.ILLEGAL;
            }
            if (verdict == Verdict.CONDITIONAL) {
                conditional = true;
            }
        }
        return conditional ? Verdict.CONDITIONAL : Verdict.LEGAL;
    }

    private Verdict evaluateAction(ScenarioFacts facts, String action) {
        boolean police = facts.hasPoliceDirection();
        boolean malfunction = facts.hasSignalMalfunction();
        boolean ambulance = facts.hasAmbulanceNearby();
        boolean necessity = facts.necessityClaim();

        if ("CROSSED_SIGNAL".equals(action)) {
            if (police) {
                return Verdict.LEGAL;
            }
            if (malfunction || ambulance || necessity) {
                return Verdict.CONDITIONAL;
            }
            return Verdict.ILLEGAL;
        }
        if (("SPEEDING".equals(action) || "WRONG_SIDE".equals(action)
                || "DANGEROUS_PARKING".equals(action) || "DANGEROUS_DRIVING".equals(action))
                && necessity && !police) {
            return Verdict.CONDITIONAL;
        }
        if ("NO_GIVE_WAY".equals(action)) {
            return Verdict.ILLEGAL;
        }
        return Verdict.ILLEGAL;
    }

    private boolean isRecognisedException(ScenarioFacts facts) {
        if (facts.hasPoliceDirection() || facts.hasSignalMalfunction() || facts.hasAmbulanceNearby()
                || facts.necessityClaim()) {
            return true;
        }
        return false;
    }

    private TrafficRule findEmergencyRule(List<TrafficRule> applicable, List<RetrievedRule> retrieved,
                                          ScenarioFacts facts) {
        return applicable.stream()
                .filter(r -> "EMERGENCY".equals(r.getCategory()))
                .findFirst()
                .orElseGet(() -> retrieved.stream()
                        .map(RetrievedRule::rule)
                        .filter(r -> "EMERGENCY".equals(r.getCategory()))
                        .findFirst()
                        .orElse(facts.hasEmergencyContext() ? applicable.get(0) : null));
    }

    private String factsSummary(ScenarioFacts facts) {
        return "Vehicle: " + facts.vehicleType()
                + "; signal: " + facts.signalState()
                + "; location: " + facts.locationType()
                + "; emergency context: " + facts.emergencyContext()
                + "; action: " + (facts.actions().isEmpty() ? "not clearly stated" : String.join(", ", facts.actions()))
                + ".";
    }

    private String exceptionFact(ScenarioFacts facts) {
        if (facts.hasPoliceDirection()) {
            return "The scenario mentions direction by a police officer or traffic personnel.";
        }
        if (facts.hasSignalMalfunction()) {
            return "The traffic signal is described as not working or malfunctioning.";
        }
        if (facts.hasAmbulanceNearby()) {
            return "An ambulance or emergency vehicle is described near the vehicle.";
        }
        return "The scenario claims a genuine necessity (for example a medical emergency).";
    }

    private String exceptionCondition(ScenarioFacts facts) {
        if (facts.hasPoliceDirection()) {
            return "A lawful direction from a police officer can override the normal signal indication, but it must be followed safely.";
        }
        if (facts.hasSignalMalfunction()) {
            return "Signal failure may excuse strict compliance only if the driver proceeds cautiously and gives way; the authority decides case by case.";
        }
        if (facts.hasAmbulanceNearby()) {
            return "The duty to give way to an emergency vehicle does not itself authorise entering a red junction; the driver must move aside safely.";
        }
        return "Necessity is assessed case by case; it is not a blanket permission to break a traffic rule.";
    }

    private String exceptionInference(ScenarioFacts facts) {
        if (facts.hasPoliceDirection()) {
            return "The act may be treated as lawful because the driver followed a competent authority's direction.";
        }
        if (facts.hasSignalMalfunction()) {
            return "The verdict is CONDITIONAL: the act may be excused only if the driver took reasonable care and caused no danger.";
        }
        if (facts.hasAmbulanceNearby()) {
            return "The verdict is CONDITIONAL: making way is required, but crossing a red light is not automatically permitted; the final decision belongs to the authority or court.";
        }
        return "The verdict is CONDITIONAL: necessity may mitigate the act, but it does not guarantee a legal exemption.";
    }

    private String verdictExplanation(ScenarioFacts facts, Verdict verdict) {
        String action = facts.firstAction();
        if (verdict == Verdict.LEGAL) {
            if ("CROSSED_SIGNAL".equals(action) && facts.hasPoliceDirection()) {
                return "Following a police officer's direction made the movement lawful.";
            }
            return "The described conduct appears to comply with the applicable rule.";
        }
        if (verdict == Verdict.CONDITIONAL) {
            if ("CROSSED_SIGNAL".equals(action) && facts.hasAmbulanceNearby()) {
                return "The act is generally a signal violation, but the emergency context may support a case of necessity; only the authority or court can decide.";
            }
            if (facts.hasSignalMalfunction()) {
                return "The act may be excused because the signal was not functioning, subject to cautious driving and no danger to others.";
            }
            return "The act may be justified by necessity, but the exemption is not automatic and must be decided by the competent authority.";
        }
        if (verdict == Verdict.ILLEGAL) {
            return "The prohibited act is established and no recognised exception applies on the facts.";
        }
        return "The available facts are not sufficient for a reliable conclusion.";
    }

    private List<String> collectExceptions(List<TrafficRule> applicable, ScenarioFacts facts) {
        LinkedHashSet<String> exceptions = new LinkedHashSet<>();
        for (TrafficRule rule : applicable) {
            if (rule.getExceptions() == null) {
                continue;
            }
            Arrays.stream(rule.getExceptions().split("[;\\n]"))
                    .map(String::trim)
                    .filter(value -> !value.isBlank())
                    .forEach(exceptions::add);
        }
        if (facts.hasPoliceDirection()) {
            exceptions.add("Lawful direction by a police officer or authorised traffic personnel.");
        }
        if (facts.hasSignalMalfunction()) {
            exceptions.add("Signal failure or malfunction, where the driver proceeds cautiously.");
        }
        if (facts.hasAmbulanceNearby()) {
            exceptions.add("Giving way to an emergency vehicle, performed safely without endangering cross traffic.");
        }
        if (facts.necessityClaim()) {
            exceptions.add("Genuine necessity (decided case by case by the authority or court).");
        }
        return exceptions.stream().limit(6).toList();
    }

    private String correctAction(ScenarioFacts facts) {
        String action = facts.firstAction();
        if (action == null) {
            return "Provide more detail about the signal, vehicle and action so the system can reason about the rule.";
        }
        return switch (action) {
            case "CROSSED_SIGNAL" -> facts.hasAmbulanceNearby()
                    ? "Stop before the stop line. Indicate and move to the left or create space for the ambulance without entering the junction. Proceed only on green or when a police officer directs you."
                    : "Stop before the stop line at a red signal and wait for green. If the signal is not working, proceed only with caution after yielding to crossing traffic.";
            case "SPEEDING" -> "Reduce speed to the posted limit, keep a safe gap and allow extra time for the journey.";
            case "NO_HELMET" -> "Wear a BIS-certified helmet and fasten the chin strap before riding.";
            case "NO_SEATBELT" -> "Fasten the seat belt for the driver and all passengers before moving.";
            case "DRINK_DRIVING" -> "Do not drive after consuming alcohol. Arrange a sober driver, taxi or public transport.";
            case "WRONG_SIDE" -> "Use the correct side and lane for your direction; never drive against the flow of traffic.";
            case "NO_GIVE_WAY" -> "On hearing a siren or seeing an emergency vehicle, indicate and move aside safely as soon as possible.";
            case "MOBILE_USE" -> "Pull over in a safe place before using a mobile phone; never use it while driving.";
            case "TRIPLE_RIDING" -> "Carry only one pillion rider on a two-wheeler.";
            case "NO_INSURANCE" -> "Renew the motor insurance before using the vehicle on a public road.";
            case "NO_LICENCE" -> "Hold and carry a valid licence for the class of vehicle before driving.";
            case "DANGEROUS_PARKING" -> "Park only in a permitted area, off the carriageway, and do not block traffic or pedestrians.";
            case "ZEBRA_VIOLATION" -> "Stop and give way to pedestrians at a zebra crossing before proceeding.";
            case "HORN" -> "Do not use the horn in a prohibited area; use it only to give a brief warning when necessary.";
            case "DANGEROUS_DRIVING" -> "Drive at a safe speed, keep lane discipline and avoid any manoeuvre that endangers other road users.";
            default -> "Follow the applicable sign or signal and drive with due care for other road users.";
        };
    }

    private List<String> safetyRecommendations(ScenarioFacts facts) {
        List<String> safety = new ArrayList<>();
        safety.add("Keep a safe following distance and scan the road ahead.");
        safety.add("Check mirrors and blind spots before changing direction.");
        if (facts.hasAmbulanceNearby()) {
            safety.add("Do not follow an ambulance through a junction; enter only when it is safe and lawful.");
            safety.add("Avoid sudden braking when making space for an emergency vehicle.");
        } else {
            safety.add("Never assume another road user has seen you; make your intention clear.");
            safety.add("When in doubt, stop in a safe place and follow the visible sign or officer's direction.");
        }
        String action = facts.firstAction();
        if ("NO_HELMET".equals(action)) {
            safety.add("Replace a helmet that is damaged or has been involved in a crash.");
        } else if ("DRINK_DRIVING".equals(action)) {
            safety.add("Plan a safe ride home before consuming alcohol.");
        } else if ("CROSSED_SIGNAL".equals(action)) {
            safety.add("Look specifically for cyclists and pedestrians when the light turns green.");
        }
        return safety.stream().distinct().limit(5).toList();
    }

    private String actionLabel(String action) {
        if (action == null) {
            return "unclear";
        }
        return action.toLowerCase().replace('_', ' ');
    }

    private String abbreviated(String value) {
        if (value == null || value.isBlank()) {
            return "no specific exception is recorded";
        }
        return value.length() > 180 ? value.substring(0, 177) + "..." : value;
    }
}
