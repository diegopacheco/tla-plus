package com.github.diegopacheco.saga.trip;

import com.github.diegopacheco.saga.reservation.Reservation;
import com.github.diegopacheco.saga.reservation.ReservationRepository;
import com.github.diegopacheco.saga.reservation.TombstoneReservationService;
import com.github.diegopacheco.saga.reservation.TravelService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/trips")
public class TripController {

    private final TripSaga saga;
    private final TripRepository trips;
    private final ReservationRepository reservations;
    private final TombstoneReservationService service;

    public TripController(TripSaga saga, TripRepository trips, ReservationRepository reservations,
                          TombstoneReservationService service) {
        this.saga = saga;
        this.trips = trips;
        this.reservations = reservations;
        this.service = service;
    }

    @PostMapping
    public UUID start() {
        return saga.start();
    }

    @GetMapping
    public List<Trip> trips() {
        return trips.findAll();
    }

    @PostMapping("/{id}/reservations/{travel}")
    public ResponseEntity<String> book(@PathVariable UUID id, @PathVariable TravelService travel) {
        return answer(service.book(id, travel), "BOOKED");
    }

    @GetMapping("/{id}/reservations")
    public List<Reservation> reservations(@PathVariable UUID id) {
        return reservations.findByTrip(id);
    }

    @PostMapping("/{id}/complete")
    public ResponseEntity<String> complete(@PathVariable UUID id) {
        return answer(saga.complete(id), "COMPLETED");
    }

    @PostMapping("/{id}/timeout")
    public ResponseEntity<String> timeout(@PathVariable UUID id) {
        return answer(saga.timeout(id), "CANCELLED");
    }

    private ResponseEntity<String> answer(boolean accepted, String result) {
        return accepted ? ResponseEntity.ok(result) : ResponseEntity.status(HttpStatus.CONFLICT).body("REJECTED");
    }
}
