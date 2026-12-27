package com.github.diegopacheco.queue.run;

public record RunRequest(int producers, int consumers, int itemsPerProducer, int capacity) {

    private static final int MAX_THREADS = 64;
    private static final int MAX_ITEMS = 100_000;

    public RunRequest {
        requireBetween(1, producers, MAX_THREADS, "producers");
        requireBetween(1, consumers, MAX_THREADS, "consumers");
        requireBetween(1, itemsPerProducer, MAX_ITEMS, "itemsPerProducer");
        requireBetween(1, capacity, MAX_ITEMS, "capacity");
    }

    private static void requireBetween(int min, int value, int max, String name) {
        if (value < min || value > max) {
            throw new IllegalArgumentException(name + " must be between " + min + " and " + max);
        }
    }

    public int totalItems() {
        return producers * itemsPerProducer;
    }
}
