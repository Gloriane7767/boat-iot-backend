package com.gloriane.boatiotbackend.simulator;

import com.gloriane.boatiotbackend.entity.Device;
import com.gloriane.boatiotbackend.entity.DeviceStatus;
import com.gloriane.boatiotbackend.repository.DeviceRepository;
import com.gloriane.boatiotbackend.service.ReadingService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

@Component
@RequiredArgsConstructor
// Only created when app.simulator.enabled is true (the default), so tests can switch it off
@ConditionalOnProperty(name = "app.simulator.enabled", havingValue = "true", matchIfMissing = true)
public class SensorSimulator {

    private final DeviceRepository devices;
    private final ReadingService readings;

    private final Random random = new Random();
    private final Map<String, Double> state = new ConcurrentHashMap<>(); // last value per device

    // Runs repeatedly, waiting 5 seconds after each run finishes (value from application.yml)
    @Scheduled(fixedDelayString = "${app.simulator.interval-ms:5000}")
    public void generate() {
        for (Device device : devices.findAll()) {
            if (device.getStatus() != DeviceStatus.ONLINE) continue;
            readings.record(device, "temperature", nextTemperature(device.getId()));
            readings.record(device, "battery", nextBattery(device.getId()));
        }
    }

    // Temperature drifts gently between 15 and 50, like a real sensor
    private double nextTemperature(Long deviceId) {
        String key = "temp:" + deviceId;
        double current = state.getOrDefault(key, 20 + random.nextDouble() * 10);
        double next = Math.max(15, Math.min(50, current + (random.nextDouble() - 0.5) * 3));
        state.put(key, next);
        return round(next);
    }

    // Battery drains slowly and "recharges" to 100 when low
    private double nextBattery(Long deviceId) {
        String key = "bat:" + deviceId;
        double next = state.getOrDefault(key, 100.0) - 0.2;
        if (next < 10) next = 100;
        state.put(key, next);
        return round(next);
    }

    private double round(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
