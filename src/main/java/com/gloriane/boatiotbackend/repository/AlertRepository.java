package com.gloriane.boatiotbackend.repository;

import com.gloriane.boatiotbackend.entity.Alert;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertRepository extends JpaRepository<Alert, Long> { }
