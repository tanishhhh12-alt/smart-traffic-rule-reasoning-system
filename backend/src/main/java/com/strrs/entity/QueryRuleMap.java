package com.strrs.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "query_rule_map")
public class QueryRuleMap {

    @EmbeddedId
    private QueryRuleId id;

    @Column(name = "relevance_score", precision = 5, scale = 2)
    private BigDecimal relevanceScore;

    public QueryRuleMap() {
    }

    public QueryRuleMap(QueryRuleId id, BigDecimal relevanceScore) {
        this.id = id;
        this.relevanceScore = relevanceScore;
    }

    public QueryRuleId getId() {
        return id;
    }

    public void setId(QueryRuleId id) {
        this.id = id;
    }

    public BigDecimal getRelevanceScore() {
        return relevanceScore;
    }

    public void setRelevanceScore(BigDecimal relevanceScore) {
        this.relevanceScore = relevanceScore;
    }
}
