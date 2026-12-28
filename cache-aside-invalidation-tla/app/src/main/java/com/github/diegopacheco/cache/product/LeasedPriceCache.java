package com.github.diegopacheco.cache.product;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LeasedPriceCache implements PriceCache {

    private record Entry(long generation, Long price) {
    }

    private static final Entry EMPTY = new Entry(0, null);

    private final Map<Long, Entry> entries = new ConcurrentHashMap<>();

    @Override
    public Optional<Long> get(long productId) {
        return Optional.ofNullable(entries.getOrDefault(productId, EMPTY).price());
    }

    @Override
    public long lease(long productId) {
        return entries.getOrDefault(productId, EMPTY).generation();
    }

    @Override
    public void fill(long productId, long price, long lease) {
        entries.compute(productId, (id, entry) -> {
            Entry current = entry == null ? EMPTY : entry;
            return current.generation() == lease ? new Entry(lease, price) : current;
        });
    }

    @Override
    public void invalidate(long productId) {
        entries.compute(productId, (id, entry) -> new Entry(entry == null ? 1 : entry.generation() + 1, null));
    }
}
