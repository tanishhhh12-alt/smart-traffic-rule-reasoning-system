package com.strrs.repository;

import com.strrs.entity.AiQueryHistory;
import com.strrs.entity.Verdict;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AiQueryHistoryRepository extends JpaRepository<AiQueryHistory, Long> {

    Page<AiQueryHistory> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Page<AiQueryHistory> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Optional<AiQueryHistory> findByIdAndUserId(Long id, Long userId);

    List<AiQueryHistory> findTop5ByUserIdOrderByCreatedAtDesc(Long userId);

    long countByUserId(Long userId);

    long countByCreatedAtAfter(LocalDateTime after);

    @Query("select coalesce(avg(h.confidenceScore), 0) from AiQueryHistory h")
    Double averageConfidence();

    @Query("select h.verdict, count(h) from AiQueryHistory h group by h.verdict")
    List<Object[]> countByVerdict();

    @Query(value = """
            SELECT tr.category, COUNT(*)
            FROM query_rule_map qrm
            JOIN traffic_rules tr ON tr.id = qrm.rule_id
            GROUP BY tr.category
            ORDER BY COUNT(*) DESC
            """, nativeQuery = true)
    List<Object[]> topCategories();

    @Query("select h from AiQueryHistory h where h.confidenceScore < 60 order by h.createdAt desc")
    List<AiQueryHistory> findLowConfidence(Pageable pageable);

    @Query("select h from AiQueryHistory h where h.createdAt >= :from order by h.createdAt asc")
    List<AiQueryHistory> findRecent(@Param("from") LocalDateTime from);

    long countByVerdict(Verdict verdict);

    long countByUserIdAndVerdict(Long userId, Verdict verdict);

    void deleteByUserId(Long userId);
}
