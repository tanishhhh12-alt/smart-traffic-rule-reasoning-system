package com.strrs.ai;

import com.strrs.entity.TrafficRule;

public record RetrievedRule(TrafficRule rule, double relevance) {
}
