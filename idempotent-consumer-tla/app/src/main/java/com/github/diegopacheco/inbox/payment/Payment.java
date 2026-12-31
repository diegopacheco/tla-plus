package com.github.diegopacheco.inbox.payment;

import java.util.UUID;

public record Payment(UUID messageId, long walletId, long amount) {

    public Payment {
        if (amount <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
    }
}
