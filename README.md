# TLA+

POCs that use TLA+ and the TLC model checker to find concurrency bugs, then fix them in a Java 25 Spring Boot app, backed by Postgres when the bug involves a database.

## What is TLA+

TLA+ (Temporal Logic of Actions) is a formal specification language created by Leslie Lamport.
You describe a system as a set of states and the actions that move it from one state to the next,
then write the properties that must always hold (invariants) or must eventually happen (liveness).
The TLC model checker explores every reachable state and every interleaving of actions, and when a
property breaks it returns the exact step by step trace that leads to the bug.

TLA+ checks the design, not the code. It runs before, or next to, the implementation.

## Why it matters

Concurrency and distributed bugs hide in rare interleavings: two requests reading the same value,
a message arriving after a timeout, a node crashing between two writes. Unit and integration tests
only see the interleavings that happen to run, so these bugs pass review, pass CI and show up in
production as data corruption, double spending or a stuck system. TLC does not sample, it checks
all interleavings of the model, so a bug that needs 7 precise steps is found in seconds.

## Benefits

* Finds design bugs before a single line of code is written, when they are cheapest to fix
* Exhaustive: checks every interleaving within the model bounds, not a lucky sample
* Gives a precise error trace that can be replayed as a deterministic test, as these POCs do
* Forces clear thinking: vague designs cannot be written as a spec
* Small specs: a few dozen lines model a protocol that takes thousands of lines of code
* Safe refactoring and optimization: change the design, rerun TLC, know if it is still correct
* Living documentation of the invariants the system must keep
* Proven in industry: AWS, Microsoft Azure, MongoDB, Elastic and others use it on core systems

## Top 10 use cases

1. Race conditions in shared state: counters, quotas, balances, inventory
2. Money movement: transfers, payments, refunds, double spend and overdraft prevention
3. Distributed consensus and replication: Raft, Paxos, leader election, failover
4. Distributed transactions: two phase commit, sagas, compensation flows
5. Locking and deadlock freedom: lock ordering, lease expiration, distributed locks
6. Cache and database consistency: invalidation, write through, read your writes
7. Message queues and event processing: at least once, exactly once, idempotency, ordering
8. Rate limiting and admission control across many nodes
9. Database and storage engines: isolation levels, MVCC, crash recovery, compaction
10. Workflow and state machines: order lifecycles, retries, timeouts, schedulers

## POCs

* [rate-limit-quotas-tla](rate-limit-quotas-tla/README.md)
  Models API nodes sharing a quota counter, and TLC proves read then write lets them exceed the quota.
  The fix is one atomic conditional SQL update, verified by TLC and by concurrent tests on Postgres.

* [bank-transfer-race-conditions-tla](bank-transfer-race-conditions-tla/README.md)
  Models concurrent money transfers, and TLC finds an overdraft, a lost update and a deadlock.
  The fix locks both accounts in id order inside one transaction, verified by TLC and by stress tests.

* [distributed-lock-fencing-tla](distributed-lock-fencing-tla/README.md)
  Models a lock with a lease, and TLC finds an expired holder overwriting newer data.
  The fix is a fencing token checked by the storage.

* [transactional-outbox-tla](transactional-outbox-tla/README.md)
  Models a crash between the database and the broker, and TLC finds a lost event and an invented event.
  The fix saves the order and the event in one transaction, and a relay publishes it.

* [idempotent-consumer-tla](idempotent-consumer-tla/README.md)
  Models a message delivered more than once, and TLC finds a payment credited twice, even with a duplicate check.
  The fix registers the message id and credits the wallet in one transaction.

* [two-phase-commit-tla](two-phase-commit-tla/README.md)
  Models a coordinator and two participants, and TLC finds one side committed and the other aborted.
  The fix is a durable decision log, and prepared participants that wait.

* [saga-compensation-tla](saga-compensation-tla/README.md)
  Models a trip saga with messages in any order, and TLC finds a hotel booked for a cancelled trip.
  The fix is a tombstone row that rejects bookings arriving after their cancel.

* [cache-aside-invalidation-tla](cache-aside-invalidation-tla/README.md)
  Models readers and a writer around a cache, and TLC finds an old value stored after the invalidation.
  The fix is a lease per cache miss that expires on every invalidation.

* [raft-leader-election-tla](raft-leader-election-tla/README.md)
  Models Raft voting with restarts, and TLC finds two leaders in the same term.
  The fix saves the vote before answering.

* [write-skew-on-call-tla](write-skew-on-call-tla/README.md)
  Models two transactions under snapshot isolation, and TLC finds a shift with nobody on call.
  The fix is serializable isolation with a retry.

* [circuit-breaker-half-open-tla](circuit-breaker-half-open-tla/README.md)
  Models a circuit breaker with calls in flight, and TLC finds a flood of probes and an old success closing the breaker.
  The fix is one probe at a time and a generation number in each permit. No database.

* [bounded-queue-lost-wakeup-tla](bounded-queue-lost-wakeup-tla/README.md)
  Models a bounded queue with `notify`, and TLC finds a deadlock where every thread sleeps.
  The fix is one condition per side. No database.

## Tooling

* [TLA+ for VS Code](https://marketplace.visualstudio.com/items?itemName=tlaplus.vscode-ide) (`tlaplus.vscode-ide`)
  The official TLA+ extension: syntax highlighting, parsing, and running TLC on a `.tla` spec with its `.cfg` straight from the editor.
