package com.gloriane.boatiotbackend.dto;

import com.gloriane.boatiotbackend.entity.Reading;

import java.time.Instant;

public record ReadingEvent(
        Long deviceId,
        String deviceName,
        String metric,
        double value,
        Instant recordedAt) {

    public static ReadingEvent from(Reading r) {
        return new ReadingEvent(r.getDevice().getId(), r.getDevice().getName(),
                r.getMetric(), r.getValue(), r.getRecordedAt());
    }
}
