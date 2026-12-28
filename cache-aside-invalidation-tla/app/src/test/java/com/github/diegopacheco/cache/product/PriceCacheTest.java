package com.github.diegopacheco.cache.product;

import com.github.diegopacheco.cache.Concurrently;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class PriceCacheTest {

    @Autowired
    private PriceService service;

    @Autowired
    private ProductRepository products;

    @Autowired
    private JdbcClient jdbc;

    private final long id = ThreadLocalRandom.current().nextLong(1_000, Long.MAX_VALUE);

    @BeforeEach
    void createProduct() {
        jdbc.sql("INSERT INTO product (id, price) VALUES (:id, 100)").param("id", id).update();
    }

    @AfterEach
    void deleteProduct() {
        jdbc.sql("DELETE FROM product WHERE id = :id").param("id", id).update();
    }

    @Test
    void tlcTraceLeavesTheOldPriceInTheNaiveCache() {
        PriceCache cache = new NaivePriceCache();
        replayTlcTrace(cache);

        assertEquals(Optional.of(100L), cache.get(id), "the old price is served until the next write");
        assertEquals(150, products.findPrice(id));
    }

    @Test
    void sameTraceIsRejectedByTheLease() {
        PriceCache cache = new LeasedPriceCache();
        replayTlcTrace(cache);

        assertEquals(Optional.empty(), cache.get(id));
        assertEquals(150, new PriceService(products, cache).read(id).price());
    }

    @Test
    void secondReadIsServedFromTheCache() {
        service.read(id);

        assertTrue(service.read(id).cached(), "a safe cache that never caches is useless");
    }

    @Test
    void readersRacingWithAWriterNeverLeaveAStalePrice() throws Exception {
        for (long price = 1; price <= 200; price++) {
            long next = price;
            List<Callable<Void>> tasks = new ArrayList<>();
            for (int reader = 0; reader < 6; reader++) {
                tasks.add(() -> {
                    service.read(id);
                    return null;
                });
            }
            tasks.add(3, () -> {
                service.update(id, next);
                return null;
            });

            Concurrently.run(tasks);

            assertEquals(next, service.read(id).price());
        }
    }

    private void replayTlcTrace(PriceCache cache) {
        long lease = cache.lease(id);
        long seen = products.findPrice(id);
        new PriceService(products, cache).update(id, 150);
        cache.fill(id, seen, lease);
    }
}
