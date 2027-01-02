package com.github.diegopacheco.saga.reservation;

import java.util.UUID;

public record Reservation(UUID tripId, TravelService service, State state) {

    public enum State {
        BOOKED,
        CANCELLED
    }
}
