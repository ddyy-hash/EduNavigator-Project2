package edu.navigator.quiz;

import edu.navigator.i18n.InvalidInputException;

/**
 * A practice question about one course-scoped knowledge point. Each subclass grades its own kind
 * of answer, so practice code calls {@link #grade(String)} without knowing the question type.
 */
public abstract class Question {
    private final String id;
    private final String courseId;
    private final String knowledgePointId;
    private final String prompt;
    private final Difficulty difficulty;
    private final String explanation;

    protected Question(String id, String courseId, String knowledgePointId, String prompt, Difficulty difficulty, String explanation) {
        this.id = require(id);
        this.courseId = require(courseId);
        this.knowledgePointId = require(knowledgePointId);
        this.prompt = require(prompt);
        this.difficulty = difficulty == null ? Difficulty.MEDIUM : difficulty;
        this.explanation = explanation == null ? "" : explanation.strip();
    }

    public String id() { return id; }
    public String courseId() { return courseId; }
    public String knowledgePointId() { return knowledgePointId; }
    public String prompt() { return prompt; }
    public Difficulty difficulty() { return difficulty; }
    public String explanation() { return explanation; }

    public abstract QuestionType type();

    /** Grades a typed answer. A blank or unparseable answer is reported, not counted as wrong. */
    public abstract GradeResult grade(String answer);

    private static String require(String value) {
        if (value == null || value.isBlank()) throw new InvalidInputException("quiz.fieldRequired");
        return value.strip();
    }
}
