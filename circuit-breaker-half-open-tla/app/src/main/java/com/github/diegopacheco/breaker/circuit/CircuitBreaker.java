package com.github.diegopacheco.breaker.circuit;

import java.time.Duration;
import java.util.Optional;
import java.util.function.LongSupplier;

public class CircuitBreaker {

    public record Snapshot(State state, long generation, int failures) {
    }

    private final int failureThreshold;
    private final long coolDownNanos;
    private final LongSupplier nanoClock;

    private State state = State.CLOSED;
    private long generation;
    private int failures;
    private boolean probing;
    private long openedAt;

    public CircuitBreaker(int failureThreshold, Duration coolDown, LongSupplier nanoClock) {
        this.failureThreshold = failureThreshold;
        this.coolDownNanos = coolDown.toNanos();
        this.nanoClock = nanoClock;
    }

    public synchronized Optional<Permit> tryAcquire() {
        halfOpenAfterCoolDown();
        if (state == State.OPEN || probing) {
            return Optional.empty();
        }
        probing = state == State.HALF_OPEN;
        return Optional.of(new Permit(generation));
    }

    public synchronized void succeeded(Permit permit) {
        if (permit.generation() != generation) {
            return;
        }
        failures = 0;
        if (state == State.HALF_OPEN) {
            moveTo(State.CLOSED);
        }
    }

    public synchronized void failed(Permit permit) {
        if (permit.generation() != generation) {
            return;
        }
        failures++;
        if (state == State.HALF_OPEN || failures >= failureThreshold) {
            openedAt = nanoClock.getAsLong();
            moveTo(State.OPEN);
        }
    }

    public synchronized Snapshot snapshot() {
        halfOpenAfterCoolDown();
        return new Snapshot(state, generation, failures);
    }

    private void halfOpenAfterCoolDown() {
        if (state == State.OPEN && nanoClock.getAsLong() - openedAt >= coolDownNanos) {
            moveTo(State.HALF_OPEN);
        }
    }

    private void moveTo(State next) {
        state = next;
        generation++;
        failures = 0;
        probing = false;
    }
}
