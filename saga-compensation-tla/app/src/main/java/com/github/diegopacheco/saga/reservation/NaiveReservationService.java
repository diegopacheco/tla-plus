package com.github.diegopacheco.saga.reservation;

import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class NaiveReservationService {

    private final ReservationRepository reservations;

    public NaiveReservationService(ReservationRepository reservations) {
        this.reservations = reservations;
    }

    public boolean book(UUID tripId, TravelService service) {
        return reservations.bookIfAbsent(tripId, service);
    }

    public void cancel(UUID tripId, TravelService service) {
        reservations.cancelExisting(tripId, service);
    }
}
