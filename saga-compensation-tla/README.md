![logo](logo.svg)

# Saga Compensation with TLA+

A trip books a flight and a hotel. When the trip times out, the saga cancels both. Messages can arrive in any order, so the cancel can reach the hotel before the booking does.
TLA+ shows that the late booking then stays forever: a paid hotel for a cancelled trip.
The fix leaves a tombstone, a cancelled row, when there is nothing to cancel yet.

## How it works

* `TripSaga` starts a trip and moves it once, to `COMPLETED` or `CANCELLED`
* A timeout cancels the trip and sends a cancel to every service
* `TombstoneReservationService` writes a `CANCELLED` row even when no booking exists
* A late booking finds that row and is rejected

## Why it matters

* Sagas are the common choice when services do not share a transaction
* A cancel for something that does not exist looks like a harmless no op, and that is the bug
* It happens exactly when the system is slow, because slowness causes the timeout and also delays the booking
* No service logs an error, the customer finds it on the bill

## Architecture

![architecture](architecture.svg)

Solid arrows are the running app. Dashed arrows are the tests: TLC checks the model, and JUnit replays the trace it finds.

## Model

`spec/TripSaga.tla`

| Config | Mode | Result | Distinct states |
|---|---|---|---|
| `TripSagaOrphanReservation.cfg` | `Tombstone = FALSE` cancel ignores unknown bookings | `NoOrphanReservation` violated | stops at the error |
| `TripSagaSafe.cfg` | `Tombstone = TRUE` cancel leaves a row | No error | 21 |

Error trace found by TLC:

```
State 1  initial                        flight none       hotel none       trip running
State 2  flight is booked               flight booked     hotel none       trip running
State 3  timeout, cancels are sent      flight booked     hotel none       trip cancelled
State 4  flight handles the cancel      flight cancelled  hotel none       trip cancelled
State 5  hotel handles the cancel       flight cancelled  hotel none       trip cancelled
State 6  hotel handles the late book    flight cancelled  hotel booked     NoOrphanReservation violated
```

## Fix

```sql
INSERT INTO reservation (trip_id, service, state) VALUES (:trip, :service, 'CANCELLED')
ON CONFLICT (trip_id, service) DO UPDATE SET state = 'CANCELLED'
```

## Features

* Tombstone on cancel: a booking that arrives after its cancel is rejected
* One way trip state: a trip cannot be completed and cancelled, only the first one wins
* Step by step API: every message can be sent by hand in any order

## Stack

* TLA+ and TLC: check every order of steps of the design
* Java 25: runs the implementation of the same design
* Spring Boot 4.1: HTTP API and transactions
* Postgres 18: gives the atomic statements and isolation the fix relies on
* JUnit: runs TLC and the Java tests in one suite

## API

| Method | Path | Result |
|---|---|---|
| POST | `/api/trips` | id of the new trip |
| POST | `/api/trips/{id}/reservations/{FLIGHT or HOTEL}` | `200 BOOKED`, `409 REJECTED` |
| POST | `/api/trips/{id}/complete` | `200 COMPLETED`, `409 REJECTED` |
| POST | `/api/trips/{id}/timeout` | `200 CANCELLED`, `409 REJECTED` |
| GET | `/api/trips` and `/api/trips/{id}/reservations` | current state |

Real answers of the running app:

```
POST /api/trips
  200 "584d4ada-16d8-459f-badf-c121a4a80350"
POST /api/trips/584d4ada-16d8-459f-badf-c121a4a80350/reservations/FLIGHT
  200 BOOKED
POST /api/trips/584d4ada-16d8-459f-badf-c121a4a80350/timeout
  200 CANCELLED
POST /api/trips/584d4ada-16d8-459f-badf-c121a4a80350/reservations/HOTEL
  409 REJECTED
GET /api/trips/584d4ada-16d8-459f-badf-c121a4a80350/reservations
  200 [{"tripId":"584d4ada-16d8-459f-badf-c121a4a80350","service":"FLIGHT","state":"CANCELLED"},{"tripId":"584d4ada-16d8-459f-badf-c121a4a80350","service":"HOTEL","state":"CANCELLED"}]
```

## Data structures and design decisions

* `trip(id, state)` and `reservation(trip_id, service, state)`, the primary key makes book and cancel meet on the same row
* Both services share one database here to keep the POC small. They never share a transaction, so the race is the real one
* A crash between cancelling the trip and sending the cancels is not handled here, the outbox POC covers that problem
* `TombstoneReservationService` is the fix and serves the API
* `NaiveReservationService` is the broken version, used only to replay the TLC trace in tests

## Proof

| Test | What it proves |
|---|---|
| `TripSagaModelCheckTest.tlcFindsTheOrphanReservationWhenCancelArrivesBeforeBook` | TLC reports `NoOrphanReservation` violated, the hotel stays booked |
| `TripSagaModelCheckTest.tlcProvesTheTombstoneLeavesNoOrphanReservation` | TLC finds no error in all 21 distinct states |
| `TripSagaTest.tlcTraceLeavesAHotelBookedForACancelledTrip` | The TLC trace on Postgres: trip cancelled, hotel booked |
| `TripSagaTest.sameTraceIsRejectedByTheTombstone` | The same trace with the fix: the late booking is rejected |
| `TripSagaTest.completedTripCannotBeCancelledByALateTimeout` | A timeout after completion changes nothing |
| `TripSagaTest.concurrentBookingsTimeoutsAndCompletionsNeverLeaveAPartialTrip` | 100 trips with racing messages end fully booked or fully cancelled |

Real output of `./scripts/test-all.sh`:

```
PASS TripSagaModelCheckTest.tlcFindsTheOrphanReservationWhenCancelArrivesBeforeBook
PASS TripSagaModelCheckTest.tlcProvesTheTombstoneLeavesNoOrphanReservation
model-check tests passed
postgres up on postgresql://localhost:5438/saga
PASS TripSagaTest.concurrentBookingsTimeoutsAndCompletionsNeverLeaveAPartialTrip
PASS TripSagaTest.completedTripCannotBeCancelledByALateTimeout
PASS TripSagaTest.tlcTraceLeavesAHotelBookedForACancelledTrip
PASS TripSagaTest.sameTraceIsRejectedByTheTombstone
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
| `./scripts/ui.sh` | Opens `/api/trips` in the browser |
| `./scripts/stop-all.sh` | Stops every service |
| `./scripts/sql-console.sh` | Opens a psql console on the database |

Ports are declared in `scripts/ports.env`: app `8087`, postgres `5438`.
