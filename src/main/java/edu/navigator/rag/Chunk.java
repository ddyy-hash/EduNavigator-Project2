package edu.navigator.rag;

/** A retrievable passage of an imported document. {@code source} is the file name shown in citations. */
public record Chunk(String id, String courseId, String documentId, String source, int index, String text) {
    public String label() { return source + "#" + (index + 1); }
}
