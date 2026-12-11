package com.gloriane.boatiotbackend.controller;

import com.gloriane.boatiotbackend.dto.AlertRuleRequest;
import com.gloriane.boatiotbackend.dto.AlertRuleResponse;
import com.gloriane.boatiotbackend.service.AlertRuleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AlertRuleController {

    private final AlertRuleService service;

    @GetMapping("/devices/{deviceId}/rules")
    public List<AlertRuleResponse> list(@PathVariable Long deviceId) {
        return service.findByDevice(deviceId);
    }

    @PostMapping("/devices/{deviceId}/rules")
    @ResponseStatus(HttpStatus.CREATED)
    public AlertRuleResponse create(@PathVariable Long deviceId, @Valid @RequestBody AlertRuleRequest req) {
        return service.create(deviceId, req);
    }

    @DeleteMapping("/rules/{ruleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long ruleId) {
        service.delete(ruleId);
    }
}
