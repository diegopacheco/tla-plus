package com.github.diegopacheco.queue.run;

import com.github.diegopacheco.queue.buffer.BoundedQueue;
import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class QueueRunner {

    public RunResult run(RunRequest request, BoundedQueue<Integer> queue) throws InterruptedException, ExecutionException {
        Set<Integer> seen = ConcurrentHashMap.newKeySet();
        AtomicInteger consumed = new AtomicInteger();
        AtomicInteger tickets = new AtomicInteger(request.totalItems());
        ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();
        try {
            ExecutorCompletionService<Void> workers = new ExecutorCompletionService<>(pool);
            for (int producer = 0; producer < request.producers(); producer++) {
                int first = producer * request.itemsPerProducer();
                workers.submit(() -> {
                    for (int i = 0; i < request.itemsPerProducer(); i++) {
                        queue.put(first + i);
                    }
                    return null;
                });
            }
            for (int consumer = 0; consumer < request.consumers(); consumer++) {
                workers.submit(() -> {
                    while (tickets.getAndDecrement() > 0) {
                        seen.add(queue.take());
                        consumed.incrementAndGet();
                    }
                    return null;
                });
            }
            for (int done = 0; done < request.producers() + request.consumers(); done++) {
                workers.take().get();
            }
            return new RunResult(request.totalItems(), consumed.get(), seen.size());
        } finally {
            pool.shutdownNow();
        }
    }
}
