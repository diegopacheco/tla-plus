package com.github.diegopacheco.saga.trip;

import com.github.diegopacheco.saga.reservation.Reservation;
import com.github.diegopacheco.saga.reservation.ReservationRepository;
import com.github.diegopacheco.saga.reservation.TombstoneReservationService;
import com.github.diegopacheco.saga.reservation.TravelService;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class TripSaga {

    private final TripRepository trips;
    private final ReservationRepository reservations;
    private final TombstoneReservationService service;

    public TripSaga(TripRepository trips, ReservationRepository reservations, TombstoneReservationService service) {
        this.trips = trips;
        this.reservations = reservations;
        this.service = service;
    }

    public UUID start() {
        UUID id = UUID.randomUUID();
        trips.start(id);
        return id;
    }

    public boolean complete(UUID id) {
        long booked = reservations.findByTrip(id).stream()
                .filter(r -> r.state() == Reservation.State.BOOKED)
                .count();
        return booked == TravelService.values().length && trips.finish(id, Trip.State.COMPLETED);
    }

    public boolean timeout(UUID id) {
        if (!trips.finish(id, Trip.State.CANCELLED)) {
            return false;
        }
        for (TravelService travel : TravelService.values()) {
            service.cancel(id, travel);
        }
        return true;
    }
}
