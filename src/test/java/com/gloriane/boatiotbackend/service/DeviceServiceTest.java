package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.DeviceRequest;
import com.gloriane.boatiotbackend.dto.DeviceResponse;
import com.gloriane.boatiotbackend.entity.Device;
import com.gloriane.boatiotbackend.exception.ResourceNotFoundException;
import com.gloriane.boatiotbackend.repository.AlertRepository;
import com.gloriane.boatiotbackend.repository.AlertRuleRepository;
import com.gloriane.boatiotbackend.repository.DeviceRepository;
import com.gloriane.boatiotbackend.repository.ReadingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeviceServiceTest {

    @Mock DeviceRepository devices;
    @Mock ReadingRepository readings;
    @Mock AlertRuleRepository rules;
    @Mock AlertRepository alerts;
    @InjectMocks DeviceService service;

    private Device device(Long id, String name, String type) {
        Device d = new Device();
        d.setId(id);
        d.setName(name);
        d.setType(type);
        return d;
    }

    @Test
    void findAll_returnsAllDevices() {
        when(devices.findAll()).thenReturn(List.of(
                device(1L, "Sensor A", "temperature"),
                device(2L, "Sensor B", "battery")));

        List<DeviceResponse> result = service.findAll();

        assertEquals(2, result.size());
        assertEquals("Sensor A", result.get(0).name());
    }

    @Test
    void findById_whenExists_returnsDevice() {
        when(devices.findById(1L)).thenReturn(Optional.of(device(1L, "Sensor A", "temperature")));

        DeviceResponse result = service.findById(1L);

        assertEquals(1L, result.id());
        assertEquals("Sensor A", result.name());
    }

    @Test
    void findById_whenMissing_throwsNotFound() {
        when(devices.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.findById(99L));
    }

    @Test
    void create_savesDeviceAndReturnsIt() {
        when(devices.save(any(Device.class))).thenAnswer(inv -> {
            Device d = inv.getArgument(0);
            d.setId(1L);
            return d;
        });

        DeviceResponse result = service.create(new DeviceRequest("Sensor A", "temperature"));

        assertEquals(1L, result.id());
        assertEquals("Sensor A", result.name());
        verify(devices).save(any(Device.class));
    }

    @Test
    void update_changesNameAndType() {
        when(devices.findById(1L)).thenReturn(Optional.of(device(1L, "Old name", "temperature")));
        when(devices.save(any(Device.class))).thenAnswer(inv -> inv.getArgument(0));

        DeviceResponse result = service.update(1L, new DeviceRequest("New name", "humidity"));

        assertEquals("New name", result.name());
        assertEquals("humidity", result.type());
    }

    @Test
    void update_whenMissing_throwsNotFound_andSavesNothing() {
        when(devices.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.update(99L, new DeviceRequest("Name", "type")));

        verify(devices, never()).save(any());
    }

    @Test
    void delete_removesChildrenBeforeTheDevice() {
        Device d = device(1L, "Sensor A", "temperature");
        when(devices.findById(1L)).thenReturn(Optional.of(d));

        service.delete(1L);

        InOrder order = inOrder(alerts, rules, readings, devices);
        order.verify(alerts).deleteAllForDevice(1L);
        order.verify(rules).deleteAllForDevice(1L);
        order.verify(readings).deleteAllForDevice(1L);
        order.verify(devices).delete(d);
    }

    @Test
    void delete_whenMissing_throwsNotFound_andDeletesNothing() {
        when(devices.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.delete(99L));

        verifyNoInteractions(alerts, rules, readings);
        verify(devices, never()).delete(any());
    }
}