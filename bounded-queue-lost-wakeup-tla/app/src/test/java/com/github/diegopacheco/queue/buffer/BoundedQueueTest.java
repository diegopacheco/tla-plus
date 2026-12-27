package com.github.diegopacheco.queue.buffer;

import com.github.diegopacheco.queue.run.QueueRunner;
import com.github.diegopacheco.queue.run.RunRequest;
import com.github.diegopacheco.queue.run.RunResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Timeout(30)
class BoundedQueueTest {

    private final List<Thread> threads = new ArrayList<>();
    private final LinkedBlockingQueue<Integer> received = new LinkedBlockingQueue<>();

    @AfterEach
    void stopThreads() throws InterruptedException {
        for (Thread thread : threads) {
            thread.interrupt();
            thread.join();
        }
    }

    @Test
    void tlcTraceDeadlocksTheProducerAndBothConsumers() throws Exception {
        replayTlcTrace(new SingleNotifyQueue<>(1));

        assertEquals(1, received.poll(10, TimeUnit.SECONDS));
        awaitAllWaiting();

        assertEquals(null, received.poll(500, TimeUnit.MILLISECONDS), "item 2 can never be delivered");
        assertTrue(allWaiting(), "the queue is empty, the producer sleeps and nobody is left to wake it");
    }

    @Test
    void sameTraceDeliversEveryItemWithOneConditionPerSide() throws Exception {
        replayTlcTrace(new ConditionQueue<>(1));

        assertEquals(1, received.poll(10, TimeUnit.SECONDS));
        assertEquals(2, received.poll(10, TimeUnit.SECONDS));
    }

    @Test
    void manyProducersAndConsumersDeliverEveryItemExactlyOnce() throws Exception {
        RunRequest request = new RunRequest(8, 8, 5_000, 1);

        assertEquals(new RunResult(40_000, 40_000, 40_000), new QueueRunner().run(request, new ConditionQueue<>(1)));
    }

    @Test
    void producerBlocksWhenTheQueueIsFull() throws Exception {
        ConditionQueue<Integer> queue = new ConditionQueue<>(1);
        queue.put(1);
        start(() -> queue.put(2));
        awaitAllWaiting();

        assertEquals(1, queue.take());
        assertEquals(2, queue.take());
    }

    private void replayTlcTrace(BoundedQueue<Integer> queue) throws InterruptedException {
        for (int consumer = 0; consumer < 2; consumer++) {
            start(() -> {
                while (true) {
                    received.add(queue.take());
                }
            });
            awaitAllWaiting();
        }
        start(() -> {
            synchronized (queue) {
                queue.put(1);
                queue.put(2);
            }
        });
    }

    private interface Task {
        void run() throws InterruptedException;
    }

    private void start(Task task) {
        threads.add(Thread.ofPlatform().start(() -> {
            try {
                task.run();
            } catch (InterruptedException stopped) {
                Thread.currentThread().interrupt();
            }
        }));
    }

    private void awaitAllWaiting() throws InterruptedException {
        while (!allWaiting()) {
            Thread.sleep(1);
        }
    }

    private boolean allWaiting() {
        return threads.stream().allMatch(thread -> thread.getState() == Thread.State.WAITING);
    }
}
