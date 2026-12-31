package com.github.diegopacheco.inbox.spec;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class IdempotentConsumerModelCheckTest {

    @Test
    void tlcFindsTheRedeliveryThatCreditsTwice() throws Exception {
        TlcResult result = Tlc.check("IdempotentConsumer", "IdempotentConsumerRedelivery");

        assertTrue(result.violated("CreditedAtMostOnce"), result.describe());
        assertTrue(result.lastState().contains("/\\ credits = 2"),
                "the message was redelivered before the ack, " + result.describe());
    }

    @Test
    void tlcFindsTheRaceWhenTheDuplicateCheckIsASeparateStep() throws Exception {
        TlcResult result = Tlc.check("IdempotentConsumer", "IdempotentConsumerCheckRace");

        assertTrue(result.violated("CreditedAtMostOnce"), result.describe());
        assertTrue(result.lastState().contains("/\\ credits = 2"),
                "both consumers checked before either one credited, " + result.describe());
    }

    @Test
    void tlcProvesTheInboxCreditsExactlyOnce() throws Exception {
        TlcResult result = Tlc.check("IdempotentConsumer", "IdempotentConsumerSafe");

        assertTrue(result.noErrorFound(), result.describe());
    }
}
