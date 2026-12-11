package com.gloriane.boatiotbackend.dto;

import com.gloriane.boatiotbackend.entity.Device;
import com.gloriane.boatiotbackend.entity.DeviceStatus;

public record DeviceResponse(Long id, String name, String type, DeviceStatus status) {
    public static DeviceResponse from(Device d) {
        return new DeviceResponse(d.getId(), d.getName(), d.getType(), d.getStatus());
    }
}
