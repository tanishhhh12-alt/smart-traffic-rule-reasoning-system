package com.strrs.service;

import com.strrs.dto.ViolationDtos.PenaltyRequest;
import com.strrs.dto.ViolationDtos.PenaltyView;
import com.strrs.entity.Penalty;
import com.strrs.entity.Violation;
import com.strrs.exception.ResourceNotFoundException;
import com.strrs.repository.PenaltyRepository;
import com.strrs.repository.ViolationRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PenaltyService {

    private final PenaltyRepository penaltyRepository;
    private final ViolationRepository violationRepository;

    public PenaltyService(PenaltyRepository penaltyRepository, ViolationRepository violationRepository) {
        this.penaltyRepository = penaltyRepository;
        this.violationRepository = violationRepository;
    }

    @Transactional
    public List<PenaltyView> findByViolation(Long violationId) {
        if (!violationRepository.existsById(violationId)) {
            throw new ResourceNotFoundException("Violation not found");
        }
        return penaltyRepository.findByViolationId(violationId).stream().map(this::toView).toList();
    }

    @Transactional
    public PenaltyView create(PenaltyRequest request) {
        Violation violation = violationRepository.findById(request.violationId())
                .orElseThrow(() -> new ResourceNotFoundException("Violation not found"));
        Penalty penalty = new Penalty();
        penalty.setViolation(violation);
        apply(penalty, request);
        return toView(penaltyRepository.save(penalty));
    }

    @Transactional
    public PenaltyView update(Long id, PenaltyRequest request) {
        Penalty penalty = penaltyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Penalty not found"));
        Violation violation = violationRepository.findById(request.violationId())
                .orElseThrow(() -> new ResourceNotFoundException("Violation not found"));
        penalty.setViolation(violation);
        apply(penalty, request);
        return toView(penaltyRepository.save(penalty));
    }

    @Transactional
    public void delete(Long id) {
        if (!penaltyRepository.existsById(id)) {
            throw new ResourceNotFoundException("Penalty not found");
        }
        penaltyRepository.deleteById(id);
    }

    public PenaltyView toView(Penalty penalty) {
        Violation violation = penalty.getViolation();
        return new PenaltyView(
                penalty.getId(),
                violation.getId(),
                violation.getName(),
                violation.getSeverity().name(),
                penalty.getVehicleType(),
                penalty.getFirstOffenceFine(),
                penalty.getRepeatOffenceFine(),
                penalty.getImprisonment(),
                penalty.getLicenceAction(),
                penalty.getNotes(),
                violation.getRule().getSectionNo(),
                violation.getRule().getTitle()
        );
    }

    private void apply(Penalty penalty, PenaltyRequest request) {
        penalty.setVehicleType(request.vehicleType().trim().toUpperCase());
        penalty.setFirstOffenceFine(request.firstOffenceFine());
        penalty.setRepeatOffenceFine(request.repeatOffenceFine());
        penalty.setImprisonment(request.imprisonment());
        penalty.setLicenceAction(request.licenceAction());
        penalty.setNotes(request.notes());
    }
}
