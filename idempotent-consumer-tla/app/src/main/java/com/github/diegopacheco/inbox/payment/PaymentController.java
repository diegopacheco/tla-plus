package com.github.diegopacheco.inbox.payment;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class PaymentController {

    private final InboxPaymentConsumer consumer;
    private final PaymentRepository payments;

    public PaymentController(InboxPaymentConsumer consumer, PaymentRepository payments) {
        this.consumer = consumer;
        this.payments = payments;
    }

    @PostMapping("/messages")
    public PaymentResult deliver(@RequestBody Payment payment) {
        return consumer.handle(payment);
    }

    @GetMapping("/wallets")
    public List<Wallet> wallets() {
        return payments.wallets();
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail invalid(IllegalArgumentException error) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, error.getMessage());
    }
}
