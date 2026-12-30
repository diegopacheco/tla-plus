package com.github.diegopacheco.fencing.document;

import com.github.diegopacheco.fencing.Concurrently;
import com.github.diegopacheco.fencing.lease.Lease;
import com.github.diegopacheco.fencing.lease.LeaseService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class FencingTest {

    private static final Duration EXPIRED = Duration.ZERO;

    @Autowired
    private LeaseService leases;

    @Autowired
    private FencedDocumentService fenced;

    @Autowired
    private UnfencedDocumentService unfenced;

    @Autowired
    private DocumentRepository documents;

    @Autowired
    private JdbcClient jdbc;

    private final String id = UUID.randomUUID().toString();

    @AfterEach
    void clean() {
        jdbc.sql("DELETE FROM lease WHERE name = :id").param("id", id).update();
        jdbc.sql("DELETE FROM document WHERE id = :id").param("id", id).update();
    }

    @Test
    void tlcTraceLetsThePausedClientOverwriteNewerDataWithoutFencing() {
        Lease paused = leases.acquire(id, "c1", EXPIRED).orElseThrow();
        Lease current = leases.acquire(id, "c2", EXPIRED).orElseThrow();

        unfenced.write(new Document(id, "new", current.token()));
        unfenced.write(new Document(id, "old", paused.token()));

        assertEquals("old", documents.find(id).orElseThrow().content(), "the newer write is lost like TLC reported");
    }

    @Test
    void sameTraceIsRejectedByTheFencingToken() {
        Lease paused = leases.acquire(id, "c1", EXPIRED).orElseThrow();
        Lease current = leases.acquire(id, "c2", EXPIRED).orElseThrow();

        assertTrue(fenced.write(new Document(id, "new", current.token())));
        assertFalse(fenced.write(new Document(id, "old", paused.token())));

        assertEquals("new", documents.find(id).orElseThrow().content());
    }

    @Test
    void onlyOneOfManyConcurrentClientsGetsALiveLease() throws Exception {
        List<Callable<Optional<Lease>>> tasks = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            String holder = "c" + i;
            tasks.add(() -> leases.acquire(id, holder, Duration.ofMinutes(1)));
        }

        assertEquals(1, Concurrently.run(tasks).stream().filter(Optional::isPresent).count());
    }

    @Test
    void shuffledConcurrentWritesAlwaysEndOnTheHighestToken() throws Exception {
        List<Callable<Boolean>> tasks = new ArrayList<>();
        for (long token = 1; token <= 200; token++) {
            Document document = new Document(id, "v" + token, token);
            tasks.add(() -> fenced.write(document));
        }
        Collections.shuffle(tasks);

        Concurrently.run(tasks);

        assertEquals(new Document(id, "v200", 200), documents.find(id).orElseThrow());
    }
}
