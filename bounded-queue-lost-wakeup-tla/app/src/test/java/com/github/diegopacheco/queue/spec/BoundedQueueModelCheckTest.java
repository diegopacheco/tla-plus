package com.github.diegopacheco.queue.spec;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class BoundedQueueModelCheckTest {

    @Test
    void tlcFindsTheDeadlockWhenNotifyWakesTheWrongThread() throws Exception {
        TlcResult result = Tlc.check("BoundedQueue", "BoundedQueueNotifyDeadlock");

        assertTrue(result.deadlockReached(), result.describe());
        assertTrue(result.lastState().contains("/\\ waiting = {p1, c1, c2}"),
                "the producer and both consumers sleep forever, " + result.describe());
    }

    @Test
    void tlcProvesNotifyAllNeverDeadlocks() throws Exception {
        TlcResult result = Tlc.check("BoundedQueue", "BoundedQueueNotifyAll");

        assertTrue(result.noErrorFound(), result.describe());
    }

    @Test
    void tlcProvesOneConditionPerSideNeverDeadlocks() throws Exception {
        TlcResult result = Tlc.check("BoundedQueue", "BoundedQueueConditions");

        assertTrue(result.noErrorFound(), result.describe());
    }
}
