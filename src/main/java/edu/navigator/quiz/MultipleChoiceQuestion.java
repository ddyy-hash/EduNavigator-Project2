package edu.navigator.quiz;

import edu.navigator.i18n.InvalidInputException;
import java.util.List;
import java.util.Locale;

/** Two to six options; the answer is a letter (A, B, ...) or an option number (1, 2, ...). */
public final class MultipleChoiceQuestion extends Question {
    private final List<String> options;
    private final int correctIndex;

    public MultipleChoiceQuestion(String id, String courseId, String knowledgePointId, String prompt, Difficulty difficulty,
                                  String explanation, List<String> options, int correctIndex) {
        super(id, courseId, knowledgePointId, prompt, difficulty, explanation);
        if (options == null || options.size() < 2 || options.size() > 6 || options.stream().anyMatch(o -> o == null || o.isBlank())) {
            throw new InvalidInputException("quiz.optionsInvalid");
        }
        if (correctIndex < 0 || correctIndex >= options.size()) throw new InvalidInputException("quiz.correctIndexInvalid");
        this.options = options.stream().map(String::strip).toList();
        this.correctIndex = correctIndex;
    }

    public List<String> options() { return options; }
    public int correctIndex() { return correctIndex; }
    public static char letter(int index) { return (char) ('A' + index); }

    @Override public QuestionType type() { return QuestionType.MULTIPLE_CHOICE; }

    @Override public GradeResult grade(String answer) {
        int chosen = parse(answer);
        if (chosen < 0) return GradeResult.invalid("quiz.answerChoice");
        if (chosen == correctIndex) return GradeResult.right();
        return new GradeResult(false, "quiz.wrongChoice", List.of(String.valueOf(letter(correctIndex)), options.get(correctIndex)), true);
    }

    /** Index of the chosen option, or -1 when the answer is not a valid letter or number. */
    private int parse(String answer) {
        if (answer == null) return -1;
        String value = answer.strip().toUpperCase(Locale.ROOT);
        if (value.length() == 1 && value.charAt(0) >= 'A' && value.charAt(0) < 'A' + options.size()) return value.charAt(0) - 'A';
        try {
            int number = Integer.parseInt(value);
            return number >= 1 && number <= options.size() ? number - 1 : -1;
        } catch (NumberFormatException ex) {
            return -1;
        }
    }
}
