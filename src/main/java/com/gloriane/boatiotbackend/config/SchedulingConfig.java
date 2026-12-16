package com.gloriane.boatiotbackend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling   // without this, @Scheduled methods are silently ignored
public class SchedulingConfig { }
