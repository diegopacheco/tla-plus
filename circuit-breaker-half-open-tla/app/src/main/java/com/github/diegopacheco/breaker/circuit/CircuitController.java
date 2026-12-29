package com.github.diegopacheco.breaker.circuit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Optional;

@RestController
@RequestMapping("/api")
public class CircuitController {

    public record DownstreamCall(boolean healthy) {
    }

    private final CircuitBreaker breaker;

    public CircuitController(@Value("${breaker.failure-threshold}") int failureThreshold,
                             @Value("${breaker.cool-down}") Duration coolDown) {
        this.breaker = new CircuitBreaker(failureThreshold, coolDown, System::nanoTime);
    }

    @PostMapping("/calls")
    public ResponseEntity<String> call(@RequestBody DownstreamCall downstream) {
        Optional<Permit> permit = breaker.tryAcquire();
        if (permit.isEmpty()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body("REJECTED");
        }
        if (downstream.healthy()) {
            breaker.succeeded(permit.get());
            return ResponseEntity.ok("SUCCEEDED");
        }
        breaker.failed(permit.get());
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body("FAILED");
    }

    @GetMapping("/breaker")
    public CircuitBreaker.Snapshot breaker() {
        return breaker.snapshot();
    }
}
