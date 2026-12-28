package com.challenge.fintual.shared.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * The single source of "now" for the application: deposit timestamps (FR-012) and the span of the generated
 * price history (NFR-002). Injecting a {@link Clock} instead of calling {@code Instant.now()} lets tests fix
 * the time.
 */
@Configuration(proxyBeanMethods = false)
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
