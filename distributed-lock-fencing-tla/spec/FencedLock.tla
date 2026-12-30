---- MODULE FencedLock ----
EXTENDS Naturals

CONSTANTS Clients, NoOne, Fenced

VARIABLES holder, lastToken, token, pc, stored, highest

vars == <<holder, lastToken, token, pc, stored, highest>>

TypeOK ==
    /\ holder \in Clients \cup {NoOne}
    /\ lastToken \in Nat
    /\ token \in [Clients -> Nat]
    /\ pc \in [Clients -> {"idle", "holding", "done"}]
    /\ stored \in Nat
    /\ highest \in Nat

Init ==
    /\ holder = NoOne
    /\ lastToken = 0
    /\ token = [c \in Clients |-> 0]
    /\ pc = [c \in Clients |-> "idle"]
    /\ stored = 0
    /\ highest = 0

Max(a, b) == IF a < b THEN b ELSE a

Acquire(c) ==
    /\ pc[c] = "idle"
    /\ holder = NoOne
    /\ holder' = c
    /\ lastToken' = lastToken + 1
    /\ token' = [token EXCEPT ![c] = lastToken + 1]
    /\ pc' = [pc EXCEPT ![c] = "holding"]
    /\ UNCHANGED <<stored, highest>>

LeaseExpires ==
    /\ holder # NoOne
    /\ holder' = NoOne
    /\ UNCHANGED <<lastToken, token, pc, stored, highest>>

Accepted(c) == ~Fenced \/ token[c] >= highest

Write(c) ==
    /\ pc[c] = "holding"
    /\ pc' = [pc EXCEPT ![c] = "done"]
    /\ holder' = IF holder = c THEN NoOne ELSE holder
    /\ IF Accepted(c)
       THEN /\ stored' = token[c]
            /\ highest' = Max(highest, token[c])
       ELSE UNCHANGED <<stored, highest>>
    /\ UNCHANGED <<lastToken, token>>

Finished ==
    /\ \A c \in Clients : pc[c] = "done"
    /\ UNCHANGED vars

Next ==
    \/ \E c \in Clients : Acquire(c) \/ Write(c)
    \/ LeaseExpires
    \/ Finished

Spec == Init /\ [][Next]_vars

NoStaleOverwrite == stored = highest

====
