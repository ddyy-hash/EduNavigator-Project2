package edu.navigator.rag;

import java.io.IOException;
import java.util.List;

/** Storage port for imported document metadata. */
public interface DocumentRepository {
    List<Document> findAll() throws IOException;
    void save(Document document) throws IOException;
    void delete(String documentId) throws IOException;
}
