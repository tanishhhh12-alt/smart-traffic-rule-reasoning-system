package com.strrs.controller;

import com.strrs.dto.ViolationDtos.PenaltyRequest;
import com.strrs.dto.ViolationDtos.PenaltyView;
import com.strrs.service.AuditService;
import com.strrs.service.PenaltyService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/penalties")
public class PenaltyController {

    private final PenaltyService penaltyService;
    private final AuditService auditService;

    public PenaltyController(PenaltyService penaltyService, AuditService auditService) {
        this.penaltyService = penaltyService;
        this.auditService = auditService;
    }

    @GetMapping
    public ResponseEntity<List<PenaltyView>> byViolation(@RequestParam Long violationId) {
        return ResponseEntity.ok(penaltyService.findByViolation(violationId));
    }

    @PostMapping
    public ResponseEntity<PenaltyView> create(@Valid @RequestBody PenaltyRequest request) {
        PenaltyView created = penaltyService.create(request);
        auditService.log("CREATE_PENALTY", "Penalty", created.id(),
                "Violation " + created.violationId());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<PenaltyView> update(@PathVariable Long id,
                                              @Valid @RequestBody PenaltyRequest request) {
        PenaltyView updated = penaltyService.update(id, request);
        auditService.log("UPDATE_PENALTY", "Penalty", id, "Violation " + updated.violationId());
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        penaltyService.delete(id);
        auditService.log("DELETE_PENALTY", "Penalty", id, "Penalty deleted");
        return ResponseEntity.noContent().build();
    }
}
