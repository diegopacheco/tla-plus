package com.github.diegopacheco.fencing.lease;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;

@Service
public class LeaseService {

    private final JdbcClient jdbc;

    public LeaseService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Lease> acquire(String name, String holder, Duration ttl) {
        return jdbc.sql("""
                        INSERT INTO lease (name, holder, token, expires_at)
                        VALUES (:name, :holder, 1, clock_timestamp() + :ttl * INTERVAL '1 millisecond')
                        ON CONFLICT (name) DO UPDATE
                        SET holder = EXCLUDED.holder, token = lease.token + 1, expires_at = EXCLUDED.expires_at
                        WHERE lease.expires_at <= clock_timestamp()
                        RETURNING name, holder, token
                        """)
                .param("name", name)
                .param("holder", holder)
                .param("ttl", ttl.toMillis())
                .query(Lease.class)
                .optional();
    }
}
