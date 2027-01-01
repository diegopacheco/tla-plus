package com.github.diegopacheco.raft.election;

import com.github.diegopacheco.raft.Concurrently;
import com.github.diegopacheco.raft.node.NodeRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class ElectionTest {

    @Autowired
    private ElectionService elections;

    @Autowired
    private DurableVoter durable;

    @Autowired
    private NodeRepository nodes;

    @Autowired
    private JdbcClient jdbc;

    private final String cluster = UUID.randomUUID().toString();

    @BeforeEach
    void createCluster() {
        elections.createCluster(cluster);
    }

    @AfterEach
    void deleteCluster() {
        jdbc.sql("DELETE FROM node_state WHERE cluster = :cluster").param("cluster", cluster).update();
    }

    @Test
    void tlcTraceElectsTwoLeadersInTermOneWhenVotesLiveInMemory() {
        ForgetfulVoter forgetful = new ForgetfulVoter(nodes);
        assertEquals(1, forgetful.startTerm(cluster, "n1"));
        assertEquals(1, forgetful.startTerm(cluster, "n2"));
        assertTrue(forgetful.grant(cluster, "n3", "n1", 1), "n1 and n3 make n1 the leader of term 1");
        assertFalse(forgetful.grant(cluster, "n1", "n2", 1), "without the crash n1 keeps its vote");
        forgetful.crashAndRestart("n1");

        assertTrue(forgetful.grant(cluster, "n1", "n2", 1), "n1 and n2 make n2 a second leader of term 1");
    }

    @Test
    void sameTraceIsRejectedWhenTheVoteIsDurable() {
        durable.startTerm(cluster, "n1");
        durable.startTerm(cluster, "n2");
        assertTrue(durable.grant(cluster, "n3", "n1", 1));
        DurableVoter restarted = new DurableVoter(nodes);

        assertFalse(restarted.grant(cluster, "n1", "n2", 1));
        assertFalse(restarted.grant(cluster, "n3", "n2", 1));
    }

    @Test
    void loneCandidateWinsAndALaterTermReplacesIt() {
        ElectionResult first = elections.campaign(cluster, "n1");
        ElectionResult second = elections.campaign(cluster, "n2");

        assertEquals(new ElectionResult("n1", 1, ElectionService.NODES, true), first);
        assertEquals(new ElectionResult("n2", 2, ElectionService.NODES, true), second);
    }

    @Test
    void concurrentCampaignsNeverElectTwoLeadersInTheSameTerm() throws Exception {
        List<Callable<ElectionResult>> tasks = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            String candidate = ElectionService.NODES.get(i % 3);
            tasks.add(() -> elections.campaign(cluster, candidate));
        }

        Map<Long, List<ElectionResult>> leadersByTerm = Concurrently.run(tasks).stream()
                .filter(ElectionResult::leader)
                .collect(Collectors.groupingBy(ElectionResult::term));

        assertFalse(leadersByTerm.isEmpty(), "at least one campaign must win");
        leadersByTerm.forEach((term, leaders) -> assertEquals(1, leaders.size(), "leaders of term " + term));
    }
}
