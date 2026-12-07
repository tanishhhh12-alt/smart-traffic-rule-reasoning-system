package com.strrs.repository;

import com.strrs.entity.TrafficSign;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface TrafficSignRepository extends JpaRepository<TrafficSign, Long> {

    @EntityGraph(attributePaths = "rule")
    List<TrafficSign> findAllByOrderByCategoryAscNameAsc();

    @EntityGraph(attributePaths = "rule")
    List<TrafficSign> findByRuleIdIn(Collection<Long> ruleIds);

    List<TrafficSign> findByNameContainingIgnoreCaseOrderByNameAsc(String name);
}
