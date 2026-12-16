package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.AlertResponse;
import com.gloriane.boatiotbackend.dto.ReadingEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LiveUpdatePublisher {

    // Spring's tool for sending a message to a topic
    private final SimpMessagingTemplate messaging;

    public void publishReading(ReadingEvent event) {
        messaging.convertAndSend("/topic/readings", event);   // converted to JSON automatically
    }

    public void publishAlert(AlertResponse alert) {
        messaging.convertAndSend("/topic/alerts", alert);
    }
}