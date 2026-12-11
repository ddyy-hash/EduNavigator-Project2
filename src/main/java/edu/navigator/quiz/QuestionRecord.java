package edu.navigator.quiz;

import java.util.List;

/**
 * Stored form of any question in questions.json. Only the fields of its type are used:
 * options + correctIndex (multiple choice), trueAnswer (true/false), keywords (short answer).
 */
public record QuestionRecord(String id, String courseId, String knowledgePointId, QuestionType type, String prompt,
                             Difficulty difficulty, String explanation, List<String> options, Integer correctIndex,
                             Boolean trueAnswer, List<String> keywords, String source) {
    public QuestionRecord {
        options = options == null ? List.of() : List.copyOf(options);
        keywords = keywords == null ? List.of() : List.copyOf(keywords);
        source = source == null || source.isBlank() ? "bank" : source;
    }
}
