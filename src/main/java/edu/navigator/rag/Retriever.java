package edu.navigator.rag;

import java.io.IOException;
import java.util.List;

/** Finds the chunks of a course that best match a query. */
public interface Retriever {
    List<SearchHit> search(String courseId, String query, int k) throws IOException;

    /** Called after chunks are added or removed so the retriever can rebuild its index. */
    default void invalidate() { }
}
