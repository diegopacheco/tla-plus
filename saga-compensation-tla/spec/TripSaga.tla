---- MODULE TripSaga ----
EXTENDS Naturals

CONSTANTS Services, Tombstone

VARIABLES saga, reservation, bookRequest, cancelRequest

vars == <<saga, reservation, bookRequest, cancelRequest>>

TypeOK ==
    /\ saga \in {"running", "completed", "cancelled"}
    /\ reservation \in [Services -> {"none", "booked", "cancelled"}]
    /\ bookRequest \in [Services -> {"sent", "handled"}]
    /\ cancelRequest \in [Services -> {"unsent", "sent", "handled"}]

Init ==
    /\ saga = "running"
    /\ reservation = [s \in Services |-> "none"]
    /\ bookRequest = [s \in Services |-> "sent"]
    /\ cancelRequest = [s \in Services |-> "unsent"]

HandleBook(s) ==
    /\ bookRequest[s] = "sent"
    /\ bookRequest' = [bookRequest EXCEPT ![s] = "handled"]
    /\ reservation' = [reservation EXCEPT ![s] = IF @ = "none" THEN "booked" ELSE @]
    /\ UNCHANGED <<saga, cancelRequest>>

HandleCancel(s) ==
    /\ cancelRequest[s] = "sent"
    /\ cancelRequest' = [cancelRequest EXCEPT ![s] = "handled"]
    /\ reservation' = [reservation EXCEPT ![s] =
                          IF @ = "booked" \/ Tombstone THEN "cancelled" ELSE @]
    /\ UNCHANGED <<saga, bookRequest>>

Complete ==
    /\ saga = "running"
    /\ \A s \in Services : reservation[s] = "booked"
    /\ saga' = "completed"
    /\ UNCHANGED <<reservation, bookRequest, cancelRequest>>

TimeoutAndCompensate ==
    /\ saga = "running"
    /\ saga' = "cancelled"
    /\ cancelRequest' = [s \in Services |-> "sent"]
    /\ UNCHANGED <<reservation, bookRequest>>

Settled ==
    /\ saga # "running"
    /\ \A s \in Services : bookRequest[s] = "handled" /\ cancelRequest[s] # "sent"

Finished == Settled /\ UNCHANGED vars

Next ==
    \/ \E s \in Services : HandleBook(s) \/ HandleCancel(s)
    \/ Complete
    \/ TimeoutAndCompensate
    \/ Finished

Spec == Init /\ [][Next]_vars

NoOrphanReservation ==
    (Settled /\ saga = "cancelled") => \A s \in Services : reservation[s] # "booked"

CompletedMeansAllBooked ==
    saga = "completed" => \A s \in Services : reservation[s] = "booked"

====
