![logo](logo.svg)

# Idempotent Consumer with TLA+

Brokers deliver a message at least once, so the same payment can arrive twice or reach two consumers at the same time.
TLA+ shows that a plain consumer credits twice, and that checking for duplicates in a separate step still credits twice.
The inbox registers the message id and credits the wallet in one transaction.

## How it works

* `InboxPaymentConsumer` inserts the message id in the `inbox` table
* The primary key lets only one transaction insert it, the others see a duplicate
* The wallet is credited in the same transaction
* When the credit fails, the inbox row is rolled back too, so a retry can still work

## Why it matters

* Redelivery is normal: an ack is lost, a consumer restarts, a partition is rebalanced
* The common fix, look up the message id first and then apply, passes every single threaded test
* TLC breaks that fix in 7 steps with 2 consumers
* Crashes are in the model, so a consumer can stop at any step

## Architecture

![architecture](architecture.svg)

Solid arrows are the running app. Dashed arrows are the tests: TLC checks the model, and JUnit replays the trace it finds.

## Model

`spec/IdempotentConsumer.tla`

| Config | Mode | Result | Distinct states |
|---|---|---|---|
| `IdempotentConsumerRedelivery.cfg` | `naive` no duplicate check | `CreditedAtMostOnce` violated | stops at the error |
| `IdempotentConsumerCheckRace.cfg` | `checkThenAct` check in a separate step | `CreditedAtMostOnce` violated | stops at the error |
| `IdempotentConsumerSafe.cfg` | `inbox` insert and credit together | No error | 43 |

Error traces found by TLC:

```
Redelivery without a check:
  State 1  initial                        credits = 0
  State 2  message delivered to c1        credits = 0
  State 3  c1 credits                     credits = 1
  State 4  message delivered to c2        credits = 1
  State 5  c2 credits                     credits = 2   CreditedAtMostOnce violated

Check in a separate step:
  State 1  initial                        credits = 0
  State 2  message delivered to c1        credits = 0
  State 3  c1 checks, not handled yet     credits = 0
  State 4  message delivered to c2        credits = 0
  State 5  c2 checks, not handled yet     credits = 0
  State 6  c1 credits                     credits = 1
  State 7  c2 credits                     credits = 2   CreditedAtMostOnce violated
```

## Fix

```sql
INSERT INTO inbox (message_id) VALUES (:id) ON CONFLICT DO NOTHING
```

## Features

* Inbox table: the primary key is the duplicate check, so there is no gap between check and act
* Same transaction as the credit: the message is marked as handled only when the money moved
* Duplicate answer: a repeated message returns `DUPLICATE` and can be acked safely

## Stack

* TLA+ and TLC: check every order of steps of the design
* Java 25: runs the implementation of the same design
* Spring Boot 4.1: HTTP API and transactions
* Postgres 18: gives the atomic statements and isolation the fix relies on
* JUnit: runs TLC and the Java tests in one suite

## API

| Method | Path | Result |
|---|---|---|
| POST | `/api/messages` | `CREDITED` or `DUPLICATE`, `422` for an unknown wallet |
| GET | `/api/wallets` | all wallets |

Real answers of the running app:

```
POST /api/messages {"messageId":"6f1c1f0e-0000-4000-8000-000000000001","walletId":1,"amount":10}
  200 "CREDITED"
POST /api/messages {"messageId":"6f1c1f0e-0000-4000-8000-000000000001","walletId":1,"amount":10}
  200 "DUPLICATE"
POST /api/messages {"messageId":"6f1c1f0e-0000-4000-8000-000000000002","walletId":99,"amount":10}
  422 {"detail":"wallet 99 does not exist","instance":"/api/messages","status":422,"title":"Unprocessable Content"}
GET /api/wallets
  200 [{"id":1,"balance":10},{"id":2,"balance":0}]
```

## Data structures and design decisions

* `inbox(message_id)` grows forever in this POC. In production delete ids older than the broker retention
* The producer must send a stable message id. A new id on every retry defeats the inbox
* The HTTP endpoint plays the role of the broker delivery, so no broker is needed
* `InboxPaymentConsumer` is the fix and serves the API
* `UnsafePaymentConsumer` is the broken version, used only to replay the TLC traces in tests

## Proof

| Test | What it proves |
|---|---|
| `IdempotentConsumerModelCheckTest.tlcFindsTheRedeliveryThatCreditsTwice` | TLC reports `CreditedAtMostOnce` violated without a check |
| `IdempotentConsumerModelCheckTest.tlcFindsTheRaceWhenTheDuplicateCheckIsASeparateStep` | TLC reports `CreditedAtMostOnce` violated with a separate check |
| `IdempotentConsumerModelCheckTest.tlcProvesTheInboxCreditsExactlyOnce` | TLC finds no error in all 43 distinct states |
| `PaymentConsumerTest.tlcRedeliveryTraceCreditsTheSameMessageTwice` | The first trace on Postgres: a payment of 10 credits 20 |
| `PaymentConsumerTest.tlcCheckRaceTraceCreditsTwiceEvenWithADuplicateCheck` | The second trace on Postgres: both checks pass, 20 credited |
| `PaymentConsumerTest.concurrentRedeliveriesCreditExactlyOnce` | 100 concurrent deliveries of one message credit it once |
| `PaymentConsumerTest.failedCreditDoesNotMarkTheMessageAsHandled` | A failed credit rolls back the inbox row and the retry works |

Real output of `./scripts/test-all.sh`:

```
PASS IdempotentConsumerModelCheckTest.tlcProvesTheInboxCreditsExactlyOnce
PASS IdempotentConsumerModelCheckTest.tlcFindsTheRaceWhenTheDuplicateCheckIsASeparateStep
PASS IdempotentConsumerModelCheckTest.tlcFindsTheRedeliveryThatCreditsTwice
model-check tests passed
postgres up on postgresql://localhost:5436/inbox
PASS PaymentConsumerTest.concurrentRedeliveriesCreditExactlyOnce
PASS PaymentConsumerTest.tlcRedeliveryTraceCreditsTheSameMessageTwice
PASS PaymentConsumerTest.tlcCheckRaceTraceCreditsTwiceEvenWithADuplicateCheck
PASS PaymentConsumerTest.failedCreditDoesNotMarkTheMessageAsHandled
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
| `./scripts/ui.sh` | Opens `/api/wallets` in the browser |
| `./scripts/stop-all.sh` | Stops every service |
| `./scripts/sql-console.sh` | Opens a psql console on the database |

Ports are declared in `scripts/ports.env`: app `8085`, postgres `5436`.
