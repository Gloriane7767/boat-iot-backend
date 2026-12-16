package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.ReadingEvent;
import com.gloriane.boatiotbackend.dto.ReadingRequest;
import com.gloriane.boatiotbackend.dto.ReadingResponse;
import com.gloriane.boatiotbackend.entity.Device;
import com.gloriane.boatiotbackend.entity.Reading;
import com.gloriane.boatiotbackend.exception.ResourceNotFoundException;
import com.gloriane.boatiotbackend.repository.DeviceRepository;
import com.gloriane.boatiotbackend.repository.ReadingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ReadingService {

    private final ReadingRepository readings;
    private final DeviceRepository devices;
    private final AlertEngine alertEngine;
    private final LiveUpdatePublisher publisher;

    public List<ReadingResponse> history(Long deviceId) {
        if (!devices.existsById(deviceId)) {
            throw new ResourceNotFoundException("Device " + deviceId + " not found");
        }
        return readings.findTop100ByDeviceIdOrderByRecordedAtDesc(deviceId)
                .stream().map(ReadingResponse::from).toList();
    }

    public ReadingResponse add(Long deviceId, ReadingRequest req) {
        Device device = devices.findById(deviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Device " + deviceId + " not found"));
        return record(device, req.metric(), req.value());
    }

    /** One entry point for new readings, used by both the API and the simulator. */
    public ReadingResponse record(Device device, String metric, double value) {
        Reading r = new Reading();
        r.setDevice(device);
        r.setMetric(metric);
        r.setValue(value);
        Reading saved = readings.save(r);

        // Publish only AFTER saving, so clients never see data that isn't in the database
        publisher.publishReading(ReadingEvent.from(saved));
        alertEngine.evaluate(saved).forEach(publisher::publishAlert);

        return ReadingResponse.from(saved);
    }
}