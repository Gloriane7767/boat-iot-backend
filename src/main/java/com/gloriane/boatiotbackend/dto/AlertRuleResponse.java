package com.gloriane.boatiotbackend.dto;

import com.gloriane.boatiotbackend.entity.AlertRule;
import com.gloriane.boatiotbackend.entity.Operator;

public record AlertRuleResponse(Long id, Long deviceId, String metric, Operator operator, double threshold) {
    public static AlertRuleResponse from(AlertRule rule) {
        return new AlertRuleResponse(rule.getId(), rule.getDevice().getId(), rule.getMetric(), rule.getOperator(), rule.getThreshold());
    }
}
