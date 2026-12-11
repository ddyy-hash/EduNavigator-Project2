package edu.navigator.quiz;

import edu.navigator.i18n.InvalidInputException;
import edu.navigator.model.KnowledgePoint;
import edu.navigator.repository.FileCourseRepository;
import edu.navigator.repository.FilePracticeRepository;
import edu.navigator.service.AiTutor;
import edu.navigator.service.CourseService;
import edu.navigator.service.StudyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import static org.junit.jupiter.api.Assertions.*;

class PracticeServiceTest {
    @TempDir Path dir;
    private CourseService courses;
    private StudyService study;
    private FileQuestionRepository bank;
    private PracticeService practice;

    @BeforeEach void setUp() throws Exception {
        courses = new CourseService(new FileCourseRepository(dir.resolve("courses.json")));
        courses.createCourse("JAVA", "Java");
        courses.addKnowledgePoint("JAVA", new KnowledgePoint("OOP", "OOP", ""));
        courses.addKnowledgePoint("JAVA", new KnowledgePoint("IO", "File I/O", ""));
        study = new StudyService(new FilePracticeRepository(dir.resolve("practice.json")), courses);
        bank = new FileQuestionRepository(dir.resolve("questions.json"));
        var mastery = new RecencyWeightedMastery();
        practice = new PracticeService(bank, new AdaptiveSelector(bank, courses, study, mastery, new Random(1)), study, courses, mastery);
    }

    private QuestionRecord choice(String id, String point, Difficulty difficulty) {
        return new QuestionRecord(id, "JAVA", point, QuestionType.MULTIPLE_CHOICE, "Pick B", difficulty, "", List.of("x", "y"), 1, null, null, null);
    }

    @Test void submitGradesAndRecordsTheAttemptForThatLearner() throws Exception {
        practice.addQuestion(choice("q1", "OOP", Difficulty.EASY));
        assertTrue(practice.submit("amy", "q1", "b").correct());
        assertFalse(practice.submit("amy", "q1", "A").correct());
        assertEquals(2, study.progressFor("amy", "JAVA", "OOP").attempts());
        assertEquals(0, study.progressFor("ben", "JAVA", "OOP").attempts());
    }

    @Test void unusableAnswersAreNotRecorded() throws Exception {
        practice.addQuestion(choice("q1", "OOP", Difficulty.EASY));
        GradeResult result = practice.submit("amy", "q1", "Z");
        assertFalse(result.counted());
        assertEquals("quiz.answerChoice", result.feedbackKey());
        assertEquals(0, study.progressFor("amy", "JAVA", "OOP").attempts());
    }

    @Test void selectorStartsWithAnUnpractisedPointAtEasyLevel() throws Exception {
        practice.addQuestion(choice("oop-easy", "OOP", Difficulty.EASY));
        practice.addQuestion(choice("io-easy", "IO", Difficulty.EASY));
        practice.addQuestion(choice("io-hard", "IO", Difficulty.HARD));
        practice.submit("amy", "oop-easy", "B");
        Question next = practice.next("amy", "JAVA").orElseThrow();
        assertEquals("IO", next.knowledgePointId(), "IO has never been practised");
        assertEquals(Difficulty.EASY, next.difficulty());
    }

    @Test void selectorMovesToHarderQuestionsAsMasteryRises() throws Exception {
        practice.addQuestion(choice("io-easy", "IO", Difficulty.EASY));
        practice.addQuestion(choice("io-hard", "IO", Difficulty.HARD));
        for (int i = 0; i < 4; i++) practice.submit("amy", "io-easy", "B");
        assertEquals("io-hard", practice.next("amy", "JAVA").orElseThrow().id());
    }

    @Test void selectorAvoidsRepeatingTheQuestionJustAsked() throws Exception {
        practice.addQuestion(choice("a", "OOP", Difficulty.EASY));
        practice.addQuestion(choice("b", "OOP", Difficulty.EASY));
        String first = practice.next("amy", "JAVA").orElseThrow().id();
        String second = practice.next("amy", "JAVA").orElseThrow().id();
        assertNotEquals(first, second);
    }

