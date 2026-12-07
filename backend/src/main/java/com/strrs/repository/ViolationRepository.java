package com.strrs.repository;

import com.strrs.entity.Violation;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ViolationRepository extends JpaRepository<Violation, Long> {

    @EntityGraph(attributePaths = "rule")
    @Query("""
            select v from Violation v
            where (:q is null or :q = ''
                   or lower(v.name) like lower(concat('%', :q, '%'))
                   or lower(v.description) like lower(concat('%', :q, '%')))
            order by v.name asc
            """)
    List<Violation> search(@Param("q") String q);

    @EntityGraph(attributePaths = "rule")
    List<Violation> findByRuleIdIn(Collection<Long> ruleIds);

    @EntityGraph(attributePaths = "rule")
    List<Violation> findByRuleId(Long ruleId);

    long countByRuleId(Long ruleId);
}
