package com.github.diegopacheco.cache.product;

import java.util.Optional;

public interface PriceCache {

    Optional<Long> get(long productId);

    long lease(long productId);

    void fill(long productId, long price, long lease);

    void invalidate(long productId);
}
