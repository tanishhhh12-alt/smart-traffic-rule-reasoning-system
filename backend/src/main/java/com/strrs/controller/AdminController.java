package com.strrs.controller;

import com.strrs.dto.AdminDtos.AnalyticsResponse;
import com.strrs.dto.AdminDtos.AuditLogView;
import com.strrs.dto.AdminDtos.FeedbackView;
import com.strrs.dto.AdminDtos.ReportStatusRequest;
import com.strrs.dto.AdminDtos.ReportView;
import com.strrs.dto.AdminDtos.UserAdminView;
import com.strrs.dto.AdminDtos.UserStatusRequest;
import com.strrs.dto.CommonDtos.PageResponse;
import com.strrs.entity.ReportStatus;
import com.strrs.service.AdminService;
import com.strrs.service.AuditService;
import com.strrs.service.FeedbackService;
import com.strrs.service.ReportService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;
    private final FeedbackService feedbackService;
    private final ReportService reportService;
    private final AuditService auditService;

    public AdminController(AdminService adminService,
                           FeedbackService feedbackService,
                           ReportService reportService,
                           AuditService auditService) {
        this.adminService = adminService;
        this.feedbackService = feedbackService;
        this.reportService = reportService;
        this.auditService = auditService;
    }

    @GetMapping("/users")
    public ResponseEntity<PageResponse<UserAdminView>> users(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(adminService.listUsers(q, page, size));
    }

    @PutMapping("/users/{id}/status")
    public ResponseEntity<UserAdminView> setUserStatus(@PathVariable Long id,
                                                       @Valid @RequestBody UserStatusRequest request) {
        return ResponseEntity.ok(adminService.setUserStatus(id, request));
    }

    @GetMapping("/feedback")
    public ResponseEntity<PageResponse<FeedbackView>> feedback(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(feedbackService.list(page, size));
    }

    @GetMapping("/reports")
    public ResponseEntity<PageResponse<ReportView>> reports(
            @RequestParam(required = false) ReportStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(reportService.list(page, size, status));
    }

    @PutMapping("/reports/{id}")
    public ResponseEntity<ReportView> updateReport(@PathVariable Long id,
                                                   @Valid @RequestBody ReportStatusRequest request) {
        ReportView updated = reportService.updateStatus(id, request);
        auditService.log("UPDATE_REPORT", "Report", id, "Status " + updated.status());
        return ResponseEntity.ok(updated);
    }

    @GetMapping("/analytics")
    public ResponseEntity<AnalyticsResponse> analytics() {
        return ResponseEntity.ok(adminService.analytics());
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<PageResponse<AuditLogView>> auditLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size) {
        return ResponseEntity.ok(auditService.list(page, size));
    }
}
