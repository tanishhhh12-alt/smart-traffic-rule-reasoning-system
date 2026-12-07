package com.strrs.dto;

import com.strrs.entity.ReportStatus;
import com.strrs.entity.ReportType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class AdminDtos {

    private AdminDtos() {
    }

    public record FeedbackRequest(
            Long queryId,
            @NotNull(message = "Rating is required")
            @Min(value = 1, message = "Rating must be between 1 and 5")
            @Max(value = 5, message = "Rating must be between 1 and 5")
            Integer rating,
            Boolean isHelpful,
            @Size(max = 1000, message = "Comment cannot exceed 1000 characters")
            String comment
    ) {
    }

    public record FeedbackView(
            Long id,
            Long userId,
            String userName,
            Long queryId,
            String scenarioText,
            Integer rating,
            Boolean isHelpful,
            String comment,
            LocalDateTime createdAt
    ) {
    }

    public record ReportRequest(
            Long ruleId,
            @NotNull(message = "Report type is required")
            ReportType reportType,
            @NotBlank(message = "Description is required")
            @Size(max = 1000, message = "Description cannot exceed 1000 characters")
            String description
    ) {
    }

    public record ReportStatusRequest(
            @NotNull(message = "Status is required")
            ReportStatus status,
            @Size(max = 1000)
            String adminResponse
    ) {
    }

    public record ReportView(
            Long id,
            Long userId,
            String userName,
            Long ruleId,
            String ruleSection,
            String ruleTitle,
            String reportType,
            String description,
            String status,
            String adminResponse,
            LocalDateTime createdAt
    ) {
    }

    public record UserAdminView(
            Long id,
            String name,
            String email,
            String role,
            boolean active,
            String preferredLanguage,
            long queryCount,
            LocalDateTime createdAt
    ) {
    }

    public record UserStatusRequest(
            @NotNull(message = "Status is required")
            Boolean active
    ) {
    }

    public record CategoryCount(String category, long count) {
    }

    public record DailyCount(String date, long count) {
    }

    public record LowConfidenceItem(
            Long id,
            String scenario,
            String verdict,
            double confidence,
            LocalDateTime createdAt
    ) {
    }

    public record AnalyticsResponse(
            long totalUsers,
            long activeUsers,
            long totalQueries,
            long queriesToday,
            double averageConfidence,
            long openReports,
            long totalRules,
            long totalViolations,
            long totalSigns,
            long feedbackCount,
            double averageRating,
            Map<String, Long> verdictCounts,
            List<CategoryCount> topCategories,
            List<DailyCount> dailyQueries,
            List<LowConfidenceItem> lowConfidenceQueries
    ) {
    }

    public record AuditLogView(
            Long id,
            String adminName,
            String action,
            String entity,
            Long entityId,
            String details,
            LocalDateTime createdAt
    ) {
    }
}