    @Test void emptyBankGivesNoQuestion() throws Exception {
        assertTrue(practice.next("amy", "JAVA").isEmpty());
    }

    @Test void addQuestionValidatesCourseAndPoint() {
        var badPoint = new QuestionRecord("q", "JAVA", "NOPE", QuestionType.TRUE_FALSE, "?", Difficulty.EASY, "", null, null, true, null, null);
        assertEquals("error.point.notFound", assertThrows(InvalidInputException.class, () -> practice.addQuestion(badPoint)).key());
        var noAnswer = new QuestionRecord("q", "JAVA", "OOP", QuestionType.TRUE_FALSE, "?", Difficulty.EASY, "", null, null, null, null, null);
        assertEquals("quiz.trueAnswerRequired", assertThrows(InvalidInputException.class, () -> practice.addQuestion(noAnswer)).key());
    }

    @Test void masteryByPointUsesTheRecencyModel() throws Exception {
        practice.addQuestion(choice("q1", "OOP", Difficulty.EASY));
        practice.submit("amy", "q1", "A");
        practice.submit("amy", "q1", "B");
        var mastery = practice.masteryByPoint("amy", "JAVA");
        assertEquals(1 / 1.7 * 100, mastery.get("OOP"), 0.01);
        assertEquals(0, mastery.get("IO"));
    }

    @Test void generatorSavesAValidAiQuestion() throws Exception {
        AiTutor fake = new AiTutor() {
            public String answer(String question, String context) {
                assertTrue(context.contains("File I/O"));
                return "```json\n{\"prompt\":\"Which class reads lines?\",\"options\":[\"BufferedReader\",\"Math\"],\"answer\":0,\"explanation\":\"It buffers.\"}\n```";
            }
            public String providerName() { return "test"; }
            public String modelName() { return "test-model"; }
        };
        Question q = new QuestionGenerator(courses, bank).generate(fake, "JAVA", "IO", Difficulty.MEDIUM, QuestionType.MULTIPLE_CHOICE);
        assertInstanceOf(MultipleChoiceQuestion.class, q);
        assertEquals("ai:test-model", bank.findAll().get(0).source());
        assertTrue(practice.submit("amy", q.id(), "A").correct());
    }

    @Test void generatorRejectsInvalidReplies() {
        AiTutor fake = new AiTutor() {
            public String answer(String question, String context) { return "{\"prompt\":\"x\",\"options\":[\"only one\"],\"answer\":3}"; }
            public String providerName() { return "test"; }
            public String modelName() { return "test-model"; }
        };
        var error = assertThrows(InvalidInputException.class,
                () -> new QuestionGenerator(courses, bank).generate(fake, "JAVA", "IO", Difficulty.EASY, QuestionType.MULTIPLE_CHOICE));
        assertEquals("quiz.generateInvalid", error.key());
        assertEquals("quiz.generateInvalid", assertThrows(InvalidInputException.class,
                () -> QuestionGenerator.parse("no json here", "JAVA", "IO", Difficulty.EASY, QuestionType.TRUE_FALSE)).key());
    }

    @Test void bundledQuestionsSeedOnceAndAreAllValid() throws Exception {
        var full = new CourseService(new FileCourseRepository(dir.resolve("full.json")));
        full.createCourse("COMP603", "Program Design");
        for (String id : List.of("OOP", "SOLID", "COLLECTIONS", "IO")) full.addKnowledgePoint("COMP603", new KnowledgePoint(id, id, ""));
        var seedBank = new FileQuestionRepository(dir.resolve("seed.json"));
        var mastery = new RecencyWeightedMastery();
        var seeded = new PracticeService(seedBank, new AdaptiveSelector(seedBank, full, study, mastery, new Random(1)), study, full, mastery);
        assertTrue(seeded.seedSampleQuestions());
        assertFalse(seeded.seedSampleQuestions());
        assertEquals(10, seeded.bank("COMP603").size(), "DATABASE questions are skipped when that course does not exist");
    }
}
