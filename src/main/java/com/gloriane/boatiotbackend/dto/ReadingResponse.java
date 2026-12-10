package com.gloriane.boatiotbackend.dto;

import com.gloriane.boatiotbackend.entity.Reading;

import java.time.Instant;

public record ReadingResponse(Long id, String metric, double value, Instant recordedAt) {
    public static ReadingResponse from(Reading reading) {
        return new ReadingResponse(reading.getId(), reading.getMetric(), reading.getValue(), reading.getRecordedAt());
    }
}
