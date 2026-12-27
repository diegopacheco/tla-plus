![logo](logo.svg)

# Bounded Queue Lost Wakeup with TLA+

Producers wait when the queue is full, consumers wait when it is empty, and each one calls `notify` after its work.
`notify` wakes any waiting thread, so a consumer can wake another consumer while the producer keeps sleeping. Then everyone sleeps forever.
TLA+ finds that deadlock and proves two fixes.

## How it works

* `ConditionQueue` uses one lock with two conditions, `notFull` and `notEmpty`
* A producer signals only consumers, and a consumer signals only producers
* So a wake up always reaches a thread that can move on
* `notifyAll` is also correct in the model, and it wakes every thread each time

## Why it matters

* This is the textbook monitor code, with the `while` loop in place, and it still deadlocks
* It needs more threads than the queue can keep busy, so it appears when the pool grows
* A stuck queue shows no error and no CPU use
* TLC finds it as a deadlock, with no invariant to write

## Architecture

![architecture](architecture.svg)

Solid arrows are the running app. Dashed arrows are the tests: TLC checks the model, and JUnit replays the trace it finds.

## Model

`spec/BoundedQueue.tla`

| Config | Mode | Result | Distinct states |
|---|---|---|---|
| `BoundedQueueNotifyDeadlock.cfg` | `notify` wakes any thread | Deadlock reached | 14 |
| `BoundedQueueNotifyAll.cfg` | `notifyAll` wakes all threads | No error | 6 |
| `BoundedQueueConditions.cfg` | `conditions` wakes the other side | No error | 10 |

Error trace found by TLC:

```
State 1  initial                                    size = 0  waiting = {}
State 2  c1 finds it empty, waits                   size = 0  waiting = {c1}
State 3  c2 finds it empty, waits                   size = 0  waiting = {c1, c2}
State 4  p1 puts an item, notify wakes c1           size = 1  waiting = {c2}
State 5  p1 finds it full, waits                    size = 1  waiting = {p1, c2}
State 6  c1 takes the item, notify wakes c2         size = 0  waiting = {p1}
State 7  c1 finds it empty, waits                   size = 0  waiting = {p1, c1}
State 8  c2 finds it empty, waits                   size = 0  waiting = {p1, c1, c2}   Deadlock
```

## Fix

```java
while (items.size() == capacity) {
    notFull.await();
}
items.add(item);
notEmpty.signal();
```

## Features

* Two conditions: one signal is enough, and it goes to the right side
* Interruptible waits: a waiting thread can be stopped
* Workload endpoint: runs real producers and consumers and counts every item

## Stack

* TLA+ and TLC: check every order of steps of the design
* Java 25: runs the implementation of the same design
* Spring Boot 4.1: HTTP API
* JUnit: runs TLC and the Java tests in one suite

## API

| Method | Path | Result |
|---|---|---|
| GET | `/api/runs?producers=4&consumers=4&itemsPerProducer=1000&capacity=1` | items produced, consumed and distinct, `400` for values out of range |

Real answers of the running app:

```
GET /api/runs?producers=4&consumers=4&itemsPerProducer=1000&capacity=1
  200 {"produced":4000,"consumed":4000,"distinct":4000}
GET /api/runs?producers=0&consumers=4&itemsPerProducer=1000&capacity=1
  400 {"detail":"producers must be between 1 and 64","instance":"/api/runs","status":400,"title":"Bad Request"}
```

## Data structures and design decisions

* The queue is an `ArrayDeque` guarded by a `ReentrantLock`
* In production use `ArrayBlockingQueue`, which has the same two conditions design. This one exists to compare it with the broken version
* The deadlock test depends on `notify` waking the thread that waited longest. HotSpot does that, the Java specification does not promise it
* The model has 1 producer, 2 consumers and capacity 1, the smallest setup that deadlocks this way
* `ConditionQueue` is the fix and serves the API
* `SingleNotifyQueue` is the broken version, used only to replay the TLC trace in tests

## Proof

| Test | What it proves |
|---|---|
| `BoundedQueueModelCheckTest.tlcFindsTheDeadlockWhenNotifyWakesTheWrongThread` | TLC reports a deadlock with `waiting = {p1, c1, c2}` |
| `BoundedQueueModelCheckTest.tlcProvesNotifyAllNeverDeadlocks` | TLC finds no error in all 6 distinct states |
| `BoundedQueueModelCheckTest.tlcProvesOneConditionPerSideNeverDeadlocks` | TLC finds no error in all 10 distinct states |
| `BoundedQueueTest.tlcTraceDeadlocksTheProducerAndBothConsumers` | The TLC trace with real threads: all 3 end up waiting and item 2 never arrives |
| `BoundedQueueTest.sameTraceDeliversEveryItemWithOneConditionPerSide` | The same trace with the fix: both items arrive |
| `BoundedQueueTest.manyProducersAndConsumersDeliverEveryItemExactlyOnce` | 8 producers and 8 consumers move 40000 items through 1 slot, each once |
| `BoundedQueueTest.producerBlocksWhenTheQueueIsFull` | A producer waits while the queue is full and continues after a take |

Real output of `./scripts/test-all.sh`:

```
PASS BoundedQueueModelCheckTest.tlcProvesOneConditionPerSideNeverDeadlocks
PASS BoundedQueueModelCheckTest.tlcFindsTheDeadlockWhenNotifyWakesTheWrongThread
PASS BoundedQueueModelCheckTest.tlcProvesNotifyAllNeverDeadlocks
model-check tests passed
PASS BoundedQueueTest.sameTraceDeliversEveryItemWithOneConditionPerSide
PASS BoundedQueueTest.manyProducersAndConsumersDeliverEveryItemExactlyOnce
PASS BoundedQueueTest.tlcTraceDeadlocksTheProducerAndBothConsumers
PASS BoundedQueueTest.producerBlocksWhenTheQueueIsFull
unit tests passed
all tests passed, TLC traces in app/target/tlc/
```

## How to run

```bash
./scripts/setup.sh
./scripts/start-all.sh
./scripts/status.sh
./scripts/test-all.sh
./scripts/ui.sh
./scripts/stop-all.sh
```

There is no web UI, so there are no printscreens. The API answers are above.

## Scripts

All scripts live in `scripts/` and run from any directory of the repository.

| Script | What it does |
|---|---|
| `./scripts/setup.sh` | Downloads tla2tools.jar and builds the app |
| `./scripts/build-all.sh` | Builds every part of the app |
| `./scripts/build-backend.sh` | Builds the backend |
| `./scripts/start-all.sh` | Starts the app and prints the full link of each one |
| `./scripts/status.sh` | Shows every service port as UP or DOWN |
| `./scripts/test-all.sh` | Runs every test, one PASS or FAIL line per test |
| `./scripts/model-check-test.sh` | Runs only the TLC model checks |
| `./scripts/unit-test.sh` | Runs only the Java unit tests |
| `./scripts/ui.sh` | Opens `/api/runs?producers=4&consumers=4&itemsPerProducer=1000&capacity=1` in the browser |
| `./scripts/stop-all.sh` | Stops every service |

Ports are declared in `scripts/ports.env`: app `8092`.
