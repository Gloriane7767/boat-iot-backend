package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.DeviceRequest;
import com.gloriane.boatiotbackend.dto.DeviceResponse;
import com.gloriane.boatiotbackend.exception.ResourceNotFoundException;
import com.gloriane.boatiotbackend.entity.Device;
import com.gloriane.boatiotbackend.repository.AlertRepository;
import com.gloriane.boatiotbackend.repository.AlertRuleRepository;
import com.gloriane.boatiotbackend.repository.DeviceRepository;
import com.gloriane.boatiotbackend.repository.ReadingRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DeviceService {

    private final DeviceRepository devices;
    private final ReadingRepository readings;
    private final AlertRuleRepository rules;
    private final AlertRepository alerts;

    public List<DeviceResponse> findAll() {
        return devices.findAll().stream().map(DeviceResponse::from).toList();
    }

    public DeviceResponse findById(Long id) {
        return DeviceResponse.from(getOrThrow(id));
    }

    public DeviceResponse create(DeviceRequest req) {
        Device d = new Device();
        d.setName(req.name());
        d.setType(req.type());
        return DeviceResponse.from(devices.save(d));
    }

    public DeviceResponse update(Long id, DeviceRequest req) {
        Device d = getOrThrow(id);
        d.setName(req.name());
        d.setType(req.type());
        return DeviceResponse.from(devices.save(d));
    }

    @Transactional
    public void delete(Long id) {
        Device d = getOrThrow(id);
        alerts.deleteAllForDevice(id);   // children first, then the parent
        rules.deleteAllForDevice(id);
        readings.deleteAllForDevice(id);
        devices.delete(d);
    }
    private Device getOrThrow(Long id) {
        return devices.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Device " + id + " not found"));
    }
}
