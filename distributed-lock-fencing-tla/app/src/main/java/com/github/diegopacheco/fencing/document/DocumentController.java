package com.github.diegopacheco.fencing.document;

import com.github.diegopacheco.fencing.lease.Lease;
import com.github.diegopacheco.fencing.lease.LeaseService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;

@RestController
@RequestMapping("/api")
public class DocumentController {

    public record LeaseRequest(String holder, long ttlMillis) {
    }

    public record WriteRequest(String content, long token) {
    }

    private final LeaseService leases;
    private final FencedDocumentService fenced;
    private final DocumentRepository documents;

    public DocumentController(LeaseService leases, FencedDocumentService fenced, DocumentRepository documents) {
        this.leases = leases;
        this.fenced = fenced;
        this.documents = documents;
    }

    @PostMapping("/leases/{name}")
    public ResponseEntity<Lease> acquire(@PathVariable String name, @RequestBody LeaseRequest request) {
        return leases.acquire(name, request.holder(), Duration.ofMillis(request.ttlMillis()))
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.CONFLICT).build());
    }

    @PutMapping("/documents/{id}")
    public ResponseEntity<String> write(@PathVariable String id, @RequestBody WriteRequest request) {
        return fenced.write(new Document(id, request.content(), request.token()))
                ? ResponseEntity.ok("WRITTEN")
                : ResponseEntity.status(HttpStatus.CONFLICT).body("STALE_TOKEN");
    }

    @GetMapping("/documents")
    public List<Document> documents() {
        return documents.findAll();
    }
}
