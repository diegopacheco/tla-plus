![logo](logo.svg)

# Raft Leader Election with TLA+

Three nodes elect a leader by majority. In Raft each node votes once per term, so a term can have only one leader.
TLA+ shows what happens when the vote is kept only in memory: a node votes, restarts, forgets, votes again, and the same term gets two leaders.
Saving the vote before answering fixes it.

## How it works

* A candidate increases its term, votes for itself and asks the other nodes
* `DurableVoter` stores term and vote with one conditional SQL update before it answers
* A node votes when the term is newer, or when it has not voted in this term
* More than half of the votes makes the candidate the leader of that term

## Why it matters

* Two leaders in one term means two nodes accepting writes and data that diverges
* The Raft paper says `votedFor` must be persisted, and it is easy to skip because everything works without it
* The bug needs a restart in the middle of an election, 8 exact steps in total
* TLC checks 3 nodes, 2 terms and 2 crashes in every possible order

## Architecture

![architecture](architecture.svg)

Solid arrows are the running app. Dashed arrows are the tests: TLC checks the model, and JUnit replays the trace it finds.

## Model

`spec/LeaderElection.tla`

| Config | Mode | Result | Distinct states |
|---|---|---|---|
| `LeaderElectionForgottenVote.cfg` | `DurableVote = FALSE` a restart clears the vote | `OneLeaderPerTerm` violated | stops at the error |
| `LeaderElectionSafe.cfg` | `DurableVote = TRUE` the vote survives a restart | No error | 2610 |

Error trace found by TLC:

```
State 1  initial                        elected = {}
State 2  n1 campaigns in term 1         votes n1 = {n1}
State 3  n2 campaigns in term 1         votes n2 = {n2}
State 4  n3 votes for n1                votes n1 = {n1, n3}
State 5  n1 becomes leader              elected = {<<1, n1>>}
State 6  n1 restarts and forgets        votedFor n1 = Nobody
State 7  n1 votes for n2                votes n2 = {n1, n2}
State 8  n2 becomes leader              elected = {<<1, n1>>, <<1, n2>>}   OneLeaderPerTerm violated
```

## Fix

```sql
UPDATE node_state SET term = :term, voted_for = :candidate
WHERE cluster = :cluster AND node = :voter
AND (term < :term OR (term = :term AND (voted_for IS NULL OR voted_for = :candidate)))
```

## Features

* Durable vote: a restart cannot make a node vote twice in a term
* Majority count: two candidates cannot both win the same term
* Many clusters: the cluster name is part of the key, so each one runs its own elections

## Stack

* TLA+ and TLC: check every order of steps of the design
* Java 25: runs the implementation of the same design
* Spring Boot 4.1: HTTP API and transactions
* Postgres 18: gives the atomic statements and isolation the fix relies on
* JUnit: runs TLC and the Java tests in one suite

## API

| Method | Path | Result |
|---|---|---|
| POST | `/api/clusters/{cluster}/nodes/{node}/campaign` | term, votes and result. Nodes are `n1`, `n2`, `n3`, others get `404` |
| GET | `/api/clusters/{cluster}` | term and vote of each node |

Real answers of the running app:

```
POST /api/clusters/main/nodes/n1/campaign
  200 {"candidate":"n1","term":1,"votes":["n1","n2","n3"],"leader":true}
POST /api/clusters/main/nodes/n2/campaign
  200 {"candidate":"n2","term":2,"votes":["n1","n2","n3"],"leader":true}
POST /api/clusters/main/nodes/n9/campaign
  404 {"detail":"unknown node n9","instance":"/api/clusters/main/nodes/n9/campaign","status":404,"title":"Not Found"}
GET /api/clusters/main
  200 [{"node":"n1","term":2,"votedFor":"n2"},{"node":"n2","term":2,"votedFor":"n2"},{"node":"n3","term":2,"votedFor":"n2"}]
```

## Data structures and design decisions

* `node_state(cluster, node, term, voted_for)` plays the role of the disk of each node
* Nodes run in one process and vote through method calls. Lost messages are covered by the model, because a vote may never be granted
* Only leader election is here: no log replication, no heartbeats and no log comparison before voting
* `CHECK_DEADLOCK FALSE` is set because the model stops on purpose at the maximum term
* `DurableVoter` is the fix and serves the API
* `ForgetfulVoter` is the broken version, used only to replay the TLC trace in tests

## Proof

| Test | What it proves |
|---|---|
| `LeaderElectionModelCheckTest.tlcFindsTwoLeadersInOneTermWhenAVoteIsForgottenOnRestart` | TLC reports `OneLeaderPerTerm` violated, `n1` and `n2` lead term 1 |
| `LeaderElectionModelCheckTest.tlcProvesDurableVotesElectAtMostOneLeaderPerTerm` | TLC finds no error in all 2610 distinct states |
| `ElectionTest.tlcTraceElectsTwoLeadersInTermOneWhenVotesLiveInMemory` | The TLC trace: `n1` votes twice in term 1 after a restart |
| `ElectionTest.sameTraceIsRejectedWhenTheVoteIsDurable` | The same trace with the fix: both extra votes are refused |
| `ElectionTest.loneCandidateWinsAndALaterTermReplacesIt` | Elections do produce a leader, and a newer term replaces it |
| `ElectionTest.concurrentCampaignsNeverElectTwoLeadersInTheSameTerm` | 300 concurrent campaigns, at most one leader per term |

Real output of `./scripts/test-all.sh`:

```
PASS LeaderElectionModelCheckTest.tlcProvesDurableVotesElectAtMostOneLeaderPerTerm
PASS LeaderElectionModelCheckTest.tlcFindsTwoLeadersInOneTermWhenAVoteIsForgottenOnRestart
model-check tests passed
postgres up on postgresql://localhost:5440/raft
PASS ElectionTest.sameTraceIsRejectedWhenTheVoteIsDurable
PASS ElectionTest.tlcTraceElectsTwoLeadersInTermOneWhenVotesLiveInMemory
PASS ElectionTest.concurrentCampaignsNeverElectTwoLeadersInTheSameTerm
PASS ElectionTest.loneCandidateWinsAndALaterTermReplacesIt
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
| `./scripts/ui.sh` | Opens `/api/clusters/main` in the browser |
| `./scripts/stop-all.sh` | Stops every service |
| `./scripts/sql-console.sh` | Opens a psql console on the database |

Ports are declared in `scripts/ports.env`: app `8089`, postgres `5440`.
