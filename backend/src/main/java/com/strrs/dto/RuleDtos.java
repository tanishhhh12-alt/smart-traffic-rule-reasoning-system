package com.strrs.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;

public final class RuleDtos {

    private RuleDtos() {
    }

    public record RuleRequest(
            @NotBlank(message = "Act name is required")
            @Size(max = 150)
            String actName,

            @NotBlank(message = "Section number is required")
            @Size(max = 30)
            String sectionNo,

            @NotBlank(message = "Title is required")
            @Size(max = 255)
            String title,

            @NotBlank(message = "Description is required")
            String description,

            String legalText,

            @NotBlank(message = "Category is required")
            @Pattern(regexp = "SIGNAL|SPEED|PARKING|LICENCE|SAFETY|EMERGENCY",
                    message = "Unknown rule category")
            String category,

            @Size(max = 60)
            String jurisdiction,

            @Size(max = 500)
            String keywords,

            String exceptions,

            @Size(max = 300)
            String sourceUrl,

            LocalDate effectiveFrom,

            Boolean active
    ) {
    }

    public record RuleResponse(
            Long id,
            String actName,
            String sectionNo,
            String title,
            String description,
            String legalText,
            String category,
            String jurisdiction,
            String keywords,
            String exceptions,
            String sourceUrl,
            LocalDate effectiveFrom,
            boolean active,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
    }

    public record RuleRef(
            Long id,
            String actName,
            String sectionNo,
            String title,
            String category,
            String description,
            String legalText,
            String exceptions,
            String sourceUrl,
            double relevanceScore
    ) {
    }
}
