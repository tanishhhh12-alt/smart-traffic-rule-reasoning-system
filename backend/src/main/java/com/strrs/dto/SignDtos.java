package com.strrs.dto;

import com.strrs.entity.SignCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class SignDtos {

    private SignDtos() {
    }

    public record SignRequest(
            @NotBlank(message = "Sign name is required")
            @Size(max = 120)
            String name,

            @NotNull(message = "Category is required")
            SignCategory category,

            @NotBlank(message = "Meaning is required")
            @Size(max = 500)
            String meaning,

            @Size(max = 300)
            String imageUrl,

            Long ruleId
    ) {
    }

    public record SignResponse(
            Long id,
            String name,
            String category,
            String meaning,
            String imageUrl,
            Long ruleId,
            String ruleSection,
            String ruleTitle
    ) {
    }

    public record RecognitionResponse(
            SignResponse sign,
            double confidence,
            String method,
            String note
    ) {
    }
}
