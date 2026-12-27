package com.github.diegopacheco.queue.buffer;

public interface BoundedQueue<T> {

    void put(T item) throws InterruptedException;

    T take() throws InterruptedException;
}
