package com.github.diegopacheco.saga.reservation;

import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class TombstoneReservationService {

    private final ReservationRepository reservations;

    public TombstoneReservationService(ReservationRepository reservations) {
        this.reservations = reservations;
    }

    public boolean book(UUID tripId, TravelService service) {
        return reservations.bookIfAbsent(tripId, service);
    }

    public void cancel(UUID tripId, TravelService service) {
        reservations.cancelOrLeaveTombstone(tripId, service);
    }
}
