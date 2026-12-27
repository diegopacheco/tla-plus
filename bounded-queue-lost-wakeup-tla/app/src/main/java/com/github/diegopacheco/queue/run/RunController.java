package com.github.diegopacheco.queue.run;

import com.github.diegopacheco.queue.buffer.ConditionQueue;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RunController {

    private final QueueRunner runner;

    public RunController(QueueRunner runner) {
        this.runner = runner;
    }

    @GetMapping("/api/runs")
    public RunResult run(@RequestParam int producers, @RequestParam int consumers,
                         @RequestParam int itemsPerProducer, @RequestParam int capacity) throws Exception {
        RunRequest request = new RunRequest(producers, consumers, itemsPerProducer, capacity);
        return runner.run(request, new ConditionQueue<>(capacity));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail invalid(IllegalArgumentException error) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, error.getMessage());
    }
}
