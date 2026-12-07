package com.strrs.controller;

import com.strrs.dto.ViolationDtos.ViolationCheckResponse;
import com.strrs.dto.ViolationDtos.ViolationRequest;
import com.strrs.dto.ViolationDtos.ViolationView;
import com.strrs.service.AuditService;
import com.strrs.service.ViolationService;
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
@RequestMapping("/api/violations")
public class ViolationController {

    private final ViolationService violationService;
    private final AuditService auditService;

    public ViolationController(ViolationService violationService, AuditService auditService) {
        this.violationService = violationService;
        this.auditService = auditService;
    }

    @GetMapping
    public ResponseEntity<List<ViolationView>> search(@RequestParam(required = false) String q) {
        return ResponseEntity.ok(violationService.search(q));
    }

    @GetMapping("/check")
    public ResponseEntity<ViolationCheckResponse> check(
            @RequestParam Long violationId,
            @RequestParam(required = false) String vehicleType,
            @RequestParam(required = false) String offence) {
        return ResponseEntity.ok(violationService.check(violationId, vehicleType, offence));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ViolationView> get(@PathVariable Long id) {
        return ResponseEntity.ok(violationService.get(id));
    }

    @PostMapping
    public ResponseEntity<ViolationView> create(@Valid @RequestBody ViolationRequest request) {
        ViolationView created = violationService.create(request);
        auditService.log("CREATE_VIOLATION", "Violation", created.id(), created.name());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ViolationView> update(@PathVariable Long id,
                                                @Valid @RequestBody ViolationRequest request) {
        ViolationView updated = violationService.update(id, request);
        auditService.log("UPDATE_VIOLATION", "Violation", id, updated.name());
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        violationService.delete(id);
        auditService.log("DELETE_VIOLATION", "Violation", id, "Violation deleted");
        return ResponseEntity.noContent().build();
    }
}
