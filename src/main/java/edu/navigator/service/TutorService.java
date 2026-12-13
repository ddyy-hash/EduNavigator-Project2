package edu.navigator.service;

import edu.navigator.i18n.InvalidInputException;
import edu.navigator.i18n.LocalizedIOException;
import edu.navigator.i18n.Language;
import edu.navigator.model.*;
import edu.navigator.repository.HistoryRepository;
import java.io.IOException;
import java.time.*;
import java.util.*;

/** Builds educational context and persists answers; it knows neither HTTP nor terminal I/O. */
public final class TutorService {
    private final CourseService courses;
    private final StudyService study;
    private final HistoryRepository history;
    private Language answerLanguage = Language.EN;
    public TutorService(CourseService courses, StudyService study, HistoryRepository history) {
        this.courses = courses; this.study = study; this.history = history;
    }
    /** The tutor is asked to answer in this language; the stored question stays as typed. */
    public void setAnswerLanguage(Language language) { answerLanguage = Objects.requireNonNull(language); }
    public TutorExchange ask(AiTutor tutor, String courseId, String question) throws IOException {
        if (question == null || question.isBlank()) throw new InvalidInputException("error.question.blank");
        if (question.length() > 4000) throw new InvalidInputException("error.question.tooLong", 4000);
        return query(tutor, PracticeRecord.DEFAULT_STUDENT, courseId, "QUESTION", question);
    }
    public TutorExchange suggestPlan(AiTutor tutor, String courseId, LocalDate target, int minutes) throws IOException {
        return suggestPlan(tutor, PracticeRecord.DEFAULT_STUDENT, courseId, target, minutes);
    }

    /** Explains one graded practice answer. The grade itself stays deterministic; the tutor only comments. */
    public TutorExchange explainAnswer(AiTutor tutor, String studentId, String courseId, String prompt,
                                       String given, boolean correct) throws IOException {
        if (prompt == null || prompt.isBlank()) throw new InvalidInputException("error.question.blank");
        if (given == null || given.isBlank()) throw new InvalidInputException("quiz.answerBlank");
        String question = "A learner answered this practice question: \"" + prompt + "\". Their answer was: \""
                + given + "\". The system graded it " + (correct ? "correct" : "incorrect")
                + ". In at most three sentences, explain why it is " + (correct ? "right" : "wrong")
                + " and name one thing to review. Do not change the grade.";
        return query(tutor, studentId, courseId, "ANSWER_FEEDBACK", question);
    }
    /** The plan context uses this student's own attempts, so two learners get different priorities. */
    public TutorExchange suggestPlan(AiTutor tutor, String studentId, String courseId, LocalDate target, int minutes) throws IOException {
        if (target == null || target.isBefore(LocalDate.now())) throw new InvalidInputException("error.date.past");
        if (minutes < 5 || minutes > 480) throw new InvalidInputException("error.minutes.range");
        String question = "Create a concise actionable study plan from " + LocalDate.now() + " through " + target
                + ", with " + minutes + " minutes per day. Prioritize unpractised and weaker knowledge points. "
                + "Use only the listed course topics, include retrieval practice and revision, and state that the learner must review the suggestion.";
        return query(tutor, studentId, courseId, "STUDY_PLAN", question);
    }
    private TutorExchange query(AiTutor tutor, String studentId, String courseId, String purpose, String question) throws IOException {
        Course course = courses.find(courseId);
        List<TutorExchange> prior = history.findAll(); // Validate storage before making a paid request.
        StringBuilder context = new StringBuilder("Selected course: " + course.getTitle() + " [" + course.getId() + "]\n");
        for (KnowledgePoint point : course.getKnowledgePoints()) {
            ProgressReport progress = study.progressFor(studentId, course.getId(), point.getId());
            String description = point.getDescription();
            if (description.length() > 600) description = description.substring(0, 600);
            context.append(point.getId()).append(": ").append(point.getTitle()).append(" - ").append(description)
                    .append("; attempts=").append(progress.attempts()).append("; correct=").append(progress.correct()).append('\n');
            if (context.length() > 9000) break;
        }
        var recent = prior.stream().filter(e -> e.courseId().equals(course.getId()) && e.purpose().equals("QUESTION")).toList();
        for (int i = Math.max(0, recent.size() - 2); i < recent.size(); i++) {
            TutorExchange exchange = recent.get(i);
            context.append("Previous learner question: ").append(exchange.question()).append('\n')
                    .append("Previous tutor answer: ").append(exchange.answer(), 0, Math.min(1200, exchange.answer().length())).append('\n');
        }
        context.append("Answer language: ").append(answerLanguage.nameForAi()).append('\n');
        String answer = tutor.answer(question, context.toString());
        if (answer == null || answer.isBlank()) throw new InvalidInputException("error.ai.empty");
        var exchange = new TutorExchange(UUID.randomUUID().toString(), tutor.providerName(), tutor.modelName(),
                course.getId(), purpose, question, answer, LocalDateTime.now());
        try { history.append(exchange); }
        catch (IOException ex) { throw new LocalizedIOException(ex, "error.history.save", answer, ex); }
        return exchange;
    }
    public List<TutorExchange> history() throws IOException { return history.findAll(); }

    /** Saves an answer produced elsewhere (for example the knowledge-base tutor) in the shared AI history. */
    public TutorExchange record(AiTutor tutor, String courseId, String purpose, String question, String answer) throws IOException {
        Course course = courses.find(courseId);
        var exchange = new TutorExchange(UUID.randomUUID().toString(), tutor.providerName(), tutor.modelName(),
                course.getId(), purpose, question, answer, LocalDateTime.now());
        try { history.append(exchange); }
        catch (IOException ex) { throw new LocalizedIOException(ex, "error.history.save", answer, ex); }
        return exchange;
    }
}
