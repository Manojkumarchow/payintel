package com.payintel.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/**
 * Lightweight application-level health endpoint, separate from the Actuator
 * {@code /actuator/health} probe. Useful as a first smoke-test target and a
 * simple liveness check that returns service identity.
 */
@RestController
@RequestMapping("/api")
public class HealthController {

    @GetMapping("/health")
    public HealthResponse health() {
        return new HealthResponse("UP", "payintel-service", Instant.now());
    }

    public record HealthResponse(String status, String service, Instant timestamp) {
    }
}
