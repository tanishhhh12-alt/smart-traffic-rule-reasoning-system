package com.strrs.repository;

import com.strrs.entity.Penalty;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface PenaltyRepository extends JpaRepository<Penalty, Long> {

    @EntityGraph(attributePaths = "violation")
    List<Penalty> findByViolationId(Long violationId);

    @EntityGraph(attributePaths = {"violation", "violation.rule"})
    List<Penalty> findByViolationIdIn(Collection<Long> violationIds);

    long countByViolationId(Long violationId);
}
