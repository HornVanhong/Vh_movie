package com.moviewebsite.api.common.health;

import java.time.Instant;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Exposes a lightweight liveness/readiness endpoint without internal configuration details. */
@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

    /** Payload returned by {@link HealthController#health()}. */
    public record HealthResponse(String status, Instant timestamp) {}

    @GetMapping
    public ResponseEntity<HealthResponse> health() {
        return ResponseEntity.ok(new HealthResponse("UP", Instant.now()));
    }
}
