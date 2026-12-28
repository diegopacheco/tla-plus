package com.github.diegopacheco.cache.product;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class NaivePriceCache implements PriceCache {

    private final Map<Long, Long> prices = new ConcurrentHashMap<>();

    @Override
    public Optional<Long> get(long productId) {
        return Optional.ofNullable(prices.get(productId));
    }

    @Override
    public long lease(long productId) {
        return 0;
    }

    @Override
    public void fill(long productId, long price, long lease) {
        prices.put(productId, price);
    }

    @Override
    public void invalidate(long productId) {
        prices.remove(productId);
    }
}
