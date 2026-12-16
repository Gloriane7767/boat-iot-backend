package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.AlertRuleRequest;
import com.gloriane.boatiotbackend.dto.AlertRuleResponse;
import com.gloriane.boatiotbackend.entity.AlertRule;
import com.gloriane.boatiotbackend.exception.ResourceNotFoundException;
import com.gloriane.boatiotbackend.repository.AlertRepository;
import com.gloriane.boatiotbackend.repository.AlertRuleRepository;
import com.gloriane.boatiotbackend.repository.DeviceRepository;
import com.gloriane.boatiotbackend.entity.Device;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;


import java.util.List;

@Service
@RequiredArgsConstructor
public class AlertRuleService {

    private final AlertRuleRepository rules;
    private final DeviceRepository devices;
    private final AlertRepository alerts;

    public List<AlertRuleResponse> findByDevice(Long deviceId) {
        return rules.findByDeviceId(deviceId).stream().map(AlertRuleResponse::from).toList();
    }

    public AlertRuleResponse create(Long deviceId, AlertRuleRequest req) {
        Device device = devices.findById(deviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Device " + deviceId + " not found"));
        AlertRule rule = new AlertRule();
        rule.setDevice(device);
        rule.setMetric(req.metric());
        rule.setOperator(req.operator());
        rule.setThreshold(req.threshold());
        return AlertRuleResponse.from(rules.save(rule));
    }

    @Transactional
    public void delete(Long ruleId) {
        AlertRule rule = rules.findById(ruleId)
                .orElseThrow(() -> new ResourceNotFoundException("Rule " + ruleId + " not found"));
        alerts.deleteAllForRule(ruleId);
        rules.delete(rule);
    }
}
