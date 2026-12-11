package edu.navigator.rag;

import java.util.List;

/** An AI answer and the course passages it was given, numbered [1]..[n] in the same order. */
public record RagAnswer(String answer, List<SearchHit> sources) {
    public RagAnswer { sources = List.copyOf(sources); }
}
