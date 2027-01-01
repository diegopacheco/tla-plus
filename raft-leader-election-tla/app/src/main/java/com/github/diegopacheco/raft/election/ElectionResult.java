package com.github.diegopacheco.raft.election;

import java.util.List;

public record ElectionResult(String candidate, long term, List<String> votes, boolean leader) {
}
