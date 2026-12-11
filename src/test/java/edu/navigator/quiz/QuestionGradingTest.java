package edu.navigator.quiz;

import edu.navigator.i18n.InvalidInputException;
import edu.navigator.model.PracticeRecord;
import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class QuestionGradingTest {
    private final MultipleChoiceQuestion choice = new MultipleChoiceQuestion("q1", "C", "P", "Pick", Difficulty.EASY, "",
            List.of("one", "two", "three"), 1);

    @Test void multipleChoiceAcceptsLettersAndNumbers() {
        assertTrue(choice.grade("b").correct());
        assertTrue(choice.grade(" 2 ").correct());
        GradeResult wrong = choice.grade("A");
        assertFalse(wrong.correct());
        assertTrue(wrong.counted());
        assertEquals(List.of("B", "two"), wrong.args());
    }

    @Test void multipleChoiceRejectsOutOfRangeAnswersWithoutCountingThem() {
        for (String answer : new String[] {"D", "4", "0", "", null, "maybe"}) {
            GradeResult result = choice.grade(answer);
            assertFalse(result.counted(), "not counted: " + answer);
            assertEquals("quiz.answerChoice", result.feedbackKey());
        }
    }

    @Test void trueFalseUnderstandsEnglishAndChinese() {
        var q = new TrueFalseQuestion("q2", "C", "P", "Java is typed", Difficulty.EASY, "", true);
        assertTrue(q.grade("T").correct());
        assertTrue(q.grade("对").correct());
        assertFalse(q.grade("false").correct());
        assertFalse(q.grade("perhaps").counted());
    }

    @Test void shortAnswerNeedsSixtyPercentOfKeywords() {
        var q = new ShortAnswerQuestion("q3", "C", "P", "Explain", Difficulty.HARD, "", List.of("override", "superclass", "runtime"));
        GradeResult two = q.grade("The subclass methods OVERRIDE the superclass one.");
        assertTrue(two.correct());
        assertEquals("quiz.correctMissing", two.feedbackKey());
        assertEquals(List.of("runtime"), two.args());
        GradeResult one = q.grade("It uses override.");
        assertFalse(one.correct());
        assertEquals("quiz.wrongShort", one.feedbackKey());
        assertEquals("quiz.correct", q.grade("override superclass runtime").feedbackKey());
        assertFalse(q.grade("  ").counted());
    }

    @Test void invalidQuestionsAreRejectedOnCreation() {
        assertThrows(InvalidInputException.class, () -> new MultipleChoiceQuestion("q", "C", "P", "x", Difficulty.EASY, "", List.of("only"), 0));
        assertThrows(InvalidInputException.class, () -> new MultipleChoiceQuestion("q", "C", "P", "x", Difficulty.EASY, "", List.of("a", "b"), 2));
        assertThrows(InvalidInputException.class, () -> new ShortAnswerQuestion("q", "C", "P", "x", Difficulty.EASY, "", List.of(" ")));
        assertThrows(InvalidInputException.class, () -> new TrueFalseQuestion(" ", "C", "P", "x", Difficulty.EASY, "", true));
    }

    @Test void factoryRoundTripKeepsTheSubclassAndAnswer() {
        Question restored = QuestionFactory.create(QuestionFactory.toRecord(choice, "bank"));
        assertInstanceOf(MultipleChoiceQuestion.class, restored);
        assertTrue(restored.grade("B").correct());
    }

    @Test void recentAttemptsWeighMoreThanOldOnes() {
        var model = new RecencyWeightedMastery();
        LocalDateTime t = LocalDateTime.now();
        var oldWrongNewRight = List.of(new PracticeRecord("C", "P", false, t), new PracticeRecord("C", "P", true, t));
        var oldRightNewWrong = List.of(new PracticeRecord("C", "P", true, t), new PracticeRecord("C", "P", false, t));
        assertEquals(1 / 1.7 * 100, model.mastery(oldWrongNewRight), 1e-9);
        assertTrue(model.mastery(oldWrongNewRight) > model.mastery(oldRightNewWrong));
        assertEquals(0, model.mastery(List.of()));
    }

    @Test void difficultyFollowsMasteryBands() {
        assertEquals(Difficulty.EASY, AdaptiveSelector.difficultyFor(0));
        assertEquals(Difficulty.MEDIUM, AdaptiveSelector.difficultyFor(40));
        assertEquals(Difficulty.HARD, AdaptiveSelector.difficultyFor(75));
    }
}
