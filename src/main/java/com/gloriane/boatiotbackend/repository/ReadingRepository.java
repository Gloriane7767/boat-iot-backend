package com.gloriane.boatiotbackend.repository;

import com.gloriane.boatiotbackend.entity.Reading;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ReadingRepository extends JpaRepository<Reading, Long> {

    List<Reading> findTop100ByDeviceIdOrderByRecordedAtDesc(Long deviceId);

    @Modifying
    @Query("delete from Reading r where r.device.id = :deviceId")
    void deleteAllForDevice(@Param("deviceId") Long deviceId);
}

