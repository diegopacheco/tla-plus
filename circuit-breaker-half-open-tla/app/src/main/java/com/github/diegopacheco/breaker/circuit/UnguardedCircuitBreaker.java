package com.github.diegopacheco.breaker.circuit;

import java.time.Duration;
import java.util.function.LongSupplier;

public class UnguardedCircuitBreaker {

    private final int failureThreshold;
    private final long coolDownNanos;
    private final LongSupplier nanoClock;

    private State state = State.CLOSED;
    private int failures;
    private long openedAt;

    public UnguardedCircuitBreaker(int failureThreshold, Duration coolDown, LongSupplier nanoClock) {
        this.failureThreshold = failureThreshold;
        this.coolDownNanos = coolDown.toNanos();
        this.nanoClock = nanoClock;
    }

    public synchronized boolean allows() {
        if (state == State.OPEN && nanoClock.getAsLong() - openedAt >= coolDownNanos) {
            state = State.HALF_OPEN;
        }
        return state != State.OPEN;
    }

    public synchronized void succeeded() {
        failures = 0;
        if (state == State.HALF_OPEN) {
            state = State.CLOSED;
        }
    }

    public synchronized void failed() {
        failures++;
        if (state == State.HALF_OPEN || failures >= failureThreshold) {
            state = State.OPEN;
            openedAt = nanoClock.getAsLong();
        }
    }

    public synchronized State state() {
        return state;
    }
}
