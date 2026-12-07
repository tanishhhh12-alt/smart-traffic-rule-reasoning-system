package com.strrs.repository;

import com.strrs.entity.Feedback;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FeedbackRepository extends JpaRepository<Feedback, Long> {

    Page<Feedback> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @Query("select coalesce(avg(f.rating), 0) from Feedback f")
    Double averageRating();

    long countByRatingGreaterThanEqual(int rating);

    /**
     * Feedback survives history deletion, matching the MySQL schema's
     * ON DELETE SET NULL rule. Bulk updates keep the H2 dev schema consistent.
     */
    @Modifying
    @Query("update Feedback f set f.query = null where f.query.id = :queryId")
    void detachFromQuery(@Param("queryId") Long queryId);

    @Modifying
    @Query("update Feedback f set f.query = null where f.query.id in " +
            "(select h.id from AiQueryHistory h where h.user.id = :userId)")
    void detachFromUserQueries(@Param("userId") Long userId);
}
