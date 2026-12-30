package com.github.diegopacheco.fencing.document;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class DocumentRepository {

    private static final String UPSERT = """
            INSERT INTO document (id, content, token) VALUES (:id, :content, :token)
            ON CONFLICT (id) DO UPDATE SET content = EXCLUDED.content, token = EXCLUDED.token
            """;

    private final JdbcClient jdbc;

    public DocumentRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void overwrite(Document document) {
        write(UPSERT, document);
    }

    public boolean writeIfTokenIsCurrent(Document document) {
        return write(UPSERT + "WHERE document.token <= EXCLUDED.token", document) == 1;
    }

    public Optional<Document> find(String id) {
        return jdbc.sql("SELECT id, content, token FROM document WHERE id = :id")
                .param("id", id)
                .query(Document.class)
                .optional();
    }

    public List<Document> findAll() {
        return jdbc.sql("SELECT id, content, token FROM document ORDER BY id").query(Document.class).list();
    }

    private int write(String sql, Document document) {
        return jdbc.sql(sql)
                .param("id", document.id())
                .param("content", document.content())
                .param("token", document.token())
                .update();
    }
}
