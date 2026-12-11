package edu.navigator.rag;

import edu.navigator.repository.JsonFile;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/** Chunks in chunks.json. */
public final class FileChunkRepository implements ChunkRepository {
    public static final String FILE_NAME = "chunks.json";
    private final JsonFile<Chunk> file;

    public FileChunkRepository(Path path) { file = new JsonFile<>(path, Chunk.class); }

    @Override public List<Chunk> findAll() throws IOException { return file.read(); }

    @Override public void addAll(List<Chunk> chunks) throws IOException {
        List<Chunk> items = file.read();
        items.addAll(chunks);
        file.write(items);
    }

    @Override public void deleteByDocument(String documentId) throws IOException {
        List<Chunk> items = file.read();
        if (items.removeIf(c -> c.documentId().equals(documentId))) file.write(items);
    }
}
