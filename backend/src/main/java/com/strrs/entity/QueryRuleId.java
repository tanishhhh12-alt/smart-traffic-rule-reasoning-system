package com.strrs.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class QueryRuleId implements Serializable {

    @Column(name = "query_id", nullable = false)
    private Long queryId;

    @Column(name = "rule_id", nullable = false)
    private Long ruleId;

    public QueryRuleId() {
    }

    public QueryRuleId(Long queryId, Long ruleId) {
        this.queryId = queryId;
        this.ruleId = ruleId;
    }

    public Long getQueryId() {
        return queryId;
    }

    public void setQueryId(Long queryId) {
        this.queryId = queryId;
    }

    public Long getRuleId() {
        return ruleId;
    }

    public void setRuleId(Long ruleId) {
        this.ruleId = ruleId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof QueryRuleId that)) {
            return false;
        }
        return Objects.equals(queryId, that.queryId) && Objects.equals(ruleId, that.ruleId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(queryId, ruleId);
    }
}
