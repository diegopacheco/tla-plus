package com.github.diegopacheco.queue.buffer;

import java.util.ArrayDeque;
import java.util.Queue;

public class SingleNotifyQueue<T> implements BoundedQueue<T> {

    private final Queue<T> items = new ArrayDeque<>();
    private final int capacity;

    public SingleNotifyQueue(int capacity) {
        this.capacity = capacity;
    }

    @Override
    public synchronized void put(T item) throws InterruptedException {
        while (items.size() == capacity) {
            wait();
        }
        items.add(item);
        notify();
    }

    @Override
    public synchronized T take() throws InterruptedException {
        while (items.isEmpty()) {
            wait();
        }
        T item = items.remove();
        notify();
        return item;
    }
}
