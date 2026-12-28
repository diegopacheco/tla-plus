---- MODULE CacheAside ----
EXTENDS Naturals

CONSTANTS Readers, MaxWrites, Leased

VARIABLES db, cache, generation, writer, pc, seen, lease

vars == <<db, cache, generation, writer, pc, seen, lease>>

Empty == 0

TypeOK ==
    /\ db \in 1..(MaxWrites + 1)
    /\ cache \in 0..(MaxWrites + 1)
    /\ generation \in 0..MaxWrites
    /\ writer \in {"idle", "written"}
    /\ pc \in [Readers -> {"idle", "missed", "loaded"}]
    /\ seen \in [Readers -> 0..(MaxWrites + 1)]
    /\ lease \in [Readers -> 0..MaxWrites]

Init ==
    /\ db = 1
    /\ cache = Empty
    /\ generation = 0
    /\ writer = "idle"
    /\ pc = [r \in Readers |-> "idle"]
    /\ seen = [r \in Readers |-> 0]
    /\ lease = [r \in Readers |-> 0]

Goto(r, label) == pc' = [pc EXCEPT ![r] = label]

Miss(r) ==
    /\ pc[r] = "idle"
    /\ cache = Empty
    /\ lease' = [lease EXCEPT ![r] = generation]
    /\ Goto(r, "missed")
    /\ UNCHANGED <<db, cache, generation, writer, seen>>

LoadFromDb(r) ==
    /\ pc[r] = "missed"
    /\ seen' = [seen EXCEPT ![r] = db]
    /\ Goto(r, "loaded")
    /\ UNCHANGED <<db, cache, generation, writer, lease>>

FillCache(r) ==
    /\ pc[r] = "loaded"
    /\ cache' = IF ~Leased \/ lease[r] = generation THEN seen[r] ELSE cache
    /\ Goto(r, "idle")
    /\ UNCHANGED <<db, generation, writer, seen, lease>>

WriteDb ==
    /\ writer = "idle"
    /\ db <= MaxWrites
    /\ db' = db + 1
    /\ writer' = "written"
    /\ UNCHANGED <<cache, generation, pc, seen, lease>>

Invalidate ==
    /\ writer = "written"
    /\ cache' = Empty
    /\ generation' = generation + 1
    /\ writer' = "idle"
    /\ UNCHANGED <<db, pc, seen, lease>>

Finished ==
    /\ writer = "idle"
    /\ db = MaxWrites + 1
    /\ \A r \in Readers : pc[r] = "idle"
    /\ UNCHANGED vars

Next ==
    \/ \E r \in Readers : Miss(r) \/ LoadFromDb(r) \/ FillCache(r)
    \/ WriteDb
    \/ Invalidate
    \/ Finished

Spec == Init /\ [][Next]_vars

NoStaleCacheAfterInvalidation ==
    (writer = "idle" /\ cache # Empty) => cache = db

====
