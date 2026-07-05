package com.payintel.txn;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

@SpringBootApplication
public class TransactionServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(TransactionServiceApplication.class, args);
    }

    @RestController
    @RequestMapping("/api")
    static class HealthController {
        @GetMapping("/health")
        Map<String, Object> health() {
            return Map.of("status", "UP", "service", "transaction-service", "timestamp", Instant.now());
        }
    }
}
