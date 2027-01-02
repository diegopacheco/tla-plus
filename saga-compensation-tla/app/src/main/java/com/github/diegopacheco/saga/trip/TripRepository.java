package com.github.diegopacheco.saga.trip;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public class TripRepository {

    private final JdbcClient jdbc;

    public TripRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void start(UUID id) {
        jdbc.sql("INSERT INTO trip (id, state) VALUES (:id, 'RUNNING')").param("id", id).update();
    }

    public boolean finish(UUID id, Trip.State outcome) {
        return jdbc.sql("UPDATE trip SET state = :outcome WHERE id = :id AND state = 'RUNNING'")
                .param("outcome", outcome.name())
                .param("id", id)
                .update() == 1;
    }

    public List<Trip> findAll() {
        return jdbc.sql("SELECT * FROM trip ORDER BY id").query(Trip.class).list();
    }
}
