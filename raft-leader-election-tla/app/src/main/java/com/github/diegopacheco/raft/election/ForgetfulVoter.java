package com.github.diegopacheco.raft.election;

import com.github.diegopacheco.raft.node.NodeRepository;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ForgetfulVoter implements Voter {

    private record Ballot(String node, long term) {
    }

    private final NodeRepository nodes;
    private final Map<Ballot, String> votesInMemory = new ConcurrentHashMap<>();

    public ForgetfulVoter(NodeRepository nodes) {
        this.nodes = nodes;
    }

    @Override
    public long startTerm(String cluster, String candidate) {
        long term = nodes.startTermVotingForItself(cluster, candidate);
        votesInMemory.put(new Ballot(candidate, term), candidate);
        return term;
    }

    @Override
    public boolean grant(String cluster, String voter, String candidate, long term) {
        return nodes.moveToTerm(cluster, voter, term)
                && candidate.equals(votesInMemory.computeIfAbsent(new Ballot(voter, term), ballot -> candidate));
    }

    public void crashAndRestart(String node) {
        votesInMemory.keySet().removeIf(ballot -> ballot.node().equals(node));
    }
}
