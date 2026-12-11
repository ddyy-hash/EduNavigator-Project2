package edu.navigator.quiz;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/** A statement the learner marks true or false (t/f, true/false, y/n, 对/错 are accepted). */
public final class TrueFalseQuestion extends Question {
    private static final Set<String> TRUE = Set.of("t", "true", "y", "yes", "对", "是", "正确");
    private static final Set<String> FALSE = Set.of("f", "false", "n", "no", "错", "否", "错误");
    private final boolean answer;

    public TrueFalseQuestion(String id, String courseId, String knowledgePointId, String prompt, Difficulty difficulty,
                             String explanation, boolean answer) {
        super(id, courseId, knowledgePointId, prompt, difficulty, explanation);
        this.answer = answer;
    }

    public boolean answer() { return answer; }

    @Override public QuestionType type() { return QuestionType.TRUE_FALSE; }

    @Override public GradeResult grade(String given) {
        String value = given == null ? "" : given.strip().toLowerCase(Locale.ROOT);
        boolean saidTrue = TRUE.contains(value);
        if (!saidTrue && !FALSE.contains(value)) return GradeResult.invalid("quiz.answerTrueFalse");
        if (saidTrue == answer) return GradeResult.right();
        return new GradeResult(false, "quiz.wrongTrueFalse", List.of(answer ? "true" : "false"), true);
    }
}
