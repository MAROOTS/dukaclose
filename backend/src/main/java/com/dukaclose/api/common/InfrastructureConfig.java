package com.dukaclose.api.common;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class InfrastructureConfig {

    @Bean
    Clock systemClock() {
        return Clock.systemUTC();
    }
}