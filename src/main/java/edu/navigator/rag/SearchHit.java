package edu.navigator.rag;

/** A retrieved chunk and its relevance score (higher is better; comparable within one query). */
public record SearchHit(Chunk chunk, double score) { }
