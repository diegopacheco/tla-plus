package com.github.diegopacheco.raft.node;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class NodeRepository {

    private final JdbcClient jdbc;

    public NodeRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void createIfAbsent(String cluster, String node) {
        jdbc.sql("INSERT INTO node_state (cluster, node, term) VALUES (:cluster, :node, 0) ON CONFLICT DO NOTHING")
                .param("cluster", cluster)
                .param("node", node)
                .update();
    }

    public long startTermVotingForItself(String cluster, String node) {
        return jdbc.sql("""
                        UPDATE node_state SET term = term + 1, voted_for = node
                        WHERE cluster = :cluster AND node = :node RETURNING term
                        """)
                .param("cluster", cluster)
                .param("node", node)
                .query(Long.class)
                .single();
    }

    public boolean voteOncePerTerm(String cluster, String voter, String candidate, long term) {
        return jdbc.sql("""
                        UPDATE node_state SET term = :term, voted_for = :candidate
                        WHERE cluster = :cluster AND node = :voter
                        AND (term < :term OR (term = :term AND (voted_for IS NULL OR voted_for = :candidate)))
                        """)
                .param("term", term)
                .param("candidate", candidate)
                .param("cluster", cluster)
                .param("voter", voter)
                .update() == 1;
    }

    public boolean moveToTerm(String cluster, String node, long term) {
        return jdbc.sql("UPDATE node_state SET term = :term WHERE cluster = :cluster AND node = :node AND term <= :term")
                .param("term", term)
                .param("cluster", cluster)
                .param("node", node)
                .update() == 1;
    }

    public List<NodeState> findAll(String cluster) {
        return jdbc.sql("SELECT node, term, voted_for FROM node_state WHERE cluster = :cluster ORDER BY node")
                .param("cluster", cluster)
                .query(NodeState.class)
                .list();
    }
}
