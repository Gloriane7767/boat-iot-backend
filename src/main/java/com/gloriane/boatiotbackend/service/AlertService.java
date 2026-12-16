package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.AlertResponse;
import com.gloriane.boatiotbackend.repository.AlertRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AlertService {

    private final AlertRepository alerts;

    @Transactional(readOnly = true)
    public List<AlertResponse> latest() {
        return alerts.findTop50ByOrderByTriggeredAtDesc()
                .stream().map(AlertResponse::from).toList();
    }
}
