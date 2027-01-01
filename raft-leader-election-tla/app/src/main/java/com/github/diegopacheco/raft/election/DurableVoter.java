package com.github.diegopacheco.raft.election;

import com.github.diegopacheco.raft.node.NodeRepository;
import org.springframework.stereotype.Component;

@Component
public class DurableVoter implements Voter {

    private final NodeRepository nodes;

    public DurableVoter(NodeRepository nodes) {
        this.nodes = nodes;
    }

    @Override
    public long startTerm(String cluster, String candidate) {
        return nodes.startTermVotingForItself(cluster, candidate);
    }

    @Override
    public boolean grant(String cluster, String voter, String candidate, long term) {
        return nodes.voteOncePerTerm(cluster, voter, candidate, term);
    }
}
