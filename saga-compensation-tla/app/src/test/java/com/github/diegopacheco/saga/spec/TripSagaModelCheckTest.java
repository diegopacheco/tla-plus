package com.github.diegopacheco.saga.spec;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class TripSagaModelCheckTest {

    @Test
    void tlcFindsTheOrphanReservationWhenCancelArrivesBeforeBook() throws Exception {
        TlcResult result = Tlc.check("TripSaga", "TripSagaOrphanReservation");

        assertTrue(result.violated("NoOrphanReservation"), result.describe());
        assertTrue(result.lastState().contains("/\\ reservation = (flight :> \"cancelled\" @@ hotel :> \"booked\")"),
                "the late hotel booking survives a cancelled trip, " + result.describe());
    }

    @Test
    void tlcProvesTheTombstoneLeavesNoOrphanReservation() throws Exception {
        TlcResult result = Tlc.check("TripSaga", "TripSagaSafe");

        assertTrue(result.noErrorFound(), result.describe());
    }
}
