package com.github.diegopacheco.cache.spec;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class CacheAsideModelCheckTest {

    @Test
    void tlcFindsTheLateFillThatPutsAStaleValueBack() throws Exception {
        TlcResult result = Tlc.check("CacheAside", "CacheAsideStaleFillRace");

        assertTrue(result.violated("NoStaleCacheAfterInvalidation"), result.describe());
        assertTrue(result.lastState().contains("/\\ cache = 1"),
                "the database is at version 2 and the cache serves version 1, " + result.describe());
    }

    @Test
    void tlcProvesLeasesNeverLeaveAStaleValueInTheCache() throws Exception {
        TlcResult result = Tlc.check("CacheAside", "CacheAsideSafe");

        assertTrue(result.noErrorFound(), result.describe());
    }
}
