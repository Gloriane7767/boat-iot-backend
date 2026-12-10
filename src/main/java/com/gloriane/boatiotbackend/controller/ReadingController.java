package com.gloriane.boatiotbackend.controller;

import com.gloriane.boatiotbackend.dto.ReadingRequest;
import com.gloriane.boatiotbackend.dto.ReadingResponse;
import com.gloriane.boatiotbackend.service.ReadingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/devices/{deviceId}/readings")
@RequiredArgsConstructor
public class ReadingController {

    private final ReadingService service;

    @GetMapping
    public List<ReadingResponse> history(@PathVariable Long deviceId) {
        return service.history(deviceId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReadingResponse add(@PathVariable Long deviceId, @Valid @RequestBody ReadingRequest req) {
        return service.add(deviceId, req);
    }
}