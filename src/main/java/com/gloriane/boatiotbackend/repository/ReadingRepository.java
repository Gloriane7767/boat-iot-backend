package com.gloriane.boatiotbackend.repository;

import com.gloriane.boatiotbackend.entity.Reading;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReadingRepository extends JpaRepository<Reading, Long> {
    List<Reading> findByDeviceIdOrderByRecordedAtDesc(Long deviceId);
}
