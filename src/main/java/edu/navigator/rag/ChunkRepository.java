package edu.navigator.rag;

import java.io.IOException;
import java.util.List;

/** Storage port for chunks. */
public interface ChunkRepository {
    List<Chunk> findAll() throws IOException;
    void addAll(List<Chunk> chunks) throws IOException;
    void deleteByDocument(String documentId) throws IOException;
}
