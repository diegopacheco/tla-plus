---- MODULE CircuitBreaker ----
EXTENDS Naturals, FiniteSets

CONSTANTS Calls, Guarded

VARIABLES state, generation, probing, pc, permit, startedIn, closedByStaleCall

vars == <<state, generation, probing, pc, permit, startedIn, closedByStaleCall>>

TypeOK ==
    /\ state \in {"closed", "open", "halfOpen"}
    /\ generation \in Nat
    /\ probing \in BOOLEAN
    /\ pc \in [Calls -> {"idle", "calling", "done"}]
    /\ permit \in [Calls -> Nat]
    /\ startedIn \in [Calls -> {"closed", "open", "halfOpen"}]
    /\ closedByStaleCall \in BOOLEAN

Init ==
    /\ state = "closed"
    /\ generation = 0
    /\ probing = FALSE
    /\ pc = [c \in Calls |-> "idle"]
    /\ permit = [c \in Calls |-> 0]
    /\ startedIn = [c \in Calls |-> "closed"]
    /\ closedByStaleCall = FALSE

Allowed ==
    \/ state = "closed"
    \/ state = "halfOpen" /\ (~Guarded \/ ~probing)

Start(c) ==
    /\ pc[c] = "idle"
    /\ Allowed
    /\ pc' = [pc EXCEPT ![c] = "calling"]
    /\ permit' = [permit EXCEPT ![c] = generation]
    /\ startedIn' = [startedIn EXCEPT ![c] = state]
    /\ probing' = (state = "halfOpen")
    /\ UNCHANGED <<state, generation, closedByStaleCall>>

Reject(c) ==
    /\ pc[c] = "idle"
    /\ ~Allowed
    /\ pc' = [pc EXCEPT ![c] = "done"]
    /\ UNCHANGED <<state, generation, probing, permit, startedIn, closedByStaleCall>>

MoveTo(next) ==
    /\ state' = next
    /\ generation' = generation + 1
    /\ probing' = FALSE

Counts(c) == ~Guarded \/ permit[c] = generation

Succeed(c) ==
    /\ pc[c] = "calling"
    /\ pc' = [pc EXCEPT ![c] = "done"]
    /\ IF state = "halfOpen" /\ Counts(c)
       THEN /\ MoveTo("closed")
            /\ closedByStaleCall' = (closedByStaleCall \/ permit[c] # generation)
       ELSE UNCHANGED <<state, generation, probing, closedByStaleCall>>
    /\ UNCHANGED <<permit, startedIn>>

Fail(c) ==
    /\ pc[c] = "calling"
    /\ pc' = [pc EXCEPT ![c] = "done"]
    /\ IF state # "open" /\ Counts(c)
       THEN MoveTo("open")
       ELSE UNCHANGED <<state, generation, probing>>
    /\ UNCHANGED <<permit, startedIn, closedByStaleCall>>

CoolDown ==
    /\ state = "open"
    /\ MoveTo("halfOpen")
    /\ UNCHANGED <<pc, permit, startedIn, closedByStaleCall>>

Finished ==
    /\ \A c \in Calls : pc[c] = "done"
    /\ UNCHANGED vars

Next ==
    \/ \E c \in Calls : Start(c) \/ Reject(c) \/ Succeed(c) \/ Fail(c)
    \/ CoolDown
    \/ Finished

Spec == Init /\ [][Next]_vars

Probes == {c \in Calls : pc[c] = "calling" /\ startedIn[c] = "halfOpen" /\ permit[c] = generation}

AtMostOneProbe == Cardinality(Probes) <= 1

OnlyAProbeClosesTheBreaker == ~closedByStaleCall

====
