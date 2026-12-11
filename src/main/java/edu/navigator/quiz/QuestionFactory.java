package edu.navigator.quiz;

import edu.navigator.i18n.InvalidInputException;
import java.util.List;

/** Factory between the stored record and the Question subclasses. */
public final class QuestionFactory {
    private QuestionFactory() { }

    public static Question create(QuestionRecord r) {
        if (r == null || r.type() == null) throw new InvalidInputException("quiz.typeRequired");
        return switch (r.type()) {
            case MULTIPLE_CHOICE -> new MultipleChoiceQuestion(r.id(), r.courseId(), r.knowledgePointId(), r.prompt(), r.difficulty(),
                    r.explanation(), r.options(), r.correctIndex() == null ? -1 : r.correctIndex());
            case TRUE_FALSE -> {
                if (r.trueAnswer() == null) throw new InvalidInputException("quiz.trueAnswerRequired");
                yield new TrueFalseQuestion(r.id(), r.courseId(), r.knowledgePointId(), r.prompt(), r.difficulty(), r.explanation(), r.trueAnswer());
            }
            case SHORT_ANSWER -> new ShortAnswerQuestion(r.id(), r.courseId(), r.knowledgePointId(), r.prompt(), r.difficulty(),
                    r.explanation(), r.keywords());
        };
    }

    public static QuestionRecord toRecord(Question q, String source) {
        List<String> options = List.of();
        Integer correctIndex = null;
        Boolean trueAnswer = null;
        List<String> keywords = List.of();
        if (q instanceof MultipleChoiceQuestion mc) { options = mc.options(); correctIndex = mc.correctIndex(); }
        else if (q instanceof TrueFalseQuestion tf) { trueAnswer = tf.answer(); }
        else if (q instanceof ShortAnswerQuestion sa) { keywords = sa.keywords(); }
        return new QuestionRecord(q.id(), q.courseId(), q.knowledgePointId(), q.type(), q.prompt(), q.difficulty(), q.explanation(),
                options, correctIndex, trueAnswer, keywords, source);
    }
}
