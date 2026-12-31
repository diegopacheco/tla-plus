package com.github.diegopacheco.inbox.payment;

import com.github.diegopacheco.inbox.Concurrently;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
class PaymentConsumerTest {

    @Autowired
    private InboxPaymentConsumer inbox;

    @Autowired
    private UnsafePaymentConsumer unsafe;

    @Autowired
    private JdbcClient jdbc;

    private final long wallet = ThreadLocalRandom.current().nextLong(1_000, Long.MAX_VALUE);
    private final Payment payment = new Payment(UUID.randomUUID(), wallet, 10);

    @BeforeEach
    void openWallet() {
        jdbc.sql("INSERT INTO wallet (id, balance) VALUES (:id, 0)").param("id", wallet).update();
    }

    @AfterEach
    void closeWallet() {
        jdbc.sql("DELETE FROM wallet WHERE id = :id").param("id", wallet).update();
        jdbc.sql("DELETE FROM inbox WHERE message_id = :id").param("id", payment.messageId()).update();
    }

    @Test
    void tlcRedeliveryTraceCreditsTheSameMessageTwice() {
        unsafe.credit(payment);
        unsafe.credit(payment);

        assertEquals(20, balance(), "one payment of 10 was credited twice");
    }

    @Test
    void tlcCheckRaceTraceCreditsTwiceEvenWithADuplicateCheck() {
        assertFalse(unsafe.alreadyHandled(payment));
        assertFalse(unsafe.alreadyHandled(payment), "the second consumer checks before the first one credits");
        unsafe.credit(payment);
        unsafe.credit(payment);

        assertEquals(20, balance());
    }

    @Test
    void concurrentRedeliveriesCreditExactlyOnce() throws Exception {
        List<Callable<PaymentResult>> deliveries = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            deliveries.add(() -> inbox.handle(payment));
        }

        List<PaymentResult> results = Concurrently.run(deliveries);

        assertEquals(1, results.stream().filter(PaymentResult.CREDITED::equals).count());
        assertEquals(10, balance());
    }

    @Test
    void failedCreditDoesNotMarkTheMessageAsHandled() {
        Payment unknownWallet = new Payment(payment.messageId(), -1, 10);

        assertThrows(IllegalArgumentException.class, () -> inbox.handle(unknownWallet));

        assertEquals(PaymentResult.CREDITED, inbox.handle(payment), "the retry must still be able to credit");
        assertEquals(10, balance());
    }

    private long balance() {
        return jdbc.sql("SELECT balance FROM wallet WHERE id = :id").param("id", wallet).query(Long.class).single();
    }
}
