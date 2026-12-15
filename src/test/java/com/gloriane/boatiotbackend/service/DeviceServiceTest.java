package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.repository.AlertRepository;
import com.gloriane.boatiotbackend.repository.AlertRuleRepository;
import com.gloriane.boatiotbackend.repository.ReadingRepository;
import org.mockito.InOrder;

import com.gloriane.boatiotbackend.exception.ResourceNotFoundException;
import com.gloriane.boatiotbackend.entity.Device;
import com.gloriane.boatiotbackend.repository.DeviceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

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

    @Test
    void delete_removesChildrenBeforeTheDevice() {
        Device d = new Device();
        d.setId(1L);
        d.setName("Sensor A");
        d.setType("temperature");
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
