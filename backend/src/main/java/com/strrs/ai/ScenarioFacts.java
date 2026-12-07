package com.strrs.ai;

import java.util.List;
import java.util.Set;

public record ScenarioFacts(
        String original,
        String normalized,
        String vehicleType,
        String signalState,
        String emergencyContext,
        String locationType,
        Set<String> actions,
        List<String> keywords,
        Ambiguity ambiguity,
        String primaryCategory,
        boolean outOfScope,
        boolean complianceIndicated,
        boolean necessityClaim,
        List<String> domainSignals
) {
    public boolean hasAction(String action) {
        return actions != null && actions.contains(action);
    }

    public boolean hasEmergencyContext() {
        return emergencyContext != null && !"NONE".equals(emergencyContext);
    }

    public boolean hasPoliceDirection() {
        return "POLICE_DIRECTION".equals(emergencyContext);
    }

    public boolean hasAmbulanceNearby() {
        return "AMBULANCE_NEARBY".equals(emergencyContext);
    }

    public boolean hasSignalMalfunction() {
        return "MALFUNCTION".equals(signalState);
    }

    public String firstAction() {
        return actions == null || actions.isEmpty() ? null : actions.iterator().next();
    }
}
