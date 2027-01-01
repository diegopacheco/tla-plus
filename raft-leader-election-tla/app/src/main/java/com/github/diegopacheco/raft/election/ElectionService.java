package com.github.diegopacheco.raft.election;

import com.github.diegopacheco.raft.node.NodeRepository;
import com.github.diegopacheco.raft.node.NodeState;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ElectionService {

    public static final List<String> NODES = List.of("n1", "n2", "n3");

    private final NodeRepository nodes;
    private final Voter voter;

    public ElectionService(NodeRepository nodes, Voter voter) {
        this.nodes = nodes;
        this.voter = voter;
    }

    public void createCluster(String cluster) {
        NODES.forEach(node -> nodes.createIfAbsent(cluster, node));
    }

    public ElectionResult campaign(String cluster, String candidate) {
        if (!NODES.contains(candidate)) {
            throw new IllegalArgumentException("unknown node " + candidate);
        }
        long term = voter.startTerm(cluster, candidate);
        List<String> votes = NODES.stream()
                .filter(node -> node.equals(candidate) || voter.grant(cluster, node, candidate, term))
                .toList();
        return new ElectionResult(candidate, term, votes, votes.size() * 2 > NODES.size());
    }

    public List<NodeState> states(String cluster) {
        return nodes.findAll(cluster);
    }
}
