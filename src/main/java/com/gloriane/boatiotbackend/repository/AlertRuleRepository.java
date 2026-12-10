package com.gloriane.boatiotbackend.repository;

import com.gloriane.boatiotbackend.entity.AlertRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AlertRuleRepository extends JpaRepository<AlertRule, Long> {
    List<AlertRule> findByDeviceId(Long deviceId);
}
