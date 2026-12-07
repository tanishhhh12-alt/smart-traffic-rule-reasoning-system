package com.strrs.service;

import com.strrs.dto.AdminDtos.ReportRequest;
import com.strrs.dto.AdminDtos.ReportStatusRequest;
import com.strrs.dto.AdminDtos.ReportView;
import com.strrs.dto.CommonDtos.PageResponse;
import com.strrs.entity.Report;
import com.strrs.entity.TrafficRule;
import com.strrs.entity.User;
import com.strrs.exception.ResourceNotFoundException;
import com.strrs.repository.ReportRepository;
import com.strrs.repository.TrafficRuleRepository;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
public class ReportService {

    private final ReportRepository reportRepository;
    private final TrafficRuleRepository ruleRepository;
    private final CurrentUserService currentUserService;

    public ReportService(ReportRepository reportRepository,
                         TrafficRuleRepository ruleRepository,
                         CurrentUserService currentUserService) {
        this.reportRepository = reportRepository;
        this.ruleRepository = ruleRepository;
        this.currentUserService = currentUserService;
    }

    @Transactional
    public ReportView create(ReportRequest request) {
        User user = currentUserService.requireUser();
        TrafficRule rule = request.ruleId() == null ? null
                : ruleRepository.findById(request.ruleId())
                        .orElseThrow(() -> new ResourceNotFoundException("Rule not found"));
        Report report = new Report();
        report.setUser(user);
        report.setRule(rule);
        report.setReportType(request.reportType());
        report.setDescription(request.description().trim());
        report.setStatus(com.strrs.entity.ReportStatus.OPEN);
        return toView(reportRepository.save(report));
    }

    @Transactional
    public PageResponse<ReportView> list(int page, int size, com.strrs.entity.ReportStatus status) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.max(1, Math.min(50, size)));
        Page<Report> result = status == null
                ? reportRepository.findAllByOrderByCreatedAtDesc(pageable)
                : reportRepository.findByStatusOrderByCreatedAtDesc(status, pageable);
        return new PageResponse<>(
                result.getContent().stream().map(this::toView).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isLast()
        );
    }

    @Transactional
    public ReportView updateStatus(Long id, ReportStatusRequest request) {
        Report report = reportRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found"));
        report.setStatus(request.status());
        report.setAdminResponse(request.adminResponse() == null ? null : request.adminResponse().trim());
        return toView(reportRepository.save(report));
    }

    public ReportView toView(Report report) {
        TrafficRule rule = report.getRule();
        return new ReportView(
                report.getId(),
                report.getUser().getId(),
                report.getUser().getName(),
                rule == null ? null : rule.getId(),
                rule == null ? null : rule.getSectionNo(),
                rule == null ? null : rule.getTitle(),
                report.getReportType().name(),
                report.getDescription(),
                report.getStatus().name(),
                report.getAdminResponse(),
                report.getCreatedAt()
        );
    }
}
