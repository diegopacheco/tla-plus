package com.github.diegopacheco.raft.spec;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class LeaderElectionModelCheckTest {

    @Test
    void tlcFindsTwoLeadersInOneTermWhenAVoteIsForgottenOnRestart() throws Exception {
        TlcResult result = Tlc.check("LeaderElection", "LeaderElectionForgottenVote");

        assertTrue(result.violated("OneLeaderPerTerm"), result.describe());
        assertTrue(result.lastState().contains("/\\ elected = {<<1, n1>>, <<1, n2>>}"),
                "n1 voted for itself, restarted and voted for n2 in the same term, " + result.describe());
    }

    @Test
    void tlcProvesDurableVotesElectAtMostOneLeaderPerTerm() throws Exception {
        TlcResult result = Tlc.check("LeaderElection", "LeaderElectionSafe");

        assertTrue(result.noErrorFound(), result.describe());
    }
}
