package edu.navigator.model;

import edu.navigator.i18n.InvalidInputException;
import java.time.LocalDateTime;

/**
 * One practice attempt by one learner. Knowledge point IDs are scoped to their course, preventing
 * cross-course collisions. Records written before accounts existed have no student ID and are
 * attributed to {@link #DEFAULT_STUDENT}.
 */
public record PracticeRecord(String courseId, String knowledgePointId, boolean correct, LocalDateTime attemptedAt,
                             String studentId) {
    public static final String DEFAULT_STUDENT = "learner";

    public PracticeRecord {
        if (courseId == null || courseId.isBlank() || knowledgePointId == null || knowledgePointId.isBlank()) {
            throw new InvalidInputException("error.record.ids");
        }
        if (attemptedAt == null) throw new InvalidInputException("error.record.time");
        studentId = studentId == null || studentId.isBlank() ? DEFAULT_STUDENT : studentId.trim();
    }

    public PracticeRecord(String courseId, String knowledgePointId, boolean correct, LocalDateTime attemptedAt) {
        this(courseId, knowledgePointId, correct, attemptedAt, DEFAULT_STUDENT);
    }
}
