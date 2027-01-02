package com.github.diegopacheco.saga.trip;

import com.github.diegopacheco.saga.Concurrently;
import com.github.diegopacheco.saga.reservation.NaiveReservationService;
import com.github.diegopacheco.saga.reservation.Reservation;
import com.github.diegopacheco.saga.reservation.ReservationRepository;
import com.github.diegopacheco.saga.reservation.TombstoneReservationService;
import com.github.diegopacheco.saga.reservation.TravelService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class TripSagaTest {

    private static final List<Reservation.State> ALL_BOOKED =
            List.of(Reservation.State.BOOKED, Reservation.State.BOOKED);
    private static final List<Reservation.State> ALL_CANCELLED =
            List.of(Reservation.State.CANCELLED, Reservation.State.CANCELLED);

    @Autowired
    private TripSaga saga;

    @Autowired
    private TripRepository trips;

    @Autowired
    private TombstoneReservationService tombstone;

    @Autowired
    private NaiveReservationService naive;

    @Autowired
    private ReservationRepository reservations;

    @Autowired
    private JdbcClient jdbc;

    private final List<UUID> started = new ArrayList<>();

    @AfterEach
    void clean() {
        for (UUID id : started) {
            jdbc.sql("DELETE FROM reservation WHERE trip_id = :id").param("id", id).update();
            jdbc.sql("DELETE FROM trip WHERE id = :id").param("id", id).update();
        }
    }

    @Test
    void tlcTraceLeavesAHotelBookedForACancelledTrip() {
        UUID id = start();
        naive.book(id, TravelService.FLIGHT);
        assertTrue(trips.finish(id, Trip.State.CANCELLED));
        naive.cancel(id, TravelService.FLIGHT);
        naive.cancel(id, TravelService.HOTEL);
        assertTrue(naive.book(id, TravelService.HOTEL), "the late booking is accepted after its own cancel");

        assertEquals(List.of(Reservation.State.CANCELLED, Reservation.State.BOOKED), states(id));
    }

    @Test
    void sameTraceIsRejectedByTheTombstone() {
        UUID id = start();
        tombstone.book(id, TravelService.FLIGHT);
        assertTrue(saga.timeout(id));
        assertFalse(tombstone.book(id, TravelService.HOTEL));

        assertEquals(ALL_CANCELLED, states(id));
    }

    @Test
    void completedTripCannotBeCancelledByALateTimeout() {
        UUID id = start();
        tombstone.book(id, TravelService.FLIGHT);
        assertFalse(saga.complete(id), "a trip without a hotel must not complete");
        tombstone.book(id, TravelService.HOTEL);
        assertTrue(saga.complete(id));

        assertFalse(saga.timeout(id));
        assertEquals(ALL_BOOKED, states(id));
    }

    @Test
    void concurrentBookingsTimeoutsAndCompletionsNeverLeaveAPartialTrip() throws Exception {
        List<Callable<Boolean>> tasks = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            UUID id = start();
            tasks.add(() -> tombstone.book(id, TravelService.FLIGHT));
            tasks.add(() -> tombstone.book(id, TravelService.HOTEL));
            tasks.add(() -> saga.complete(id));
            tasks.add(() -> saga.timeout(id));
        }

        Concurrently.run(tasks);

        for (UUID id : started) {
            assertEquals(completed(id) ? ALL_BOOKED : ALL_CANCELLED, states(id));
        }
    }

    private UUID start() {
        UUID id = saga.start();
        started.add(id);
        return id;
    }

    private boolean completed(UUID id) {
        return trips.findAll().contains(new Trip(id, Trip.State.COMPLETED));
    }

    private List<Reservation.State> states(UUID id) {
        return reservations.findByTrip(id).stream().map(Reservation::state).toList();
    }
}
