package com.gloriane.boatiotbackend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Getter @Setter @NoArgsConstructor
public class Reading {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Device device;

    @Column(nullable = false)
    private String metric;          // e.g. "temperature"

    @Column(nullable = false)
    private double value;

    @Column(nullable = false)
    private Instant recordedAt = Instant.now();
}