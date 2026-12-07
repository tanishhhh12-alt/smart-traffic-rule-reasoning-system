package com.strrs.controller;

import com.strrs.dto.CommonDtos.PageResponse;
import com.strrs.dto.RuleDtos.RuleRequest;
import com.strrs.dto.RuleDtos.RuleResponse;
import com.strrs.service.AuditService;
import com.strrs.service.RuleService;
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
@RequestMapping("/api/rules")
public class RuleController {

    private final RuleService ruleService;
    private final AuditService auditService;

    public RuleController(RuleService ruleService, AuditService auditService) {
        this.ruleService = ruleService;
        this.auditService = auditService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<RuleResponse>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "9") int size) {
        return ResponseEntity.ok(ruleService.search(q, category, page, size));
    }

    @GetMapping("/categories")
    public ResponseEntity<List<String>> categories() {
        return ResponseEntity.ok(ruleService.categories());
    }

    @GetMapping("/{id}")
    public ResponseEntity<RuleResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(ruleService.get(id));
    }

    @PostMapping
    public ResponseEntity<RuleResponse> create(@Valid @RequestBody RuleRequest request) {
        RuleResponse created = ruleService.create(request);
        auditService.log("CREATE_RULE", "TrafficRule", created.id(), "Section " + created.sectionNo());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<RuleResponse> update(@PathVariable Long id,
                                               @Valid @RequestBody RuleRequest request) {
        RuleResponse updated = ruleService.update(id, request);
        auditService.log("UPDATE_RULE", "TrafficRule", id, "Section " + updated.sectionNo());
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        ruleService.deactivate(id);
        auditService.log("DEACTIVATE_RULE", "TrafficRule", id, "Rule soft-deactivated");
        return ResponseEntity.noContent().build();
    }
}
