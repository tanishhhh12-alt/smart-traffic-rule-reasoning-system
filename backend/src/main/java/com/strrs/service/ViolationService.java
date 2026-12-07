package com.strrs.service;

import com.strrs.dto.ViolationDtos.PenaltyRequest;
import com.strrs.dto.ViolationDtos.PenaltyView;
import com.strrs.dto.ViolationDtos.ViolationCheckResponse;
import com.strrs.dto.ViolationDtos.ViolationRequest;
import com.strrs.dto.ViolationDtos.ViolationView;
import com.strrs.entity.Penalty;
import com.strrs.entity.TrafficRule;
import com.strrs.entity.Violation;
import com.strrs.exception.ResourceNotFoundException;
import com.strrs.repository.PenaltyRepository;
import com.strrs.repository.TrafficRuleRepository;
import com.strrs.repository.ViolationRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ViolationService {

    private final ViolationRepository violationRepository;
    private final PenaltyRepository penaltyRepository;
    private final TrafficRuleRepository ruleRepository;
    private final PenaltyService penaltyService;

    public ViolationService(ViolationRepository violationRepository,
                            PenaltyRepository penaltyRepository,
                            TrafficRuleRepository ruleRepository,
                            PenaltyService penaltyService) {
        this.violationRepository = violationRepository;
        this.penaltyRepository = penaltyRepository;
        this.ruleRepository = ruleRepository;
        this.penaltyService = penaltyService;
    }

    @Transactional
    public List<ViolationView> search(String q) {
        List<Violation> violations = violationRepository.search(trimToNull(q));
        List<Long> ids = violations.stream().map(Violation::getId).toList();
        Map<Long, List<PenaltyView>> penalties = ids.isEmpty()
                ? Map.of()
                : penaltyRepository.findByViolationIdIn(ids).stream()
                        .collect(Collectors.groupingBy(p -> p.getViolation().getId(),
                                Collectors.mapping(penaltyService::toView, Collectors.toList())));
        return violations.stream().map(v -> toView(v, penalties.getOrDefault(v.getId(), List.of()))).toList();
    }

    @Transactional
    public ViolationView get(Long id) {
        Violation violation = requireViolation(id);
        List<PenaltyView> penalties = penaltyRepository.findByViolationId(id).stream()
                .map(penaltyService::toView).toList();
        return toView(violation, penalties);
    }

    @Transactional
    public ViolationView create(ViolationRequest request) {
        TrafficRule rule = ruleRepository.findByIdAndActiveTrue(request.ruleId())
                .orElseThrow(() -> new ResourceNotFoundException("Rule not found"));
        Violation violation = new Violation();
        violation.setRule(rule);
        apply(violation, request);
        return toView(violationRepository.save(violation), List.of());
    }

    @Transactional
    public ViolationView update(Long id, ViolationRequest request) {
        Violation violation = requireViolation(id);
        TrafficRule rule = ruleRepository.findById(request.ruleId())
                .orElseThrow(() -> new ResourceNotFoundException("Rule not found"));
        violation.setRule(rule);
        apply(violation, request);
        List<PenaltyView> penalties = penaltyRepository.findByViolationId(id).stream()
                .map(penaltyService::toView).toList();
        return toView(violationRepository.save(violation), penalties);
    }

    @Transactional
    public void delete(Long id) {
        Violation violation = requireViolation(id);
        violationRepository.delete(violation);
    }

    @Transactional
    public PenaltyView addPenalty(PenaltyRequest request) {
        return penaltyService.create(request);
    }

    @Transactional
    public ViolationCheckResponse check(Long violationId, String vehicleType, String offence) {
        Violation violation = requireViolation(violationId);
        List<Penalty> penalties = penaltyRepository.findByViolationId(violationId);
        if (penalties.isEmpty()) {
            TrafficRule rule = violation.getRule();
            return new ViolationCheckResponse(
                    violation.getId(), violation.getName(), violation.getSeverity().name(),
                    rule.getSectionNo(), rule.getTitle(), rule.getActName(),
                    vehicleType == null ? "ALL" : vehicleType.toUpperCase(),
                    isRepeat(offence) ? "2nd+" : "1st",
                    null, null, null, null,
                    "No penalty record is available for this violation yet.",
                    rule.getSourceUrl());
        }
        String normalizedVehicle = vehicleType == null || vehicleType.isBlank()
                ? "ALL" : vehicleType.trim().toUpperCase();
        Penalty chosen = choosePenalty(penalties, normalizedVehicle);
        boolean repeat = isRepeat(offence);
        BigDecimal fine = repeat
                ? firstNonNull(chosen.getRepeatOffenceFine(), chosen.getFirstOffenceFine())
                : chosen.getFirstOffenceFine();
        TrafficRule rule = violation.getRule();
        return new ViolationCheckResponse(
                violation.getId(),
                violation.getName(),
                violation.getSeverity().name(),
                rule.getSectionNo(),
                rule.getTitle(),
                rule.getActName(),
                chosen.getVehicleType(),
                repeat ? "2nd+" : "1st",
                fine,
                chosen.getRepeatOffenceFine(),
                chosen.getImprisonment(),
                chosen.getLicenceAction(),
                chosen.getNotes(),
                rule.getSourceUrl()
        );
    }

    private Penalty choosePenalty(List<Penalty> penalties, String vehicleType) {
        return penalties.stream()
                .filter(p -> p.getVehicleType().equalsIgnoreCase(vehicleType))
                .findFirst()
                .orElseGet(() -> penalties.stream()
                        .filter(p -> "ALL".equalsIgnoreCase(p.getVehicleType()))
                        .findFirst()
                        .orElseGet(() -> penalties.stream()
                                .min(Comparator.comparing(p -> p.getFirstOffenceFine() == null
                                        ? BigDecimal.ZERO : p.getFirstOffenceFine()))
                                .orElse(penalties.get(0))));
    }

    private boolean isRepeat(String offence) {
        if (offence == null) {
            return false;
        }
        String value = offence.trim().toLowerCase();
        return value.contains("2") || value.contains("second") || value.contains("repeat");
    }

    private BigDecimal firstNonNull(BigDecimal first, BigDecimal second) {
        return first != null ? first : second;
    }

    private Violation requireViolation(Long id) {
        return violationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Violation not found"));
    }

    private void apply(Violation violation, ViolationRequest request) {
        violation.setName(request.name().trim());
        violation.setDescription(trimToNull(request.description()));
        if (request.severity() != null) {
            violation.setSeverity(request.severity());
        }
    }

    private ViolationView toView(Violation violation, List<PenaltyView> penalties) {
        TrafficRule rule = violation.getRule();
        return new ViolationView(
                violation.getId(),
                rule.getId(),
                rule.getSectionNo(),
                rule.getTitle(),
                rule.getActName(),
                violation.getName(),
                violation.getDescription(),
                violation.getSeverity().name(),
                penalties
        );
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
