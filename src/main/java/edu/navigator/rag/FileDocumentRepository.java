package edu.navigator.rag;

import edu.navigator.repository.JsonFile;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/** Document metadata in documents.json. */
public final class FileDocumentRepository implements DocumentRepository {
    public static final String FILE_NAME = "documents.json";
    private final JsonFile<Document> file;

    public FileDocumentRepository(Path path) { file = new JsonFile<>(path, Document.class); }

    @Override public List<Document> findAll() throws IOException { return file.read(); }

    @Override public void save(Document document) throws IOException {
        List<Document> items = file.read();
        items.removeIf(d -> d.id().equals(document.id()));
        items.add(document);
        file.write(items);
    }

    @Override public void delete(String documentId) throws IOException {
        List<Document> items = file.read();
        if (items.removeIf(d -> d.id().equals(documentId))) file.write(items);
    }
}
