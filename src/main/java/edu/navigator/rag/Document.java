package edu.navigator.rag;

import java.time.LocalDateTime;

/** An imported course material file; its text is stored as chunks. */
public record Document(String id, String courseId, String title, String fileName, int chunkCount, LocalDateTime importedAt) { }
