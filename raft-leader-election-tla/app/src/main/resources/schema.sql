CREATE TABLE IF NOT EXISTS node_state (
    cluster VARCHAR(64) NOT NULL,
    node VARCHAR(16) NOT NULL,
    term BIGINT NOT NULL,
    voted_for VARCHAR(16),
    PRIMARY KEY (cluster, node)
);
