package edu.navigator.model;

import edu.navigator.i18n.InvalidInputException;
import java.time.LocalDateTime;

/** Only successful, explicitly identified provider answers are recorded. */
public record TutorExchange(String id, String provider, String model, String courseId,
                            String purpose, String question, String answer, LocalDateTime createdAt) {
    public TutorExchange {
        if (id == null || provider == null || model == null || courseId == null || purpose == null
                || question == null || question.isBlank() || answer == null || answer.isBlank() || createdAt == null) {
            throw new InvalidInputException("error.exchange.incomplete");
        }
    }
}
