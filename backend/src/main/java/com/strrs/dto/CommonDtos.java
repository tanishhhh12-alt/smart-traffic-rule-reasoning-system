package com.strrs.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class CommonDtos {

    private CommonDtos() {
    }

    public record PageResponse<T>(
            List<T> content,
            int page,
            int size,
            long totalElements,
            int totalPages,
            boolean last
    ) {
    }

    public record MessageResponse(String message) {
    }

    public record ApiError(
            LocalDateTime timestamp,
            int status,
            String error,
            String message,
            String path,
            Map<String, String> details
    ) {
    }

    public record SelectOption(String value, String label) {
    }
}
