package com.strrs.repository;

import com.strrs.entity.TrafficRule;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TrafficRuleRepository extends JpaRepository<TrafficRule, Long> {

    List<TrafficRule> findByActiveTrueOrderByIdAsc();

    List<TrafficRule> findByIdInAndActiveTrue(Collection<Long> ids);

    Optional<TrafficRule> findByIdAndActiveTrue(Long id);

    boolean existsByActNameAndSectionNoAndJurisdiction(String actName, String sectionNo, String jurisdiction);

    Optional<TrafficRule> findByActNameAndSectionNoAndJurisdiction(String actName, String sectionNo, String jurisdiction);

    long countByActiveTrue();

    @Query("""
            select r from TrafficRule r
            where r.active = true
              and (:category is null or :category = '' or upper(r.category) = upper(:category))
              and (:q is null or :q = ''
                   or lower(r.title) like lower(concat('%', :q, '%'))
                   or lower(r.description) like lower(concat('%', :q, '%'))
                   or lower(r.keywords) like lower(concat('%', :q, '%'))
                   or lower(r.sectionNo) like lower(concat('%', :q, '%')))
            order by r.category asc, r.sectionNo asc
            """)
    Page<TrafficRule> search(@Param("q") String q,
                             @Param("category") String category,
                             Pageable pageable);

    @Query(value = """
            SELECT * FROM traffic_rules
            WHERE is_active = TRUE
              AND MATCH(title, description, keywords) AGAINST (:q IN NATURAL LANGUAGE MODE)
            LIMIT 10
            """, nativeQuery = true)
    List<TrafficRule> fullTextSearch(@Param("q") String q);
}
