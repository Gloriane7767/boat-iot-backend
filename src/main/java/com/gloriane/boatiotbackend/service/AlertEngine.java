package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.AlertResponse;
import com.gloriane.boatiotbackend.entity.Alert;
import com.gloriane.boatiotbackend.entity.AlertRule;
import com.gloriane.boatiotbackend.entity.Reading;
import com.gloriane.boatiotbackend.repository.AlertRepository;
import com.gloriane.boatiotbackend.repository.AlertRuleRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class AlertEngine {

    private final AlertRuleRepository rules;
    private final AlertRepository alerts;
    private final long cooldownSeconds;

    public AlertEngine(AlertRuleRepository rules,
                       AlertRepository alerts,
                       @Value("${app.alerts.cooldown-seconds:60}") long cooldownSeconds) {
        this.rules = rules;
        this.alerts = alerts;
        this.cooldownSeconds = cooldownSeconds;
    }

    // @Transactional keeps the database session open, so lazy fields (rule.getDevice())
    // can be read when AlertResponse is built. Without it: LazyInitializationException.
    @Transactional
    public List<AlertResponse> evaluate(Reading reading) {
        List<AlertResponse> triggered = new ArrayList<>();

        for (AlertRule rule : rules.findByDeviceId(reading.getDevice().getId())) {
            if (!rule.getMetric().equalsIgnoreCase(reading.getMetric())) continue; // other metric
            if (!isViolated(rule, reading.getValue())) continue;                   // within limits

            Instant since = Instant.now().minusSeconds(cooldownSeconds);
            if (alerts.existsByRuleIdAndTriggeredAtAfter(rule.getId(), since)) continue; // cooldown

            Alert alert = new Alert();
            alert.setRule(rule);
            alert.setValue(reading.getValue());
            triggered.add(AlertResponse.from(alerts.save(alert)));
        }
        return triggered;
    }

    private boolean isViolated(AlertRule rule, double value) {
        return switch (rule.getOperator()) {
            case GREATER_THAN -> value > rule.getThreshold();
            case LESS_THAN -> value < rule.getThreshold();
        };
    }
}
