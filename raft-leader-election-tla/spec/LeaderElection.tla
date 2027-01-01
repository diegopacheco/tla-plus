---- MODULE LeaderElection ----
EXTENDS Naturals, FiniteSets

CONSTANTS Nodes, Nobody, MaxTerm, MaxCrashes, DurableVote

VARIABLES term, votedFor, role, votes, elected, crashes

vars == <<term, votedFor, role, votes, elected, crashes>>

TypeOK ==
    /\ term \in [Nodes -> 0..MaxTerm]
    /\ votedFor \in [Nodes -> Nodes \cup {Nobody}]
    /\ role \in [Nodes -> {"follower", "candidate", "leader"}]
    /\ votes \in [Nodes -> SUBSET Nodes]
    /\ elected \subseteq (1..MaxTerm) \X Nodes
    /\ crashes \in 0..MaxCrashes

Init ==
    /\ term = [n \in Nodes |-> 0]
    /\ votedFor = [n \in Nodes |-> Nobody]
    /\ role = [n \in Nodes |-> "follower"]
    /\ votes = [n \in Nodes |-> {}]
    /\ elected = {}
    /\ crashes = 0

Campaign(n) ==
    /\ role[n] # "leader"
    /\ term[n] < MaxTerm
    /\ term' = [term EXCEPT ![n] = @ + 1]
    /\ votedFor' = [votedFor EXCEPT ![n] = n]
    /\ role' = [role EXCEPT ![n] = "candidate"]
    /\ votes' = [votes EXCEPT ![n] = {n}]
    /\ UNCHANGED <<elected, crashes>>

GrantVote(voter, candidate) ==
    /\ voter # candidate
    /\ role[candidate] = "candidate"
    /\ \/ term[voter] < term[candidate]
       \/ term[voter] = term[candidate] /\ votedFor[voter] = Nobody
    /\ term' = [term EXCEPT ![voter] = term[candidate]]
    /\ votedFor' = [votedFor EXCEPT ![voter] = candidate]
    /\ role' = [role EXCEPT ![voter] = "follower"]
    /\ votes' = [votes EXCEPT ![candidate] = @ \cup {voter}, ![voter] = {}]
    /\ UNCHANGED <<elected, crashes>>

BecomeLeader(n) ==
    /\ role[n] = "candidate"
    /\ Cardinality(votes[n]) * 2 > Cardinality(Nodes)
    /\ role' = [role EXCEPT ![n] = "leader"]
    /\ elected' = elected \cup {<<term[n], n>>}
    /\ UNCHANGED <<term, votedFor, votes, crashes>>

CrashAndRestart(n) ==
    /\ crashes < MaxCrashes
    /\ crashes' = crashes + 1
    /\ role' = [role EXCEPT ![n] = "follower"]
    /\ votes' = [votes EXCEPT ![n] = {}]
    /\ votedFor' = IF DurableVote THEN votedFor ELSE [votedFor EXCEPT ![n] = Nobody]
    /\ UNCHANGED <<term, elected>>

Next ==
    \/ \E n \in Nodes : Campaign(n) \/ BecomeLeader(n) \/ CrashAndRestart(n)
    \/ \E voter, candidate \in Nodes : GrantVote(voter, candidate)

Spec == Init /\ [][Next]_vars

OneLeaderPerTerm ==
    \A a, b \in elected : a[1] = b[1] => a[2] = b[2]

====
