---- MODULE IdempotentConsumer ----
EXTENDS Naturals

CONSTANTS Consumers, MaxDeliveries, Mode

VARIABLES deliveries, acked, inbox, credits, pc

vars == <<deliveries, acked, inbox, credits, pc>>

TypeOK ==
    /\ Mode \in {"naive", "checkThenAct", "inbox"}
    /\ deliveries \in 0..MaxDeliveries
    /\ acked \in BOOLEAN
    /\ inbox \in BOOLEAN
    /\ credits \in Nat
    /\ pc \in [Consumers -> {"idle", "received", "checked", "handled"}]

Init ==
    /\ deliveries = 0
    /\ acked = FALSE
    /\ inbox = FALSE
    /\ credits = 0
    /\ pc = [c \in Consumers |-> "idle"]

Goto(c, label) == pc' = [pc EXCEPT ![c] = label]

Deliver(c) ==
    /\ pc[c] = "idle"
    /\ ~acked
    /\ deliveries < MaxDeliveries
    /\ deliveries' = deliveries + 1
    /\ Goto(c, "received")
    /\ UNCHANGED <<acked, inbox, credits>>

Check(c) ==
    /\ Mode = "checkThenAct"
    /\ pc[c] = "received"
    /\ Goto(c, IF inbox THEN "handled" ELSE "checked")
    /\ UNCHANGED <<deliveries, acked, inbox, credits>>

Credit(c) ==
    /\ \/ Mode = "naive" /\ pc[c] = "received"
       \/ Mode = "checkThenAct" /\ pc[c] = "checked"
    /\ credits' = credits + 1
    /\ inbox' = TRUE
    /\ Goto(c, "handled")
    /\ UNCHANGED <<deliveries, acked>>

InsertInboxAndCredit(c) ==
    /\ Mode = "inbox"
    /\ pc[c] = "received"
    /\ credits' = IF inbox THEN credits ELSE credits + 1
    /\ inbox' = TRUE
    /\ Goto(c, "handled")
    /\ UNCHANGED <<deliveries, acked>>

Ack(c) ==
    /\ pc[c] = "handled"
    /\ acked' = TRUE
    /\ Goto(c, "idle")
    /\ UNCHANGED <<deliveries, inbox, credits>>

Crash(c) ==
    /\ pc[c] # "idle"
    /\ Goto(c, "idle")
    /\ UNCHANGED <<deliveries, acked, inbox, credits>>

Finished ==
    /\ \A c \in Consumers : pc[c] = "idle"
    /\ acked \/ deliveries = MaxDeliveries
    /\ UNCHANGED vars

Next ==
    \/ \E c \in Consumers :
        \/ Deliver(c)
        \/ Check(c)
        \/ Credit(c)
        \/ InsertInboxAndCredit(c)
        \/ Ack(c)
        \/ Crash(c)
    \/ Finished

Spec == Init /\ [][Next]_vars

CreditedAtMostOnce == credits <= 1

AckedMeansCredited == acked => credits >= 1

====
