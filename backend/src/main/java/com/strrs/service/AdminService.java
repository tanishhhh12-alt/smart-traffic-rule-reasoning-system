package com.strrs.service;

import com.strrs.dto.AdminDtos.AnalyticsResponse;
import com.strrs.dto.AdminDtos.CategoryCount;
import com.strrs.dto.AdminDtos.DailyCount;
import com.strrs.dto.AdminDtos.LowConfidenceItem;
import com.strrs.dto.AdminDtos.UserAdminView;
import com.strrs.dto.AdminDtos.UserStatusRequest;
import com.strrs.dto.CommonDtos.PageResponse;
import com.strrs.entity.AiQueryHistory;
import com.strrs.entity.ReportStatus;
import com.strrs.entity.RoleName;
import com.strrs.entity.User;
import com.strrs.entity.Verdict;
import com.strrs.exception.BadRequestException;
import com.strrs.exception.ResourceNotFoundException;
import com.strrs.repository.AiQueryHistoryRepository;
import com.strrs.repository.FeedbackRepository;
import com.strrs.repository.ReportRepository;
import com.strrs.repository.TrafficRuleRepository;
import com.strrs.repository.TrafficSignRepository;
import com.strrs.repository.UserRepository;
import com.strrs.repository.ViolationRepository;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AdminService {

    private final UserRepository userRepository;
    private final AiQueryHistoryRepository historyRepository;
    private final TrafficRuleRepository ruleRepository;
    private final ViolationRepository violationRepository;
    private final TrafficSignRepository signRepository;
    private final ReportRepository reportRepository;
    private final FeedbackRepository feedbackRepository;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;

    public AdminService(UserRepository userRepository,
                        AiQueryHistoryRepository historyRepository,
                        TrafficRuleRepository ruleRepository,
                        ViolationRepository violationRepository,
                        TrafficSignRepository signRepository,
                        ReportRepository reportRepository,
                        FeedbackRepository feedbackRepository,
                        CurrentUserService currentUserService,
                        AuditService auditService) {
        this.userRepository = userRepository;
        this.historyRepository = historyRepository;
        this.ruleRepository = ruleRepository;
        this.violationRepository = violationRepository;
        this.signRepository = signRepository;
        this.reportRepository = reportRepository;
        this.feedbackRepository = feedbackRepository;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
    }

    public PageResponse<UserAdminView> listUsers(String q, int page, int size) {
        Page<User> result = userRepository.search(trimToNull(q),
                PageRequest.of(Math.max(0, page), Math.max(1, Math.min(50, size))));
        return new PageResponse<>(
                result.getContent().stream().map(u -> new UserAdminView(
                        u.getId(),
                        u.getName(),
                        u.getEmail(),
                        u.getRole().getName().name(),
                        Boolean.TRUE.equals(u.getActive()),
                        u.getPreferredLanguage(),
                        historyRepository.countByUserId(u.getId()),
                        u.getCreatedAt()
                )).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isLast()
        );
    }

    @Transactional
    public UserAdminView setUserStatus(Long id, UserStatusRequest request) {
        User current = currentUserService.requireUser();
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (user.getId().equals(current.getId()) && !Boolean.TRUE.equals(request.active())) {
            throw new BadRequestException("You cannot deactivate your own administrator account");
        }
        if (user.getRole().getName() == RoleName.ADMIN
                && !Boolean.TRUE.equals(request.active())) {
            long activeAdmins = userRepository.findAll().stream()
                    .filter(u -> u.getRole().getName() == RoleName.ADMIN && Boolean.TRUE.equals(u.getActive()))
                    .count();
            if (activeAdmins <= 1) {
                throw new BadRequestException("At least one active administrator must remain");
            }
        }
        user.setActive(Boolean.TRUE.equals(request.active()));
        userRepository.save(user);
        auditService.log(Boolean.TRUE.equals(request.active()) ? "ACTIVATE_USER" : "DEACTIVATE_USER",
                "User", user.getId(), "User " + user.getEmail());
        return listUsers(user.getEmail(), 0, 1).content().stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    public AnalyticsResponse analytics() {
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        long totalUsers = userRepository.count();
        long totalQueries = historyRepository.count();
        Double avgConfidence = historyRepository.averageConfidence();
        Map<String, Long> verdictCounts = new LinkedHashMap<>();
        for (Verdict verdict : Verdict.values()) {
            verdictCounts.put(verdict.name(), 0L);
        }
        for (Object[] row : historyRepository.countByVerdict()) {
            verdictCounts.put(((Verdict) row[0]).name(), ((Number) row[1]).longValue());
        }

        List<CategoryCount> categories = new ArrayList<>();
        for (Object[] row : historyRepository.topCategories()) {
            categories.add(new CategoryCount(String.valueOf(row[0]), ((Number) row[1]).longValue()));
        }

        LocalDate from = LocalDate.now().minusDays(13);
        Map<LocalDate, Long> daily = new LinkedHashMap<>();
        for (int i = 0; i < 14; i++) {
            daily.put(from.plusDays(i), 0L);
        }
        for (AiQueryHistory history : historyRepository.findRecent(from.atStartOfDay())) {
            LocalDate day = history.getCreatedAt().toLocalDate();
            daily.computeIfPresent(day, (d, count) -> count + 1);
        }
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MMM dd");
        List<DailyCount> dailyCounts = daily.entrySet().stream()
                .map(e -> new DailyCount(e.getKey().format(formatter), e.getValue()))
                .toList();

        List<LowConfidenceItem> lowConfidence = historyRepository
                .findLowConfidence(PageRequest.of(0, 8)).stream()
                .map(h -> new LowConfidenceItem(
                        h.getId(),
                        truncate(h.getScenarioText(), 180),
                        h.getVerdict().name(),
                        h.getConfidenceScore() == null ? 0 : h.getConfidenceScore().doubleValue(),
                        h.getCreatedAt()
                )).toList();

        return new AnalyticsResponse(
                totalUsers,
                userRepository.countByActiveTrue(),
                totalQueries,
                historyRepository.countByCreatedAtAfter(startOfDay),
                round(avgConfidence == null ? 0 : avgConfidence),
                reportRepository.countByStatus(ReportStatus.OPEN),
                ruleRepository.countByActiveTrue(),
                violationRepository.count(),
                signRepository.count(),
                feedbackRepository.count(),
                round(feedbackRepository.averageRating()),
                verdictCounts,
                categories,
                dailyCounts,
                lowConfidence
        );
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max - 1) + "...";
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private double round(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
