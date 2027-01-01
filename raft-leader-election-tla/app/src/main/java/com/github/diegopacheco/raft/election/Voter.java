package com.github.diegopacheco.raft.election;

public interface Voter {

    long startTerm(String cluster, String candidate);

    boolean grant(String cluster, String voter, String candidate, long term);
}
