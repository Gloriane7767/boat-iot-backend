package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.AlertResponse;
import com.gloriane.boatiotbackend.entity.Alert;
import com.gloriane.boatiotbackend.entity.AlertRule;
import com.gloriane.boatiotbackend.entity.Device;
import com.gloriane.boatiotbackend.entity.Operator;
import com.gloriane.boatiotbackend.entity.Reading;
import com.gloriane.boatiotbackend.repository.AlertRepository;
import com.gloriane.boatiotbackend.repository.AlertRuleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AlertEngineTest {

    @Mock AlertRuleRepository rules;
    @Mock AlertRepository alerts;

    AlertEngine engine;

    @BeforeEach
    void setUp() {
        engine = new AlertEngine(rules, alerts, 60);
    }

    private Device device() {
        Device d = new Device();
        d.setId(1L);
        d.setName("Engine sensor");
        return d;
    }

    private AlertRule rule(Device d, String metric, Operator op, double threshold) {
        AlertRule r = new AlertRule();
        r.setId(10L);
        r.setDevice(d);
        r.setMetric(metric);
        r.setOperator(op);
        r.setThreshold(threshold);
        return r;
    }

    private Reading reading(Device d, String metric, double value) {
        Reading r = new Reading();
        r.setDevice(d);
        r.setMetric(metric);
        r.setValue(value);
        return r;
    }

    @Test
    void createsAlert_whenValueAboveThreshold() {
        Device d = device();
        when(rules.findByDeviceId(1L))
                .thenReturn(List.of(rule(d, "temperature", Operator.GREATER_THAN, 40)));
        when(alerts.existsByRuleIdAndTriggeredAtAfter(eq(10L), any(Instant.class))).thenReturn(false);
        when(alerts.save(any(Alert.class))).thenAnswer(inv -> inv.getArgument(0));

        List<AlertResponse> result = engine.evaluate(reading(d, "temperature", 45));

        assertEquals(1, result.size());
        assertEquals(45, result.get(0).value());
        verify(alerts).save(any(Alert.class));
    }

    @Test
    void createsAlert_whenValueBelowThreshold_withLessThanRule() {
        Device d = device();
        when(rules.findByDeviceId(1L))
                .thenReturn(List.of(rule(d, "battery", Operator.LESS_THAN, 20)));
        when(alerts.existsByRuleIdAndTriggeredAtAfter(eq(10L), any(Instant.class))).thenReturn(false);
        when(alerts.save(any(Alert.class))).thenAnswer(inv -> inv.getArgument(0));

        assertEquals(1, engine.evaluate(reading(d, "battery", 12)).size());
    }

    @Test
    void noAlert_whenValueWithinLimit() {
        Device d = device();
        when(rules.findByDeviceId(1L))
                .thenReturn(List.of(rule(d, "temperature", Operator.GREATER_THAN, 40)));

        assertTrue(engine.evaluate(reading(d, "temperature", 30)).isEmpty());
        verify(alerts, never()).save(any());
    }

    @Test
    void noAlert_whenRuleIsForAnotherMetric() {
        Device d = device();
        when(rules.findByDeviceId(1L))
                .thenReturn(List.of(rule(d, "battery", Operator.LESS_THAN, 20)));

        assertTrue(engine.evaluate(reading(d, "temperature", 5)).isEmpty());
        verify(alerts, never()).save(any());
    }

    @Test
    void noAlert_whenRuleIsStillInCooldown() {
        Device d = device();
        when(rules.findByDeviceId(1L))
                .thenReturn(List.of(rule(d, "temperature", Operator.GREATER_THAN, 40)));
        when(alerts.existsByRuleIdAndTriggeredAtAfter(eq(10L), any(Instant.class))).thenReturn(true);

        assertTrue(engine.evaluate(reading(d, "temperature", 45)).isEmpty());
        verify(alerts, never()).save(any());
    }
}