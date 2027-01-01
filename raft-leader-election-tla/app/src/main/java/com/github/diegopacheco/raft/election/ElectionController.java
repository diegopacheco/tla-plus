package com.github.diegopacheco.raft.election;

import com.github.diegopacheco.raft.node.NodeState;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/clusters/{cluster}")
public class ElectionController {

    private final ElectionService elections;

    public ElectionController(ElectionService elections) {
        this.elections = elections;
    }

    @PostMapping("/nodes/{node}/campaign")
    public ElectionResult campaign(@PathVariable String cluster, @PathVariable String node) {
        elections.createCluster(cluster);
        return elections.campaign(cluster, node);
    }

    @GetMapping
    public List<NodeState> states(@PathVariable String cluster) {
        return elections.states(cluster);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail invalid(IllegalArgumentException error) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, error.getMessage());
    }
}
