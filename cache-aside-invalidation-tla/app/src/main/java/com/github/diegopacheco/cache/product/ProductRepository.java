package com.github.diegopacheco.cache.product;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ProductRepository {

    private final JdbcClient jdbc;

    public ProductRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public long findPrice(long id) {
        return jdbc.sql("SELECT price FROM product WHERE id = :id").param("id", id).query(Long.class).single();
    }

    public void updatePrice(long id, long price) {
        jdbc.sql("UPDATE product SET price = :price WHERE id = :id").param("price", price).param("id", id).update();
    }
}
