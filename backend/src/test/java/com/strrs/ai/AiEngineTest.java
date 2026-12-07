package com.strrs.ai;

import com.strrs.dto.AiDtos.ReasoningStep;
import com.strrs.entity.TrafficRule;
import com.strrs.entity.Verdict;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AiEngineTest {

    private final KeywordExtractor extractor = new KeywordExtractor();
    private final SymbolicReasoner reasoner = new SymbolicReasoner();
    private final CitationVerifier citationVerifier = new CitationVerifier();
    private final ConfidenceScorer confidenceScorer = new ConfidenceScorer();

    @Test
    void extractsVehicleSignalEmergencyAndAction() {
        ScenarioFacts facts = extractor.extract(
                "I crossed a red signal on a two-wheeler because an ambulance was behind me.");

        assertThat(facts.vehicleType()).isEqualTo("TWO_WHEELER");
        assertThat(facts.signalState()).isEqualTo("RED");
        assertThat(facts.emergencyContext()).isEqualTo("AMBULANCE_NEARBY");
        assertThat(facts.actions()).contains("CROSSED_SIGNAL");
        assertThat(facts.outOfScope()).isFalse();
        assertThat(facts.primaryCategory()).isEqualTo("SIGNAL");
    }

    @Test
    void flagsUnrelatedQuestionsAsOutOfScope() {
        ScenarioFacts facts = extractor.extract("What is the capital of France?");
        assertThat(facts.outOfScope()).isTrue();
    }

    @Test
    void keepsHelmetRuleIllegalWithoutAnException() {
        ScenarioFacts facts = extractor.extract("I rode my motorcycle without a helmet to the market.");
        List<RetrievedRule> retrieved = List.of(new RetrievedRule(rule(4L, "194C",
                "Riding a two-wheeler without a helmet", "SAFETY"), 0.9));

        SymbolicConclusion conclusion = reasoner.reason(facts, retrieved);

        assertThat(conclusion.verdict()).isEqualTo(Verdict.ILLEGAL);
        assertThat(conclusion.steps()).isNotEmpty();
        assertThat(conclusion.correctAction()).contains("helmet");
    }

    @Test
    void treatsAmbulanceAtRedLightAsConditionalNotLegal() {
        ScenarioFacts facts = extractor.extract(
                "I crossed a red light on a bike because an ambulance was behind me.");
        List<RetrievedRule> retrieved = List.of(
                new RetrievedRule(rule(1L, "119", "Duty to obey traffic signs and signals", "SIGNAL"), 0.9),
                new RetrievedRule(rule(7L, "194E", "Failure to give way to emergency vehicles", "EMERGENCY"), 0.6));

        SymbolicConclusion conclusion = reasoner.reason(facts, retrieved);

        assertThat(conclusion.verdict()).isEqualTo(Verdict.CONDITIONAL);
        assertThat(conclusion.exceptions()).isNotEmpty();
    }

    @Test
    void policeDirectionMakesSignalCrossingLegal() {
        ScenarioFacts facts = extractor.extract(
                "A police officer waved me through the red signal, so I crossed the junction.");
        List<RetrievedRule> retrieved = List.of(
                new RetrievedRule(rule(1L, "119", "Duty to obey traffic signs and signals", "SIGNAL"), 0.9));

        SymbolicConclusion conclusion = reasoner.reason(facts, retrieved);
        assertThat(conclusion.verdict()).isEqualTo(Verdict.LEGAL);
    }

    @Test
    void citationVerifierRejectsUnknownAndHalfValidSets() {
        List<RetrievedRule> retrieved = List.of(
                new RetrievedRule(rule(4L, "194C", "Helmet rule", "SAFETY"), 0.9));

        CitationVerifier.VerificationResult result =
                citationVerifier.verify(List.of("Section 194C", "Section 999"), retrieved);

        assertThat(result.verifiedSections()).containsExactly("194C");
        assertThat(result.rejectedCitations()).containsExactly("Section 999");
        assertThat(result.validity()).isEqualTo(0.5);
    }

    @Test
    void confidenceScoreStaysInRangeAndUsesBands() {
        List<RetrievedRule> retrieved = List.of(
                new RetrievedRule(rule(4L, "194C", "Helmet rule", "SAFETY"), 0.9));

        ConfidenceResult high = confidenceScorer.score(retrieved, 1.0, Verdict.ILLEGAL, Verdict.ILLEGAL, Ambiguity.LOW);
        ConfidenceResult low = confidenceScorer.score(List.of(), 0.0, Verdict.UNCERTAIN, Verdict.ILLEGAL, Ambiguity.HIGH);

        assertThat(high.score()).isBetween(80.0, 100.0);
        assertThat(high.band()).isEqualTo("High");
        assertThat(low.score()).isLessThan(60.0);
        assertThat(low.band()).isEqualTo("Low");
    }

    private TrafficRule rule(Long id, String section, String title, String category) {
        TrafficRule rule = new TrafficRule();
        rule.setId(id);
        rule.setActName("Motor Vehicles Act, 1988");
        rule.setSectionNo(section);
        rule.setTitle(title);
        rule.setDescription(title);
        rule.setCategory(category);
        rule.setJurisdiction("India");
        rule.setExceptions("Police direction; genuine necessity decided case by case.");
        return rule;
    }
}
