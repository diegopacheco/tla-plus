package com.github.diegopacheco.fencing.document;

import org.springframework.stereotype.Service;

@Service
public class UnfencedDocumentService {

    private final DocumentRepository documents;

    public UnfencedDocumentService(DocumentRepository documents) {
        this.documents = documents;
    }

    public void write(Document document) {
        documents.overwrite(document);
    }
}
