package com.gloriane.boatiotbackend.repository;

import com.gloriane.boatiotbackend.entity.AlertRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AlertRuleRepository extends JpaRepository<AlertRule, Long> {
    List<AlertRule> findByDeviceId(Long deviceId);

    @Modifying
    @Query("delete from AlertRule r where r.device.id = :deviceId")
    void deleteAllForDevice(@Param("deviceId") Long deviceId);
}
