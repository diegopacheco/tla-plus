package com.github.diegopacheco.inbox.payment;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InboxPaymentConsumer {

    private final PaymentRepository payments;

    public InboxPaymentConsumer(PaymentRepository payments) {
        this.payments = payments;
    }

    @Transactional
    public PaymentResult handle(Payment payment) {
        if (!payments.registerMessage(payment.messageId())) {
            return PaymentResult.DUPLICATE;
        }
        payments.credit(payment.walletId(), payment.amount());
        return PaymentResult.CREDITED;
    }
}
