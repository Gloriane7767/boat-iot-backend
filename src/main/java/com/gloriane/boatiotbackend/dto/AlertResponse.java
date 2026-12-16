package com.gloriane.boatiotbackend.dto;

import com.gloriane.boatiotbackend.entity.Alert;
import com.gloriane.boatiotbackend.entity.AlertRule;
import com.gloriane.boatiotbackend.entity.Device;
import com.gloriane.boatiotbackend.entity.Operator;

import java.time.Instant;

public record AlertResponse(
        Long id,
        Long deviceId,
        String deviceName,
        String metric,
        Operator operator,
        double threshold,
        double value,
        Instant triggeredAt) {

    public static AlertResponse from(Alert a) {
        AlertRule r = a.getRule();
        Device d = r.getDevice();
        return new AlertResponse(a.getId(), d.getId(), d.getName(),
                r.getMetric(), r.getOperator(), r.getThreshold(),
                a.getValue(), a.getTriggeredAt());
    }
}
