package edu.navigator.quiz;

import edu.navigator.i18n.InvalidInputException;
import java.util.List;
import java.util.Locale;

/**
 * A free-text answer graded by required keywords: correct when at least 60% of the keywords appear
 * (case-insensitive). Feedback lists the missing keywords.
 */
public final class ShortAnswerQuestion extends Question {
    static final double PASS_RATIO = 0.6;
    private final List<String> keywords;

    public ShortAnswerQuestion(String id, String courseId, String knowledgePointId, String prompt, Difficulty difficulty,
                               String explanation, List<String> keywords) {
        super(id, courseId, knowledgePointId, prompt, difficulty, explanation);
        if (keywords == null || keywords.stream().allMatch(k -> k == null || k.isBlank())) {
            throw new InvalidInputException("quiz.keywordsRequired");
        }
        this.keywords = keywords.stream().filter(k -> k != null && !k.isBlank()).map(String::strip).toList();
    }

    public List<String> keywords() { return keywords; }

    @Override public QuestionType type() { return QuestionType.SHORT_ANSWER; }

    @Override public GradeResult grade(String given) {
        if (given == null || given.isBlank()) return GradeResult.invalid("quiz.answerBlank");
        String text = given.toLowerCase(Locale.ROOT);
        List<String> missing = keywords.stream().filter(k -> !text.contains(k.toLowerCase(Locale.ROOT))).toList();
        int found = keywords.size() - missing.size();
        if (found >= Math.ceil(keywords.size() * PASS_RATIO)) {
            return missing.isEmpty() ? GradeResult.right()
                    : new GradeResult(true, "quiz.correctMissing", List.of(String.join(", ", missing)), true);
        }
        return new GradeResult(false, "quiz.wrongShort", List.of(String.join(", ", missing)), true);
    }
}
