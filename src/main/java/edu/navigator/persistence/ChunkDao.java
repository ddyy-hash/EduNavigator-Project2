package edu.navigator.persistence;

import java.io.IOException;
import java.util.List;
import static edu.navigator.persistence.Jdbc.select;
import static edu.navigator.persistence.Jdbc.update;

import edu.navigator.rag.ChunkRepository;
import edu.navigator.rag.Chunk;

final class ChunkDao implements ChunkRepository {
    private final DatabaseManager database;

    ChunkDao(DatabaseManager database) { this.database = database; }

    @Override public List<Chunk> findAll() throws IOException {
        return database.read(connection -> select(connection, "SELECT * FROM passages ORDER BY document_id, position",
                row -> new Chunk(row.getString("id"), row.getString("course_id"), row.getString("document_id"),
                        row.getString("source_name"), row.getInt("position"), row.getString("passage"))));
    }

    @Override public void addAll(List<Chunk> chunks) throws IOException {
        database.write(connection -> {
            for (Chunk chunk : chunks) {
                update(connection, "INSERT INTO passages VALUES (?, ?, ?, ?, ?, ?)", chunk.id(), chunk.courseId(),
                        chunk.documentId(), chunk.source(), chunk.index(), chunk.text());
            }
            return null;
        });
    }

    @Override public void deleteByDocument(String documentId) throws IOException {
        database.write(connection -> update(connection, "DELETE FROM passages WHERE document_id = ?", documentId));
    }
}

