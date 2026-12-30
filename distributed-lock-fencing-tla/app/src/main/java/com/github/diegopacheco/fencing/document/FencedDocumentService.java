package com.github.diegopacheco.fencing.document;

import org.springframework.stereotype.Service;

@Service
public class FencedDocumentService {

    private final DocumentRepository documents;

    public FencedDocumentService(DocumentRepository documents) {
        this.documents = documents;
    }

    public boolean write(Document document) {
        return documents.writeIfTokenIsCurrent(document);
    }
}
