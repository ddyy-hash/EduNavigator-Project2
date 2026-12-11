package edu.navigator.persistence;

import java.io.IOException;
import java.util.List;
import static edu.navigator.persistence.Jdbc.select;
import static edu.navigator.persistence.Jdbc.update;

import edu.navigator.rag.DocumentRepository;
import edu.navigator.rag.Document;
import java.sql.Timestamp;

final class DocumentDao implements DocumentRepository {
    private final DatabaseManager database;

    DocumentDao(DatabaseManager database) { this.database = database; }

    @Override public List<Document> findAll() throws IOException {
        return database.read(connection -> select(connection, "SELECT * FROM materials ORDER BY imported_at, id",
                row -> new Document(row.getString("id"), row.getString("course_id"), row.getString("title"),
                        row.getString("file_name"), row.getInt("chunk_count"), row.getTimestamp("imported_at").toLocalDateTime())));
    }

    @Override public void save(Document document) throws IOException {
        database.write(connection -> {
            update(connection, "DELETE FROM materials WHERE id = ?", document.id());
            update(connection, "INSERT INTO materials VALUES (?, ?, ?, ?, ?, ?)", document.id(), document.courseId(),
                    document.title(), document.fileName(), document.chunkCount(), Timestamp.valueOf(document.importedAt()));
            return null;
        });
    }

    @Override public void delete(String documentId) throws IOException {
        database.write(connection -> update(connection, "DELETE FROM materials WHERE id = ?", documentId));
    }
}

