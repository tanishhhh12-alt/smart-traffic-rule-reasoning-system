package com.strrs.service;

import com.strrs.dto.CommonDtos.PageResponse;
import com.strrs.dto.RuleDtos.RuleRequest;
import com.strrs.dto.RuleDtos.RuleResponse;
import com.strrs.entity.TrafficRule;
import com.strrs.exception.DuplicateResourceException;
import com.strrs.exception.ResourceNotFoundException;
import com.strrs.repository.TrafficRuleRepository;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RuleService {

    public static final List<String> CATEGORIES = List.of(
            "SIGNAL", "SPEED", "PARKING", "LICENCE", "SAFETY", "EMERGENCY");

    private final TrafficRuleRepository ruleRepository;

    public RuleService(TrafficRuleRepository ruleRepository) {
        this.ruleRepository = ruleRepository;
    }

    public PageResponse<RuleResponse> search(String q, String category, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), clamp(size, 1, 50));
        Page<TrafficRule> result = ruleRepository.search(trimToNull(q), trimToNull(category), pageable);
        return new PageResponse<>(
                result.getContent().stream().map(this::toResponse).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isLast()
        );
    }

    public RuleResponse get(Long id) {
        return toResponse(requireRule(id));
    }

    @Transactional
    public RuleResponse create(RuleRequest request) {
        String jurisdiction = defaultJurisdiction(request.jurisdiction());
        if (ruleRepository.existsByActNameAndSectionNoAndJurisdiction(
                request.actName().trim(), request.sectionNo().trim(), jurisdiction)) {
            throw new DuplicateResourceException("A rule with this act, section and jurisdiction already exists");
        }
        TrafficRule rule = new TrafficRule();
        apply(rule, request);
        return toResponse(ruleRepository.save(rule));
    }

    @Transactional
    public RuleResponse update(Long id, RuleRequest request) {
        TrafficRule rule = ruleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Rule not found"));
        String jurisdiction = defaultJurisdiction(request.jurisdiction());
        ruleRepository.findByActNameAndSectionNoAndJurisdiction(
                        request.actName().trim(), request.sectionNo().trim(), jurisdiction)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new DuplicateResourceException("Another rule already uses this act, section and jurisdiction");
                });
        apply(rule, request);
        return toResponse(ruleRepository.save(rule));
    }

    @Transactional
    public void deactivate(Long id) {
        TrafficRule rule = ruleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Rule not found"));
        rule.setActive(false);
        ruleRepository.save(rule);
    }

    public List<String> categories() {
        return CATEGORIES;
    }

    public TrafficRule requireActiveRule(Long id) {
        return ruleRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("Rule not found"));
    }

    private TrafficRule requireRule(Long id) {
        return ruleRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("Rule not found"));
    }

    private void apply(TrafficRule rule, RuleRequest request) {
        rule.setActName(request.actName().trim());
        rule.setSectionNo(request.sectionNo().trim());
        rule.setTitle(request.title().trim());
        rule.setDescription(request.description().trim());
        rule.setLegalText(trimToNull(request.legalText()));
        rule.setCategory(request.category().trim().toUpperCase());
        rule.setJurisdiction(defaultJurisdiction(request.jurisdiction()));
        rule.setKeywords(trimToNull(request.keywords()));
        rule.setExceptions(trimToNull(request.exceptions()));
        rule.setSourceUrl(trimToNull(request.sourceUrl()));
        rule.setEffectiveFrom(request.effectiveFrom());
        rule.setActive(request.active() == null || request.active());
    }

    private String defaultJurisdiction(String jurisdiction) {
        return jurisdiction == null || jurisdiction.isBlank() ? "India" : jurisdiction.trim();
    }

    private RuleResponse toResponse(TrafficRule rule) {
        return new RuleResponse(
                rule.getId(),
                rule.getActName(),
                rule.getSectionNo(),
                rule.getTitle(),
                rule.getDescription(),
                rule.getLegalText(),
                rule.getCategory(),
                rule.getJurisdiction(),
                rule.getKeywords(),
                rule.getExceptions(),
                rule.getSourceUrl(),
                rule.getEffectiveFrom(),
                Boolean.TRUE.equals(rule.getActive()),
                rule.getCreatedAt(),
                rule.getUpdatedAt()
        );
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
