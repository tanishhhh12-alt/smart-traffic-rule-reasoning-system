package com.strrs.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.strrs.dto.AdminDtos.AuditLogView;
import com.strrs.dto.CommonDtos.PageResponse;
import com.strrs.entity.AdminAuditLog;
import com.strrs.entity.User;
import com.strrs.repository.AdminAuditLogRepository;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class AuditService {

    private final AdminAuditLogRepository auditLogRepository;
    private final CurrentUserService currentUserService;
    private final ObjectMapper objectMapper;

    public AuditService(AdminAuditLogRepository auditLogRepository,
                        CurrentUserService currentUserService,
                        ObjectMapper objectMapper) {
        this.auditLogRepository = auditLogRepository;
        this.currentUserService = currentUserService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void log(String action, String entity, Long entityId, String details) {
        User admin = currentUserService.requireUser();
        AdminAuditLog log = new AdminAuditLog();
        log.setAdmin(admin);
        log.setAction(action);
        log.setEntity(entity);
        log.setEntityId(entityId);
        log.setDetails(toJson(details));
        auditLogRepository.save(log);
    }

    @Transactional
    public PageResponse<AuditLogView> list(int page, int size) {
        Page<AdminAuditLog> result = auditLogRepository.findAllByOrderByCreatedAtDesc(
                PageRequest.of(Math.max(0, page), Math.max(1, Math.min(50, size))));
        return new PageResponse<>(
                result.getContent().stream().map(l -> new AuditLogView(
                        l.getId(),
                        l.getAdmin().getName(),
                        l.getAction(),
                        l.getEntity(),
                        l.getEntityId(),
                        fromJson(l.getDetails()),
                        l.getCreatedAt()
                )).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isLast()
        );
    }

    /**
     * Audit details are stored in a JSON column, so the free-text message is wrapped
     * in a small JSON object. This keeps the schema exactly as designed while still
     * allowing a human-readable message in the API response.
     */
    private String toJson(String details) {
        if (details == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(Map.of("message", details));
        } catch (Exception ex) {
            return "{\"message\":\"Audit detail could not be serialised.\"}";
        }
    }

    private String fromJson(String details) {
        if (details == null || details.isBlank()) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(details);
            JsonNode message = node.get("message");
            return message != null && message.isTextual() ? message.asText() : details;
        } catch (Exception ex) {
            return details;
        }
    }
}
