package com.github.diegopacheco.inbox.payment;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public class PaymentRepository {

    private final JdbcClient jdbc;

    public PaymentRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public boolean registerMessage(UUID messageId) {
        return jdbc.sql("INSERT INTO inbox (message_id) VALUES (:id) ON CONFLICT DO NOTHING")
                .param("id", messageId)
                .update() == 1;
    }

    public boolean isRegistered(UUID messageId) {
        return jdbc.sql("SELECT count(*) FROM inbox WHERE message_id = :id")
                .param("id", messageId)
                .query(Long.class)
                .single() == 1;
    }

    public void credit(long walletId, long amount) {
        int updated = jdbc.sql("UPDATE wallet SET balance = balance + :amount WHERE id = :id")
                .param("amount", amount)
                .param("id", walletId)
                .update();
        if (updated == 0) {
            throw new IllegalArgumentException("wallet " + walletId + " does not exist");
        }
    }

    public List<Wallet> wallets() {
        return jdbc.sql("SELECT id, balance FROM wallet ORDER BY id").query(Wallet.class).list();
    }
}
