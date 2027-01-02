package com.github.diegopacheco.saga.trip;

import java.util.UUID;

public record Trip(UUID id, State state) {

    public enum State {
        RUNNING,
        COMPLETED,
        CANCELLED
    }
}
