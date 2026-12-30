![logo](logo.svg)

# Distributed Lock Fencing with TLA+

A client takes a lease, pauses (garbage collection, slow network), the lease expires and another client takes over.
The first client wakes up, still believes it holds the lock, and overwrites newer data.
TLA+ finds that trace and proves that a fencing token, a number that grows with every lease, stops it.

## How it works

* `LeaseService` gives the lease to one client and returns a token that is always higher than the last one
* The client sends its token with every write
* `FencedDocumentService` updates the row only when the token is not older than the stored one
* A paused client comes back with an old token and gets `409 STALE_TOKEN`

## Why it matters

* A lease with a timeout is the usual distributed lock, and a timeout alone does not protect the data
* The bug needs a pause longer than the lease, so it never shows up on a developer machine
* The client cannot detect it: it checks the lock, then pauses, then writes
* The check has to live in the storage, and TLC shows that the storage check is enough

## Architecture

![architecture](architecture.svg)

Solid arrows are the running app. Dashed arrows are the tests: TLC checks the model, and JUnit replays the trace it finds.

## Model

`spec/FencedLock.tla`

| Config | Mode | Result | Distinct states |
|---|---|---|---|
| `FencedLockStaleWriteRace.cfg` | `Fenced = FALSE` storage ignores the token | `NoStaleOverwrite` violated | stops at the error |
| `FencedLockSafe.cfg` | `Fenced = TRUE` storage compares the token | No error | 118 |

Error trace found by TLC:

```
State 1  initial                       stored = 0
State 2  c1 gets the lease, token 1    stored = 0
State 3  the lease of c1 expires       stored = 0
State 4  c2 gets the lease, token 2    stored = 0
State 5  c2 writes with token 2        stored = 2
State 6  c1 writes with token 1        stored = 1   NoStaleOverwrite violated
```

## Fix

```sql
INSERT INTO document (id, content, token) VALUES (:id, :content, :token)
ON CONFLICT (id) DO UPDATE SET content = EXCLUDED.content, token = EXCLUDED.token
WHERE document.token <= EXCLUDED.token
```

## Features

* Lease with expiration: a crashed client cannot hold the lock forever
* Growing token per lease: gives the storage a way to order the holders
* Stale write rejection: the data stays correct even when two clients think they hold the lock

## Stack

* TLA+ and TLC: check every order of steps of the design
* Java 25: runs the implementation of the same design
* Spring Boot 4.1: HTTP API and transactions
* Postgres 18: gives the atomic statements and isolation the fix relies on
* JUnit: runs TLC and the Java tests in one suite

## API

| Method | Path | Result |
|---|---|---|
| POST | `/api/leases/{name}` | `200` lease with token, `409` someone holds it |
| PUT | `/api/documents/{id}` | `200 WRITTEN`, `409 STALE_TOKEN` |
| GET | `/api/documents` | all documents |

Real answers of the running app:

```
POST /api/leases/report {"holder":"c1","ttlMillis":1}
  200 {"name":"report","holder":"c1","token":1}
POST /api/leases/report {"holder":"c2","ttlMillis":60000}
  200 {"name":"report","holder":"c2","token":2}
POST /api/leases/report {"holder":"c3","ttlMillis":60000}
  409
PUT /api/documents/report {"content":"new","token":2}
  200 WRITTEN
PUT /api/documents/report {"content":"old","token":1}
  409 STALE_TOKEN
GET /api/documents
  200 [{"id":"report","content":"new","token":2}]
```

## Data structures and design decisions

* `lease(name, holder, token, expires_at)`: taking over an expired lease and increasing the token is one SQL statement, so two clients never get the same token
* `document(id, content, token)`: the token is stored next to the data it protects
* The database clock decides expiration, so clock differences between clients do not matter
* A client whose lease expired can still write until a newer token writes. Fencing orders the writes, it does not stop the old client earlier
* `FencedDocumentService` is the fix and serves the API
* `UnfencedDocumentService` is the broken version, used only to replay the TLC trace in tests

## Proof

| Test | What it proves |
|---|---|
| `FencedLockModelCheckTest.tlcFindsTheExpiredHolderOverwritingNewerData` | TLC reports `NoStaleOverwrite` violated, the trace ends with `stored = 1` |
| `FencedLockModelCheckTest.tlcProvesFencingTokensRejectEveryStaleWrite` | TLC finds no error in all 118 distinct states |
| `FencingTest.tlcTraceLetsThePausedClientOverwriteNewerDataWithoutFencing` | The TLC trace on Postgres: the old content wins |
| `FencingTest.sameTraceIsRejectedByTheFencingToken` | The same trace with the fix: the old write is rejected |
| `FencingTest.onlyOneOfManyConcurrentClientsGetsALiveLease` | 50 clients ask at once, exactly 1 gets the lease |
| `FencingTest.shuffledConcurrentWritesAlwaysEndOnTheHighestToken` | 200 writes in random order always end on token 200 |

Real output of `./scripts/test-all.sh`:

```
PASS FencedLockModelCheckTest.tlcFindsTheExpiredHolderOverwritingNewerData
PASS FencedLockModelCheckTest.tlcProvesFencingTokensRejectEveryStaleWrite
model-check tests passed
postgres up on postgresql://localhost:5434/fencing
PASS FencingTest.sameTraceIsRejectedByTheFencingToken
PASS FencingTest.onlyOneOfManyConcurrentClientsGetsALiveLease
PASS FencingTest.shuffledConcurrentWritesAlwaysEndOnTheHighestToken
PASS FencingTest.tlcTraceLetsThePausedClientOverwriteNewerDataWithoutFencing
integration tests passed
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
| `./scripts/setup.sh` | Downloads tla2tools.jar, pulls Postgres and builds the app |
| `./scripts/build-all.sh` | Builds every part of the app |
| `./scripts/build-backend.sh` | Builds the backend |
| `./scripts/start-all.sh` | Starts Postgres and the app and prints the full link of each one |
| `./scripts/status.sh` | Shows every service port as UP or DOWN |
| `./scripts/test-all.sh` | Runs every test, one PASS or FAIL line per test |
| `./scripts/model-check-test.sh` | Runs only the TLC model checks |
| `./scripts/integration-test.sh` | Runs only the Java integration tests against Postgres |
| `./scripts/ui.sh` | Opens `/api/documents` in the browser |
| `./scripts/stop-all.sh` | Stops every service |
| `./scripts/sql-console.sh` | Opens a psql console on the database |

Ports are declared in `scripts/ports.env`: app `8083`, postgres `5434`.
