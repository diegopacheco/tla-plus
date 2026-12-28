![logo](logo.svg)

# Cache Aside Invalidation with TLA+

A reader misses the cache, loads the price from the database and is slow to store it. Meanwhile a writer updates the price and invalidates the cache.
The slow reader then puts the old price back, and it stays there until the next write.
TLA+ finds that trace and proves that a lease on the cache entry stops it.

## How it works

* A cache miss returns the current generation of the entry, that is the lease
* The reader loads the price from the database
* Every invalidation increases the generation
* A fill is accepted only when its lease still equals the generation, so a late fill is dropped

## Why it matters

* Cache aside with delete on write is the most used cache pattern, and it has this race
* The stale value does not fix itself, without an expiration it can live for days
* Shorter expiration times only hide it
* It needs a write to land in the few milliseconds between a load and a fill, so tests rarely hit it

## Architecture

![architecture](architecture.svg)

Solid arrows are the running app. Dashed arrows are the tests: TLC checks the model, and JUnit replays the trace it finds.

## Model

`spec/CacheAside.tla`

| Config | Mode | Result | Distinct states |
|---|---|---|---|
| `CacheAsideStaleFillRace.cfg` | `Leased = FALSE` every fill is accepted | `NoStaleCacheAfterInvalidation` violated | stops at the error |
| `CacheAsideSafe.cfg` | `Leased = TRUE` fill needs a current lease | No error | 917 |

Error trace found by TLC:

```
State 1  initial                        db = 1  cache = empty
State 2  r1 misses the cache            db = 1  cache = empty
State 3  r1 loads version 1             db = 1  cache = empty
State 4  the writer saves version 2     db = 2  cache = empty
State 5  the writer invalidates         db = 2  cache = empty
State 6  r1 fills the cache             db = 2  cache = 1      NoStaleCacheAfterInvalidation violated
```

## Fix

```java
entries.compute(productId, (id, entry) -> {
    Entry current = entry == null ? EMPTY : entry;
    return current.generation() == lease ? new Entry(lease, price) : current;
});
```

## Features

* Lease per miss: a fill that started before an invalidation is ignored
* Atomic compute per key: the generation check and the write are one step
* `cached` flag in the answer: shows if the price came from the cache or the database

## Stack

* TLA+ and TLC: check every order of steps of the design
* Java 25: runs the implementation of the same design
* Spring Boot 4.1: HTTP API and transactions
* Postgres 18: gives the atomic statements and isolation the fix relies on
* JUnit: runs TLC and the Java tests in one suite

## API

| Method | Path | Result |
|---|---|---|
| GET | `/api/products/{id}` | price and where it came from, `404` when unknown |
| PUT | `/api/products/{id}` | updates the price and invalidates the cache |

Real answers of the running app:

```
GET /api/products/1
  200 {"productId":1,"price":100,"cached":false}
GET /api/products/1
  200 {"productId":1,"price":100,"cached":true}
PUT /api/products/1 {"price":150}
  200
GET /api/products/1
  200 {"productId":1,"price":150,"cached":false}
GET /api/products/99
  404
```

## Data structures and design decisions

* Each cache entry holds a generation and a price. An invalidated entry keeps its generation, that is what makes old leases fail
* The cache is a map in memory. The same idea works in Redis with a small script, or in Memcached with `gets` and `cas`
* Entries are never evicted here. Evicting one would reset its generation, so a real cache needs a global counter
* Between the database write and the invalidation a reader can still see the old price. The invariant covers the time after the invalidation
* `LeasedPriceCache` is the fix and serves the API
* `NaivePriceCache` is the broken version, used only to replay the TLC trace in tests

## Proof

| Test | What it proves |
|---|---|
| `CacheAsideModelCheckTest.tlcFindsTheLateFillThatPutsAStaleValueBack` | TLC reports `NoStaleCacheAfterInvalidation` violated, `cache = 1` with `db = 2` |
| `CacheAsideModelCheckTest.tlcProvesLeasesNeverLeaveAStaleValueInTheCache` | TLC finds no error in all 917 distinct states |
| `PriceCacheTest.tlcTraceLeavesTheOldPriceInTheNaiveCache` | The TLC trace on Postgres: the cache serves 100, the database has 150 |
| `PriceCacheTest.sameTraceIsRejectedByTheLease` | The same trace with the fix: the late fill is dropped |
| `PriceCacheTest.secondReadIsServedFromTheCache` | The fix still caches, the second read does not touch the database |
| `PriceCacheTest.readersRacingWithAWriterNeverLeaveAStalePrice` | 200 rounds of 6 readers against 1 writer, never a stale price at the end |

Real output of `./scripts/test-all.sh`:

```
PASS CacheAsideModelCheckTest.tlcProvesLeasesNeverLeaveAStaleValueInTheCache
PASS CacheAsideModelCheckTest.tlcFindsTheLateFillThatPutsAStaleValueBack
model-check tests passed
postgres up on postgresql://localhost:5439/cache
PASS PriceCacheTest.sameTraceIsRejectedByTheLease
PASS PriceCacheTest.readersRacingWithAWriterNeverLeaveAStalePrice
PASS PriceCacheTest.secondReadIsServedFromTheCache
PASS PriceCacheTest.tlcTraceLeavesTheOldPriceInTheNaiveCache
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
| `./scripts/ui.sh` | Opens `/api/products/1` in the browser |
| `./scripts/stop-all.sh` | Stops every service |
| `./scripts/sql-console.sh` | Opens a psql console on the database |

Ports are declared in `scripts/ports.env`: app `8088`, postgres `5439`.
