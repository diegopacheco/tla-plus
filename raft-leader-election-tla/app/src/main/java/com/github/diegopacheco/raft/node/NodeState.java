package com.github.diegopacheco.raft.node;

public record NodeState(String node, long term, String votedFor) {
}
