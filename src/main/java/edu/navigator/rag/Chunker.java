package edu.navigator.rag;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits text into passages of about {@code size} characters. Paragraph boundaries are kept where
 * possible; long paragraphs are cut, and each passage repeats the last {@code overlap} characters
 * of the previous one so a sentence on a boundary is still retrievable.
 */
public final class Chunker {
    private final int size;
    private final int overlap;

    public Chunker() { this(800, 100); }

    public Chunker(int size, int overlap) {
        if (size < 50 || overlap < 0 || overlap >= size) throw new IllegalArgumentException("invalid chunk size/overlap");
        this.size = size;
        this.overlap = overlap;
    }

    public List<String> split(String text) {
        List<String> chunks = new ArrayList<>();
        if (text == null) return chunks;
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n').replace('\u0000', ' ');
        StringBuilder current = new StringBuilder();
        for (String paragraph : normalized.split("\n\\s*\n")) {
            String p = paragraph.strip().replaceAll("[ \\t]+", " ");
            if (p.isEmpty()) continue;
            if (current.length() > 0 && current.length() + p.length() + 2 > size) {
                emit(chunks, current);
            }
            if (current.length() > 0) current.append("\n\n");
            current.append(p);
            while (current.length() > size) {
                int cut = breakPoint(current, size);
                chunks.add(current.substring(0, cut).strip());
                current.delete(0, Math.max(1, cut - overlap));
            }
        }
        if (current.toString().strip().length() > 0) chunks.add(current.toString().strip());
        chunks.removeIf(String::isBlank);
        return chunks;
    }

    private void emit(List<String> chunks, StringBuilder current) {
        String chunk = current.toString().strip();
        if (!chunk.isEmpty()) chunks.add(chunk);
        String tail = chunk.length() > overlap ? chunk.substring(chunk.length() - overlap) : chunk;
        current.setLength(0);
        current.append(tail);
    }

    /** Prefers to cut after a sentence end or space within the last fifth of the window. */
    private static int breakPoint(CharSequence text, int limit) {
        for (int i = limit; i > limit * 4 / 5; i--) {
            char c = text.charAt(i - 1);
            if (c == '.' || c == '。' || c == '!' || c == '?' || c == '！' || c == '？' || c == '\n') return i;
        }
        for (int i = limit; i > limit * 4 / 5; i--) if (Character.isWhitespace(text.charAt(i - 1))) return i;
        return limit;
    }
}
