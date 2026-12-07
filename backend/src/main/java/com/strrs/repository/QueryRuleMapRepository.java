package com.strrs.repository;

import com.strrs.entity.QueryRuleId;
import com.strrs.entity.QueryRuleMap;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface QueryRuleMapRepository extends JpaRepository<QueryRuleMap, QueryRuleId> {
    List<QueryRuleMap> findByIdQueryId(Long queryId);
    void deleteByIdQueryId(Long queryId);

    @Modifying
    @Query("delete from QueryRuleMap q where q.id.queryId = :queryId")
    void deleteAllByQueryId(@Param("queryId") Long queryId);

    @Modifying
    @Query("delete from QueryRuleMap q where q.id.queryId in " +
            "(select h.id from AiQueryHistory h where h.user.id = :userId)")
    void deleteAllByUserId(@Param("userId") Long userId);
}
