package com.gloriane.boatiotbackend.repository;

import com.gloriane.boatiotbackend.entity.Device;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeviceRepository extends JpaRepository<Device, Long> {
}
