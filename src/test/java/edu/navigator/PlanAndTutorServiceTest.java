package edu.navigator;

import edu.navigator.model.*;
import edu.navigator.repository.*;
import edu.navigator.service.*;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class PlanAndTutorServiceTest {
    private CourseService courses() throws Exception {
        var service = new CourseService(new FileCourseRepository(Files.createTempDirectory("courses").resolve("courses.json")));
        service.createCourse("JAVA", "Java");
        service.addKnowledgePoint("JAVA", new KnowledgePoint("OOP", "Encapsulation", "Protect object state"));
        service.addKnowledgePoint("JAVA", new KnowledgePoint("IO", "File I/O", "Persist UTF-8 data"));
        return service;
    }

    @Test void createsOnlyValidatedCourseScopedPlansAndCanCompleteThem() throws Exception {
        CourseService courses = courses();
        var plans = new PlanService(new FilePlanRepository(Files.createTempDirectory("plans").resolve("plans.json")), courses);
        var plan = plans.create("JAVA", java.util.Set.of("OOP", "IO"), LocalDate.now().plusDays(7), 30);
        assertFalse(plans.listPlans().get(0).completed());
        plans.complete(plan.id());
        assertTrue(plans.listPlans().get(0).completed());
        assertThrows(IllegalArgumentException.class, () -> plans.create("JAVA", java.util.Set.of("MISSING"), LocalDate.now().plusDays(7), 30));
        assertThrows(IllegalArgumentException.class, () -> plans.create("JAVA", java.util.Set.of("OOP"), LocalDate.now().minusDays(1), 30));
    }

    @Test void buildsProgressContextAndPersistsOnlySuccessfulAnswers() throws Exception {
        CourseService courses = courses();
        var practice = new StudyService(new FilePracticeRepository(Files.createTempDirectory("practice").resolve("practice.json")), courses);
        practice.recordAttempt("JAVA", "OOP", false);
        var history = new FileHistoryRepository(Files.createTempDirectory("history").resolve("history.json"));
        var tutor = new TutorService(courses, practice, history);
        AiTutor fake = new AiTutor() {
            public String answer(String question, String context) { assertTrue(context.contains("attempts=1")); assertTrue(context.contains("correct=0")); return "Review encapsulation with a small example."; }
            public String providerName() { return "test"; }
            public String modelName() { return "test-model"; }
        };
        TutorExchange exchange = tutor.ask(fake, "JAVA", "How should I review OOP?");
        assertEquals("test-model", exchange.model());
        assertEquals(1, tutor.history().size());
    }

    @Test void planContextUsesOnlyTheSignedInStudentsAttempts() throws Exception {
        CourseService courses = courses();
        var practice = new StudyService(new FilePracticeRepository(Files.createTempDirectory("practice").resolve("practice.json")), courses);
        practice.recordAttempt("alice", "JAVA", "OOP", true);
        practice.recordAttempt("alice", "JAVA", "OOP", true);
        practice.recordAttempt("bob", "JAVA", "OOP", false);
        var history = new FileHistoryRepository(Files.createTempDirectory("history").resolve("history.json"));
        var tutor = new TutorService(courses, practice, history);
        StringBuilder seen = new StringBuilder();
        AiTutor fake = new AiTutor() {
            public String answer(String question, String context) { seen.append(context); return "Day 1: review OOP."; }
            public String providerName() { return "test"; }
            public String modelName() { return "test-model"; }
        };
        TutorExchange exchange = tutor.suggestPlan(fake, "alice", "JAVA", LocalDate.now().plusDays(3), 30);
        assertEquals("STUDY_PLAN", exchange.purpose());
        assertTrue(seen.toString().contains("OOP: Encapsulation - Protect object state; attempts=2; correct=2"));
        assertThrows(IllegalArgumentException.class, () -> tutor.suggestPlan(fake, "alice", "JAVA", LocalDate.now().plusDays(3), 2));
    }

    @Test void explainsOneGradedAnswerAndRecordsFeedbackPurpose() throws Exception {
        CourseService courses = courses();
        var practice = new StudyService(new FilePracticeRepository(Files.createTempDirectory("practice").resolve("practice.json")), courses);
        var history = new FileHistoryRepository(Files.createTempDirectory("history").resolve("history.json"));
        var tutor = new TutorService(courses, practice, history);
        StringBuilder asked = new StringBuilder();
        AiTutor fake = new AiTutor() {
            public String answer(String question, String context) {
                assertTrue(context.contains("OOP: Encapsulation"));
                asked.append(question);
                return "Encapsulation keeps state private; review access modifiers.";
            }
            public String providerName() { return "test"; }
            public String modelName() { return "test-model"; }
        };
        TutorExchange exchange = tutor.explainAnswer(fake, "alice", "JAVA", "What protects object state?", "9", false);
        assertEquals("ANSWER_FEEDBACK", exchange.purpose());
        assertTrue(asked.toString().contains("What protects object state?"));
        assertTrue(asked.toString().contains("\"9\""));
        assertTrue(asked.toString().contains("incorrect"));
        assertTrue(asked.toString().contains("Do not change the grade"));
        assertEquals(1, tutor.history().size());
        assertThrows(IllegalArgumentException.class,
                () -> tutor.explainAnswer(fake, "alice", "JAVA", "What protects object state?", " ", false));
    }

    @Test void rejectsBlankTutorAnswerBeforeWritingHistory() throws Exception {
        CourseService courses = courses();
        var practice = new StudyService(new FilePracticeRepository(Files.createTempDirectory("practice").resolve("practice.json")), courses);
        var history = new FileHistoryRepository(Files.createTempDirectory("history").resolve("history.json"));
        var tutor = new TutorService(courses, practice, history);
        AiTutor blank = new AiTutor() {
            public String answer(String question, String context) { return " "; }
            public String providerName() { return "test"; }
            public String modelName() { return "test-model"; }
        };
        assertThrows(IllegalArgumentException.class, () -> tutor.ask(blank, "JAVA", "Explain OOP"));
        assertTrue(tutor.history().isEmpty());
    }
}
