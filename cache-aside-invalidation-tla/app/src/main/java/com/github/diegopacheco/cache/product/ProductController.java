package com.github.diegopacheco.cache.product;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    public record PriceUpdate(long price) {
    }

    private final PriceService prices;

    public ProductController(PriceService prices) {
        this.prices = prices;
    }

    @GetMapping("/{id}")
    public PriceService.Price read(@PathVariable long id) {
        return prices.read(id);
    }

    @PutMapping("/{id}")
    public void update(@PathVariable long id, @RequestBody PriceUpdate update) {
        prices.update(id, update.price());
    }

    @ExceptionHandler(EmptyResultDataAccessException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public void unknownProduct() {
    }
}
