package edu.navigator.quiz;

import java.io.IOException;
import java.util.Optional;

/** Chooses the next practice question for a learner. */
public interface QuestionSelector {
    Optional<Question> next(String studentId, String courseId) throws IOException;
}
