package com.github.diegopacheco.saga.reservation;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public class ReservationRepository {

    private final JdbcClient jdbc;

    public ReservationRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public boolean bookIfAbsent(UUID tripId, TravelService service) {
        return update("""
                INSERT INTO reservation (trip_id, service, state) VALUES (:trip, :service, 'BOOKED')
                ON CONFLICT DO NOTHING
                """, tripId, service) == 1;
    }

    public void cancelExisting(UUID tripId, TravelService service) {
        update("UPDATE reservation SET state = 'CANCELLED' WHERE trip_id = :trip AND service = :service",
                tripId, service);
    }

    public void cancelOrLeaveTombstone(UUID tripId, TravelService service) {
        update("""
                INSERT INTO reservation (trip_id, service, state) VALUES (:trip, :service, 'CANCELLED')
                ON CONFLICT (trip_id, service) DO UPDATE SET state = 'CANCELLED'
                """, tripId, service);
    }

    public List<Reservation> findByTrip(UUID tripId) {
        return jdbc.sql("SELECT * FROM reservation WHERE trip_id = :trip ORDER BY service")
                .param("trip", tripId)
                .query(Reservation.class)
                .list();
    }

    private int update(String sql, UUID tripId, TravelService service) {
        return jdbc.sql(sql).param("trip", tripId).param("service", service.name()).update();
    }
}
