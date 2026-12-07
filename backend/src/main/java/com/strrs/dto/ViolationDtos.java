package com.strrs.dto;

import com.strrs.entity.Severity;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public final class ViolationDtos {

    private ViolationDtos() {
    }

    public record ViolationRequest(
            @NotNull(message = "Rule is required")
            Long ruleId,

            @NotBlank(message = "Violation name is required")
            @Size(max = 150)
            String name,

            String description,

            Severity severity
    ) {
    }

    public record PenaltyRequest(
            @NotNull(message = "Violation is required")
            Long violationId,

            @NotBlank(message = "Vehicle type is required")
            @Size(max = 40)
            String vehicleType,

            @DecimalMin(value = "0.0", message = "Fine cannot be negative")
            BigDecimal firstOffenceFine,

            @DecimalMin(value = "0.0", message = "Fine cannot be negative")
            BigDecimal repeatOffenceFine,

            @Size(max = 100)
            String imprisonment,

            @Size(max = 150)
            String licenceAction,

            @Size(max = 255)
            String notes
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

    public record ViolationView(
            Long id,
            Long ruleId,
            String ruleSection,
            String ruleTitle,
            String actName,
            String name,
            String description,
            String severity,
            List<PenaltyView> penalties
    ) {
    }

    public record ViolationCheckResponse(
            Long violationId,
            String violationName,
            String severity,
            String ruleSection,
            String ruleTitle,
            String actName,
            String vehicleType,
            String offence,
            BigDecimal fine,
            BigDecimal repeatFine,
            String imprisonment,
            String licenceAction,
            String notes,
            String sourceUrl
    ) {
    }
}
