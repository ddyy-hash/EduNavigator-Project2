package edu.navigator.quiz;

import edu.navigator.i18n.InvalidInputException;
import edu.navigator.model.Course;
import edu.navigator.model.KnowledgePoint;
import edu.navigator.service.CourseService;
import edu.navigator.service.StudyService;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

/** Adaptive practice: next question, grading, recording the attempt, and the teacher's question bank. */
public final class PracticeService {
    private final QuestionRepository questions;
    private final QuestionSelector selector;
    private final StudyService study;
    private final CourseService courses;
    private final MasteryModel mastery;

    public PracticeService(QuestionRepository questions, QuestionSelector selector, StudyService study,
                           CourseService courses, MasteryModel mastery) {
        this.questions = questions;
        this.selector = selector;
        this.study = study;
        this.courses = courses;
        this.mastery = mastery;
    }

    public Optional<Question> next(String studentId, String courseId) throws IOException {
        return selector.next(studentId, courseId);
    }

    /** Grades the answer; a counted result is recorded as a practice attempt for the learner. */
    public GradeResult submit(String studentId, String questionId, String answer) throws IOException {
        Question question = find(questionId);
        GradeResult result = question.grade(answer);
        if (result.counted()) study.recordAttempt(studentId, question.courseId(), question.knowledgePointId(), result.correct());
        return result;
    }

    public Question find(String questionId) throws IOException {
        if (questionId == null) throw new InvalidInputException("quiz.questionNotFound", "");
        return questions.findAll().stream().filter(r -> r.id().equals(questionId.strip())).findFirst()
                .map(QuestionFactory::create)
                .orElseThrow(() -> new InvalidInputException("quiz.questionNotFound", questionId));
    }

    public List<Question> bank(String courseId) throws IOException {
        String id = courses.find(courseId).getId();
        return questions.findAll().stream().filter(r -> r.courseId().equals(id)).map(QuestionFactory::create).toList();
    }

    /** Teacher action: validates the question against the course before saving it. */
    public Question addQuestion(QuestionRecord draft) throws IOException {
        Course course = courses.find(draft.courseId());
        KnowledgePoint point = courses.findPoint(course.getId(), draft.knowledgePointId());
        QuestionRecord record = new QuestionRecord(draft.id() == null || draft.id().isBlank() ? "q-" + UUID.randomUUID().toString().substring(0, 8) : draft.id(),
                course.getId(), point.getId(), draft.type(), draft.prompt(), draft.difficulty(), draft.explanation(),
                draft.options(), draft.correctIndex(), draft.trueAnswer(), draft.keywords(), draft.source());
        Question question = QuestionFactory.create(record);
        if (questions.findAll().stream().anyMatch(r -> r.id().equals(record.id()))) throw new InvalidInputException("quiz.duplicateId", record.id());
        questions.save(QuestionFactory.toRecord(question, record.source()));
        return question;
    }

    /** Teacher action: replaces an existing question, keeping its id so practice history stays attached to it. */
    public Question updateQuestion(QuestionRecord draft) throws IOException {
        if (draft == null || draft.id() == null || draft.id().isBlank()) {
            throw new InvalidInputException("quiz.questionNotFound", "");
        }
        Course course = courses.find(draft.courseId());
        KnowledgePoint point = courses.findPoint(course.getId(), draft.knowledgePointId());
        String id = draft.id().strip();
        if (questions.findAll().stream().noneMatch(r -> r.id().equals(id))) {
            throw new InvalidInputException("quiz.questionNotFound", id);
        }
        QuestionRecord record = new QuestionRecord(id, course.getId(), point.getId(), draft.type(), draft.prompt(),
                draft.difficulty(), draft.explanation(), draft.options(), draft.correctIndex(), draft.trueAnswer(),
                draft.keywords(), draft.source());
        Question question = QuestionFactory.create(record);
        questions.save(QuestionFactory.toRecord(question, record.source()));
        return question;
    }

    /** Mastery (0-100) per knowledge point of the course for one learner, in course order. */
    public Map<String, Double> masteryByPoint(String studentId, String courseId) throws IOException {
        Course course = courses.find(courseId);
        Map<String, Double> result = new LinkedHashMap<>();
        for (KnowledgePoint point : course.getKnowledgePoints()) {
            result.put(point.getId(), mastery.mastery(study.attempts(studentId, course.getId(), point.getId())));
        }
        return result;
    }

    /** Demonstration content: loads the bundled question bank when no question exists yet. */
    public boolean seedSampleQuestions() throws IOException {
        if (!questions.findAll().isEmpty()) return false;
        try (InputStream input = PracticeService.class.getResourceAsStream("/sample-questions.json")) {
            if (input == null) return false;
            List<QuestionRecord> seed = new Gson().fromJson(new InputStreamReader(input, StandardCharsets.UTF_8),
                    new TypeToken<List<QuestionRecord>>() { }.getType());
            List<QuestionRecord> valid = new ArrayList<>();
            for (QuestionRecord record : seed) {
                if (courses.listCourses().stream().noneMatch(c -> c.getId().equals(record.courseId()))) continue;
                QuestionFactory.create(record);
                valid.add(record);
            }
            questions.saveAll(valid);
            return !valid.isEmpty();
        }
    }
}
