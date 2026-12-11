package com.gloriane.boatiotbackend.service;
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

    public List<ReadingResponse> history(Long deviceId) {
        if (!devices.existsById(deviceId)) {
            throw new ResourceNotFoundException("Device " + deviceId + " not found");
        }
        return readings.findByDeviceIdOrderByRecordedAtDesc(deviceId)
                .stream().map(ReadingResponse::from).toList();
    }

    public ReadingResponse add(Long deviceId, ReadingRequest req) {
        Device device = devices.findById(deviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Device " + deviceId + " not found"));
        Reading r = new Reading();
        r.setDevice(device);
        r.setMetric(req.metric());
        r.setValue(req.value());
        return ReadingResponse.from(readings.save(r));
    }
}
