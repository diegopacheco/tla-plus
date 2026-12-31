package com.github.diegopacheco.inbox.payment;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UnsafePaymentConsumer {

    private final PaymentRepository payments;

    public UnsafePaymentConsumer(PaymentRepository payments) {
        this.payments = payments;
    }

    public boolean alreadyHandled(Payment payment) {
        return payments.isRegistered(payment.messageId());
    }

    @Transactional
    public void credit(Payment payment) {
        payments.credit(payment.walletId(), payment.amount());
        payments.registerMessage(payment.messageId());
    }
}
