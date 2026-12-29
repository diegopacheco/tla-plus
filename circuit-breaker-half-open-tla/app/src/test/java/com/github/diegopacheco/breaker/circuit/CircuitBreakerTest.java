package com.github.diegopacheco.breaker.circuit;

import com.github.diegopacheco.breaker.Concurrently;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CircuitBreakerTest {

    private static final Duration COOL_DOWN = Duration.ofSeconds(1);

    private final AtomicLong clock = new AtomicLong();
    private final CircuitBreaker guarded = new CircuitBreaker(1, COOL_DOWN, clock::get);
    private final UnguardedCircuitBreaker unguarded = new UnguardedCircuitBreaker(1, COOL_DOWN, clock::get);

    @Test
    void tlcProbeFloodTraceSendsEveryCallToARecoveringService() {
        assertTrue(unguarded.allows());
        unguarded.failed();
        coolDown();

        assertTrue(unguarded.allows());
        assertTrue(unguarded.allows(), "the second probe goes out before the first one answered");
    }

    @Test
    void tlcStaleSuccessTraceClosesTheBreakerWithoutAnyProbe() {
        assertTrue(unguarded.allows());
        assertTrue(unguarded.allows());
        unguarded.failed();
        coolDown();
        unguarded.allows();
        unguarded.succeeded();

        assertEquals(State.CLOSED, unguarded.state(), "the slow call started before the outage closed the breaker");
    }

    @Test
    void staleSuccessIsIgnoredByItsOldGeneration() {
        Permit slow = guarded.tryAcquire().orElseThrow();
        guarded.failed(guarded.tryAcquire().orElseThrow());
        coolDown();
        assertEquals(State.HALF_OPEN, guarded.snapshot().state());

        guarded.succeeded(slow);
        assertEquals(State.HALF_OPEN, guarded.snapshot().state());

        guarded.succeeded(guarded.tryAcquire().orElseThrow());
        assertEquals(State.CLOSED, guarded.snapshot().state(), "a real probe still closes it");
    }

    @Test
    void staleFailureDoesNotReopenARecoveredBreaker() {
        Permit slow = guarded.tryAcquire().orElseThrow();
        guarded.failed(guarded.tryAcquire().orElseThrow());
        coolDown();
        guarded.succeeded(guarded.tryAcquire().orElseThrow());

        guarded.failed(slow);

        assertEquals(State.CLOSED, guarded.snapshot().state());
    }

    @Test
    void failedProbeOpensTheBreakerForAnotherCoolDown() {
        guarded.failed(guarded.tryAcquire().orElseThrow());
        coolDown();
        guarded.failed(guarded.tryAcquire().orElseThrow());

        assertEquals(Optional.empty(), guarded.tryAcquire());
        coolDown();
        assertTrue(guarded.tryAcquire().isPresent());
    }

    @Test
    void onlyOneOfManyConcurrentCallsBecomesTheProbe() throws Exception {
        for (int round = 0; round < 200; round++) {
            CircuitBreaker breaker = new CircuitBreaker(1, COOL_DOWN, clock::get);
            breaker.failed(breaker.tryAcquire().orElseThrow());
            coolDown();
            List<Callable<Optional<Permit>>> calls = Collections.nCopies(16, breaker::tryAcquire);

            assertEquals(1, Concurrently.run(calls).stream().filter(Optional::isPresent).count());
        }
    }

    private void coolDown() {
        clock.addAndGet(COOL_DOWN.toNanos());
    }
}
