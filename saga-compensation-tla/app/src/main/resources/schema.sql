CREATE TABLE IF NOT EXISTS trip (
    id UUID PRIMARY KEY,
    state VARCHAR(16) NOT NULL
);

CREATE TABLE IF NOT EXISTS reservation (
    trip_id UUID NOT NULL,
    service VARCHAR(16) NOT NULL,
    state VARCHAR(16) NOT NULL,
    PRIMARY KEY (trip_id, service)
);
