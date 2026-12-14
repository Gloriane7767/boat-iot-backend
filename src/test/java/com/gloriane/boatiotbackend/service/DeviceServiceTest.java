package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.DeviceRequest;
import com.gloriane.boatiotbackend.dto.DeviceResponse;
import com.gloriane.boatiotbackend.exception.ResourceNotFoundException;
import com.gloriane.boatiotbackend.entity.Device;
import com.gloriane.boatiotbackend.repository.DeviceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeviceServiceTest {

    @Mock
    DeviceRepository repo;

    @InjectMocks
    DeviceService service;

    @Test
    void create_savesDeviceAndReturnsIt() {
        when(repo.save(any(Device.class))).thenAnswer(inv -> {
            Device d = inv.getArgument(0);
            d.setId(1L);
            return d;
        });

        DeviceResponse result = service.create(new DeviceRequest("Sensor A", "temperature"));

        assertEquals(1L, result.id());
        assertEquals("Sensor A", result.name());
        verify(repo).save(any(Device.class));
    }

    @Test
    void findById_whenMissing_throwsNotFound() {
        when(repo.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.findById(99L));
    }
}
