package edu.navigator.rag;

import java.io.IOException;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * Okapi BM25 ranking (k1 = 1.2, b = 0.75) over an in-memory inverted index per course,
 * built lazily from the chunk repository and rebuilt after {@link #invalidate()}.
 */
public final class Bm25Retriever implements Retriever {
    private static final double K1 = 1.2;
    private static final double B = 0.75;

    private final ChunkRepository chunks;
    private final Tokenizer tokenizer;
    private final Map<String, CourseIndex> indexes = new HashMap<>();

    public Bm25Retriever(ChunkRepository chunks, Tokenizer tokenizer) {
        this.chunks = chunks;
        this.tokenizer = tokenizer;
    }

    @Override public synchronized List<SearchHit> search(String courseId, String query, int k) throws IOException {
        if (k <= 0 || query == null || query.isBlank()) return List.of();
        CourseIndex index = indexes.containsKey(courseId) ? indexes.get(courseId) : build(courseId);
        indexes.put(courseId, index);
        Map<String, Double> scores = new HashMap<>();
        for (String term : new LinkedHashSet<>(tokenizer.tokens(query))) {
            Map<String, Integer> postings = index.postings.get(term);
            if (postings == null) continue;
            double idf = Math.log(1 + (index.size - postings.size() + 0.5) / (postings.size() + 0.5));
            for (var posting : postings.entrySet()) {
                double tf = posting.getValue();
                double length = index.lengths.get(posting.getKey());
                double norm = tf * (K1 + 1) / (tf + K1 * (1 - B + B * length / index.averageLength));
                scores.merge(posting.getKey(), idf * norm, Double::sum);
            }
        }
        return scores.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue(Comparator.reverseOrder()).thenComparing(Map.Entry.comparingByKey()))
                .limit(k)
                .map(e -> new SearchHit(index.byId.get(e.getKey()), e.getValue()))
                .toList();
    }

    @Override public synchronized void invalidate() { indexes.clear(); }

    private CourseIndex build(String courseId) throws IOException {
        CourseIndex index = new CourseIndex();
        long totalLength = 0;
        for (Chunk chunk : chunks.findAll()) {
            if (!chunk.courseId().equals(courseId)) continue;
            List<String> terms = tokenizer.tokens(chunk.text());
            index.byId.put(chunk.id(), chunk);
            index.lengths.put(chunk.id(), terms.size());
            totalLength += terms.size();
            for (String term : terms) index.postings.computeIfAbsent(term, t -> new HashMap<>()).merge(chunk.id(), 1, Integer::sum);
        }
        index.size = index.byId.size();
        index.averageLength = index.size == 0 ? 1 : Math.max(1, (double) totalLength / index.size);
        return index;
    }

    /** term -> (chunk id -> term frequency), plus chunk lengths for length normalisation. */
    private static final class CourseIndex {
        final Map<String, Map<String, Integer>> postings = new HashMap<>();
        final Map<String, Integer> lengths = new HashMap<>();
        final Map<String, Chunk> byId = new HashMap<>();
        int size;
        double averageLength;
    }
}
