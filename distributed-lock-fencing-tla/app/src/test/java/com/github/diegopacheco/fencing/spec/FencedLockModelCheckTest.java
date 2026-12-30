package com.github.diegopacheco.fencing.spec;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class FencedLockModelCheckTest {

    @Test
    void tlcFindsTheExpiredHolderOverwritingNewerData() throws Exception {
        TlcResult result = Tlc.check("FencedLock", "FencedLockStaleWriteRace");

        assertTrue(result.violated("NoStaleOverwrite"), result.describe());
        assertTrue(result.lastState().contains("/\\ stored = 1"),
                "token 1 was written after token 2, " + result.describe());
    }

    @Test
    void tlcProvesFencingTokensRejectEveryStaleWrite() throws Exception {
        TlcResult result = Tlc.check("FencedLock", "FencedLockSafe");

        assertTrue(result.noErrorFound(), result.describe());
    }
}
