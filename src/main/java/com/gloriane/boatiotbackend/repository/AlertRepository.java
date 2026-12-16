package com.gloriane.boatiotbackend.repository;

import com.gloriane.boatiotbackend.entity.Alert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface AlertRepository extends JpaRepository<Alert, Long> {
    // "Has this rule already fired since this time?" (the cooldown check)
    boolean existsByRuleIdAndTriggeredAtAfter(Long ruleId, Instant since);

    List<Alert> findTop50ByOrderByTriggeredAtDesc();

    @Modifying
    @Query("delete from Alert a where a.rule.id = :ruleId")
    void deleteAllForRule(@Param("ruleId") Long ruleId);

    @Modifying
    @Query("delete from Alert a where a.rule.id in "
            + "(select r.id from AlertRule r where r.device.id = :deviceId)")
    void deleteAllForDevice(@Param("deviceId") Long deviceId);
}

