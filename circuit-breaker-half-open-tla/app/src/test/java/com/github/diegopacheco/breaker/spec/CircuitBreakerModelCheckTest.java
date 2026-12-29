package com.github.diegopacheco.breaker.spec;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class CircuitBreakerModelCheckTest {

    @Test
    void tlcFindsThatEveryCallIsAProbeWhenHalfOpen() throws Exception {
        TlcResult result = Tlc.check("CircuitBreaker", "CircuitBreakerProbeFlood");

        assertTrue(result.violated("AtMostOneProbe"), result.describe());
        assertTrue(result.lastState().contains("c2 :> \"calling\" @@ c3 :> \"calling\""),
                "two probes hit a service that is still recovering, " + result.describe());
    }

    @Test
    void tlcFindsTheStaleSuccessThatClosesTheBreaker() throws Exception {
        TlcResult result = Tlc.check("CircuitBreaker", "CircuitBreakerStaleSuccess");

        assertTrue(result.violated("OnlyAProbeClosesTheBreaker"), result.describe());
        assertTrue(result.lastState().contains("/\\ closedByStaleCall = TRUE"),
                "a call started before the outage closed the breaker, " + result.describe());
    }

    @Test
    void tlcProvesPermitsAllowOneProbeAndIgnoreStaleResults() throws Exception {
        TlcResult result = Tlc.check("CircuitBreaker", "CircuitBreakerSafe");

        assertTrue(result.noErrorFound(), result.describe());
    }
}
