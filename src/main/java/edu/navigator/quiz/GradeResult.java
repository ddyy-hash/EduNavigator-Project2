package edu.navigator.quiz;

import java.util.List;

/**
 * Outcome of grading one answer. Feedback is a message key plus arguments so the UI can show it in
 * the learner's language. {@code counted} is false for unusable input, which is not recorded.
 */
public record GradeResult(boolean correct, String feedbackKey, List<String> args, boolean counted) {
    public GradeResult { args = List.copyOf(args); }

    public static GradeResult right() { return new GradeResult(true, "quiz.correct", List.of(), true); }

    public static GradeResult invalid(String key) { return new GradeResult(false, key, List.of(), false); }
}
