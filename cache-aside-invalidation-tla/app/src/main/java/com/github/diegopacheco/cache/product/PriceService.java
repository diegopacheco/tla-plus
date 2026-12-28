package com.github.diegopacheco.cache.product;

import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class PriceService {

    public record Price(long productId, long price, boolean cached) {
    }

    private final ProductRepository products;
    private final PriceCache cache;

    public PriceService(ProductRepository products, PriceCache cache) {
        this.products = products;
        this.cache = cache;
    }

    public Price read(long productId) {
        Optional<Long> cached = cache.get(productId);
        if (cached.isPresent()) {
            return new Price(productId, cached.get(), true);
        }
        long lease = cache.lease(productId);
        long price = products.findPrice(productId);
        cache.fill(productId, price, lease);
        return new Price(productId, price, false);
    }

    public void update(long productId, long price) {
        products.updatePrice(productId, price);
        cache.invalidate(productId);
    }
}
