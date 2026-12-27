---- MODULE BoundedQueue ----
EXTENDS Naturals

CONSTANTS Producers, Consumers, Capacity, Mode

VARIABLES size, waiting

vars == <<size, waiting>>

Threads == Producers \cup Consumers

TypeOK ==
    /\ Mode \in {"notify", "notifyAll", "conditions"}
    /\ size \in Nat
    /\ waiting \subseteq Threads

Init ==
    /\ size = 0
    /\ waiting = {}

WakeOne(candidates) ==
    IF candidates = {}
    THEN UNCHANGED waiting
    ELSE \E t \in candidates : waiting' = waiting \ {t}

Signal(otherSide) ==
    CASE Mode = "notify" -> WakeOne(waiting)
      [] Mode = "notifyAll" -> waiting' = {}
      [] Mode = "conditions" -> WakeOne(waiting \cap otherSide)

Wait(t) ==
    /\ waiting' = waiting \cup {t}
    /\ UNCHANGED size

Put(p) ==
    /\ p \notin waiting
    /\ IF size = Capacity
       THEN Wait(p)
       ELSE size' = size + 1 /\ Signal(Consumers)

Take(c) ==
    /\ c \notin waiting
    /\ IF size = 0
       THEN Wait(c)
       ELSE size' = size - 1 /\ Signal(Producers)

Next ==
    \/ \E p \in Producers : Put(p)
    \/ \E c \in Consumers : Take(c)

Spec == Init /\ [][Next]_vars

NeverOverCapacity == size <= Capacity

====
