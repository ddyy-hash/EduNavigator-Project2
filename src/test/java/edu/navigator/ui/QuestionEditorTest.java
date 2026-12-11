package edu.navigator.ui;

import edu.navigator.quiz.MultipleChoiceQuestion;
import edu.navigator.quiz.QuestionFactory;
import edu.navigator.quiz.QuestionType;
import edu.navigator.quiz.ShortAnswerQuestion;
import edu.navigator.quiz.TrueFalseQuestion;
import org.junit.Test;
import static org.junit.Assert.*;

public class QuestionEditorTest {
    @Test public void multipleChoiceDraftUsesOneBasedAnswerAndSeparateOptions() {
        var draft = QuestionEditor.draft("COMP603", "OOP", QuestionType.MULTIPLE_CHOICE,
                "Which modifier?", null, "", "public\r\nprivate\r\nprotected", "2");
        var question = (MultipleChoiceQuestion) QuestionFactory.create(identified(draft));
        assertEquals(3, question.options().size());
        assertTrue(question.grade("B").correct());
    }

    @Test public void shortAnswerDraftUsesSeparateKeywords() {
        var draft = QuestionEditor.draft("COMP603", "OOP", QuestionType.SHORT_ANSWER,
                "Explain encapsulation.", null, "", "state\n methods", null);
        var question = (ShortAnswerQuestion) QuestionFactory.create(identified(draft));
        assertEquals(2, question.keywords().size());
        assertTrue(question.grade("Hide state behind methods.").correct());
    }

    @Test public void trueFalseDraftPreservesFalseAnswer() {
        var draft = QuestionEditor.draft("COMP603", "OOP", QuestionType.TRUE_FALSE,
                "All fields must be public.", null, "", "", "false");
        var question = (TrueFalseQuestion) QuestionFactory.create(identified(draft));
        assertTrue(question.grade("false").correct());
    }

    @Test public void malformedChoiceNumberHasClearFeedback() {
        var failure = assertThrows(IllegalArgumentException.class,
                () -> QuestionEditor.draft("COMP603", "OOP", QuestionType.MULTIPLE_CHOICE,
                        "Which modifier?", null, "", "public\nprivate", "second"));
        assertTrue(failure.getMessage().contains("option number"));
    }

    private edu.navigator.quiz.QuestionRecord identified(edu.navigator.quiz.QuestionRecord draft) {
        return new edu.navigator.quiz.QuestionRecord("test-question", draft.courseId(), draft.knowledgePointId(),
                draft.type(), draft.prompt(), draft.difficulty(), draft.explanation(),
                draft.options(), draft.correctIndex(), draft.trueAnswer(), draft.keywords(), draft.source());
    }
}

