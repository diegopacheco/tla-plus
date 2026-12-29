![logo](logo.svg)

# Circuit Breaker Half Open with TLA+

A circuit breaker stops calling a broken service, waits, then sends one probe to see if it recovered. That is the half open state.
TLA+ finds two bugs in the simple version: every waiting call becomes a probe, and a slow success from before the outage closes the breaker.
The fix gives each call a permit with a generation number.

## How it works

* `tryAcquire` returns a permit with the current generation, or nothing when the call is rejected
* In half open only one permit is given until its result arrives
* Every state change increases the generation
* A result is ignored when the generation of its permit is old

## Why it matters

* The half open state is where the service is weakest, and a flood of probes takes it down again
* A slow call that started before the outage says nothing about the service now
* Both bugs need several calls in flight at once, and most breaker tests run one call at a time
* No database is involved: TLA+ is just as useful for a class with a few fields

## Architecture

![architecture](architecture.svg)

Solid arrows are the running app. Dashed arrows are the tests: TLC checks the model, and JUnit replays the trace it finds.

## Model

`spec/CircuitBreaker.tla`

| Config | Mode | Result | Distinct states |
|---|---|---|---|
| `CircuitBreakerProbeFlood.cfg` | `Guarded = FALSE` | `AtMostOneProbe` violated | stops at the error |
| `CircuitBreakerStaleSuccess.cfg` | `Guarded = FALSE` | `OnlyAProbeClosesTheBreaker` violated | stops at the error |
| `CircuitBreakerSafe.cfg` | `Guarded = TRUE` one permit, generation checked | No error | 1403 |

Error traces found by TLC:

```
Probe flood:
  State 1  initial                        closed
  State 2  c1 starts                      closed
  State 3  c1 fails                       open
  State 4  cool down ends                 half open
  State 5  c2 starts as a probe           half open, 1 probe
  State 6  c3 starts as a probe           half open, 2 probes   AtMostOneProbe violated

Stale success:
  State 1  initial                        closed
  State 2  c1 starts                      closed
  State 3  c2 starts                      closed
  State 4  c1 fails                       open
  State 5  cool down ends                 half open
  State 6  c2 succeeds                    closed                OnlyAProbeClosesTheBreaker violated
```

## Fix

```java
if (state == State.OPEN || probing) {
    return Optional.empty();
}
probing = state == State.HALF_OPEN;
return Optional.of(new Permit(generation));
```

## Features

* Single probe: a recovering service gets one call, not all of them
* Generation in the permit: late successes and late failures cannot change the state
* Clock as a parameter: tests move time forward without sleeping

## Stack

* TLA+ and TLC: check every order of steps of the design
* Java 25: runs the implementation of the same design
* Spring Boot 4.1: HTTP API
* JUnit: runs TLC and the Java tests in one suite

## API

| Method | Path | Result |
|---|---|---|
| POST | `/api/calls` | `{"healthy": true}` or `false` sets the answer of the fake service: `200 SUCCEEDED`, `502 FAILED`, `503 REJECTED` |
| GET | `/api/breaker` | state, generation and failures |

Real answers of the running app:

```
POST /api/calls {"healthy":false}
  502 FAILED
POST /api/calls {"healthy":false}
  502 FAILED
POST /api/calls {"healthy":false}
  502 FAILED
POST /api/calls {"healthy":true}
  503 REJECTED
GET /api/breaker
  200 {"state":"OPEN","generation":1,"failures":0}
GET /api/breaker
  200 {"state":"HALF_OPEN","generation":2,"failures":0}
POST /api/calls {"healthy":true}
  200 SUCCEEDED
GET /api/breaker
  200 {"state":"CLOSED","generation":3,"failures":0}
```

## Data structures and design decisions

* The whole state is a few fields behind `synchronized` methods, and the lock is never held during the call
* The threshold is 3 failures and the cool down is 3 seconds, set in `application.properties`. The model uses 1 failure, which gives shorter traces for the same bugs
* The caller must report every permit as succeeded or failed. A probe that never reports keeps the breaker half open, so calls need a timeout
* `CircuitBreaker` is the fix and serves the API
* `UnguardedCircuitBreaker` is the broken version, used only to replay the TLC traces in tests

## Proof

| Test | What it proves |
|---|---|
| `CircuitBreakerModelCheckTest.tlcFindsThatEveryCallIsAProbeWhenHalfOpen` | TLC reports `AtMostOneProbe` violated, two probes in flight |
| `CircuitBreakerModelCheckTest.tlcFindsTheStaleSuccessThatClosesTheBreaker` | TLC reports `OnlyAProbeClosesTheBreaker` violated |
| `CircuitBreakerModelCheckTest.tlcProvesPermitsAllowOneProbeAndIgnoreStaleResults` | TLC finds no error in all 1403 distinct states |
| `CircuitBreakerTest.tlcProbeFloodTraceSendsEveryCallToARecoveringService` | The first trace in Java: two probes are allowed |
| `CircuitBreakerTest.tlcStaleSuccessTraceClosesTheBreakerWithoutAnyProbe` | The second trace in Java: an old success closes the breaker |
| `CircuitBreakerTest.staleSuccessIsIgnoredByItsOldGeneration` | The same trace with the fix: the old success is ignored, a real probe closes it |
| `CircuitBreakerTest.staleFailureDoesNotReopenARecoveredBreaker` | An old failure does not open a recovered breaker |
| `CircuitBreakerTest.failedProbeOpensTheBreakerForAnotherCoolDown` | A failed probe opens the breaker again and a later probe is allowed |
| `CircuitBreakerTest.onlyOneOfManyConcurrentCallsBecomesTheProbe` | 200 rounds of 16 concurrent calls, always exactly 1 probe |

Real output of `./scripts/test-all.sh`:

```
PASS CircuitBreakerModelCheckTest.tlcFindsTheStaleSuccessThatClosesTheBreaker
PASS CircuitBreakerModelCheckTest.tlcProvesPermitsAllowOneProbeAndIgnoreStaleResults
PASS CircuitBreakerModelCheckTest.tlcFindsThatEveryCallIsAProbeWhenHalfOpen
model-check tests passed
PASS CircuitBreakerTest.staleFailureDoesNotReopenARecoveredBreaker
PASS CircuitBreakerTest.onlyOneOfManyConcurrentCallsBecomesTheProbe
PASS CircuitBreakerTest.tlcProbeFloodTraceSendsEveryCallToARecoveringService
PASS CircuitBreakerTest.failedProbeOpensTheBreakerForAnotherCoolDown
PASS CircuitBreakerTest.tlcStaleSuccessTraceClosesTheBreakerWithoutAnyProbe
PASS CircuitBreakerTest.staleSuccessIsIgnoredByItsOldGeneration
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
| `./scripts/ui.sh` | Opens `/api/breaker` in the browser |
| `./scripts/stop-all.sh` | Stops every service |

Ports are declared in `scripts/ports.env`: app `8091`.
