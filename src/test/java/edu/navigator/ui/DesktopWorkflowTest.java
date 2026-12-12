package edu.navigator.ui;

import com.sun.net.httpserver.HttpServer;
import edu.navigator.auth.AuthService;
import edu.navigator.auth.Permission;
import edu.navigator.auth.Role;
import edu.navigator.i18n.InvalidInputException;
import edu.navigator.quiz.MultipleChoiceQuestion;
import edu.navigator.quiz.Difficulty;
import edu.navigator.quiz.QuestionRecord;
import edu.navigator.quiz.QuestionType;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;
import java.util.List;
import java.util.Set;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class DesktopWorkflowTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();

    @Test public void citedTutorAnswerUsesCoursePassagesAndPersistsAcrossRestart() throws Exception {
        var data = temporary.getRoot().toPath();
        var requestBody = new java.util.concurrent.atomic.AtomicReference<String>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        String question = "What is dependency inversion?";
        String reply = "Depend on abstractions [1].";
        server.createContext("/chat/completions", exchange -> {
            try (exchange) {
                requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                byte[] response = ("{\"choices\":[{\"message\":{\"content\":\"" + reply + "\"}}]}")
                        .getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, response.length);
                exchange.getResponseBody().write(response);
            }
        });
        server.start();
        try {
            var config = Map.of("DEEPSEEK_API_KEY", "local-test-key", "DEEPSEEK_MODEL", "fixture",
                    "DEEPSEEK_BASE_URL", "http://127.0.0.1:" + server.getAddress().getPort());
            try (DesktopServices desktop = DesktopServices.open(data, config)) {
                var tutor = desktop.app().providerConfig().create("deepseek");
                var answer = desktop.askTutor(tutor, "COMP603", question);
                assertEquals(reply, answer.answer());
                assertFalse(answer.sources().isEmpty());
                assertTrue(requestBody.get().contains(answer.sources().get(0).chunk().label()));
            }
        } finally {
            server.stop(0);
        }
        try (DesktopServices desktop = DesktopServices.open(data, Map.of())) {
            var history = desktop.app().tutor().history();
            assertEquals(1, history.size());
            assertEquals("RAG", history.get(0).purpose());
            assertEquals(question, history.get(0).question());
            assertEquals(reply, history.get(0).answer());
        }
    }

    @Test public void authoredQuestionWithDefaultDifficultyRemainsUsableAfterRestart() throws Exception {
        var data = temporary.getRoot().toPath();
        String id;
        try (DesktopServices desktop = DesktopServices.open(data, Map.of())) {
            var question = desktop.app().practice().addQuestion(new QuestionRecord(null, "COMP603", "OOP",
                    QuestionType.SHORT_ANSWER, "Explain encapsulation.", null, "", List.of(),
                    null, null, List.of("state", "methods"), "teacher"));
            id = question.id();
        }
        try (DesktopServices desktop = DesktopServices.open(data, Map.of())) {
            var question = desktop.app().practice().find(id);
            assertEquals(Difficulty.MEDIUM, question.difficulty());
            assertTrue(question.grade("Hide state behind methods.").correct());
        }
    }

    @Test public void attemptsPersistAcrossRestartAndStayWithTheLearner() throws Exception {
        var data = temporary.getRoot().toPath();
        String learnerId;
        try (DesktopServices desktop = DesktopServices.open(data, Map.of())) {
            var services = desktop.app();
            learnerId = services.auth().login("student", AuthService.DEMO_PASSWORD).getId();
            services.practice().submit(learnerId, "q-oop-1", "1");
        }
        try (DesktopServices desktop = DesktopServices.open(data, Map.of())) {
            var services = desktop.app();
            assertEquals(learnerId, services.auth().login("student", AuthService.DEMO_PASSWORD).getId());
            assertEquals(1, services.study().history(learnerId).size());
            String other = services.auth().login("teacher", AuthService.DEMO_PASSWORD).getId();
            assertTrue(services.study().history(other).isEmpty());
        }
    }

    @Test public void invalidPracticeInputDoesNotCreateAttempt() throws Exception {
        try (DesktopServices desktop = DesktopServices.open(temporary.getRoot().toPath(), Map.of())) {
            var services = desktop.app();
            var learner = services.auth().login("student", AuthService.DEMO_PASSWORD);
            var question = services.practice().bank("COMP603").stream()
                    .filter(MultipleChoiceQuestion.class::isInstance).findFirst().orElseThrow();
            assertFalse(services.practice().submit(learner.getId(), question.id(), "99").counted());
            assertTrue(services.study().history(learner.getId()).isEmpty());
        }
    }

    @Test public void learnersCannotAccessTeacherActions() throws Exception {
        try (DesktopServices desktop = DesktopServices.open(temporary.getRoot().toPath(), Map.of())) {
            var auth = desktop.app().auth();
            var learner = auth.register("new_student", "New Student", "eight-chars", Role.STUDENT);
            assertThrows(InvalidInputException.class, () -> auth.requires(learner, Permission.MANAGE_COURSES));
        }
    }

    @Test public void reversePrerequisiteIsRejectedWithoutChangingStoredGraph() throws Exception {
        try (DesktopServices desktop = DesktopServices.open(temporary.getRoot().toPath(), Map.of())) {
            var graph = desktop.app().graph();
            var before = graph.prerequisites("COMP603");
            assertThrows(InvalidInputException.class, () -> graph.addPrerequisite("COMP603", "SOLID", "OOP"));
            assertEquals(before, graph.prerequisites("COMP603"));
        }
    }

    @Test public void planAcceptsMinimumDailyMinutesAndRejectsFour() throws Exception {
        try (DesktopServices desktop = DesktopServices.open(temporary.getRoot().toPath(), Map.of())) {
            var plans = desktop.app().plans();
            var tomorrow = LocalDate.now().plusDays(1);
            assertThrows(InvalidInputException.class, () -> plans.create("COMP603", Set.of("OOP"), tomorrow, 4));
            assertEquals(5, plans.create("COMP603", Set.of("OOP"), tomorrow, 5).minutesPerDay());
        }
    }

    @Test public void editedQuestionReplacesStoredRecordAndSurvivesRestart() throws Exception {
        var data = temporary.getRoot().toPath();
        String id;
        try (DesktopServices desktop = DesktopServices.open(data, Map.of())) {
            var practice = desktop.app().practice();
            id = practice.addQuestion(new QuestionRecord(null, "COMP603", "OOP", QuestionType.TRUE_FALSE,
                    "A class is a blueprint.", Difficulty.EASY, "", List.of(), null, true, List.of(), "teacher")).id();
            practice.updateQuestion(new QuestionRecord(id, "COMP603", "OOP", QuestionType.TRUE_FALSE,
                    "An object is an instance of a class.", Difficulty.MEDIUM, "Updated", List.of(), null, true,
                    List.of(), "teacher"));
        }
        try (DesktopServices desktop = DesktopServices.open(data, Map.of())) {
            var practice = desktop.app().practice();
            assertEquals("An object is an instance of a class.", practice.find(id).prompt());
            assertEquals(Difficulty.MEDIUM, practice.find(id).difficulty());
            assertEquals(1, practice.bank("COMP603").stream().filter(question -> question.id().equals(id)).count());
        }
    }

    @Test public void deletedSampleMaterialsStayDeletedAfterRestart() throws Exception {
        var data = temporary.getRoot().toPath();
        try (DesktopServices desktop = DesktopServices.open(data, Map.of())) {
            var materials = desktop.app().knowledgeBase();
            var initial = materials.documents("COMP603");
            assertFalse(initial.isEmpty());
            for (var document : initial) desktop.deleteMaterial(document.id());
        }
        try (DesktopServices desktop = DesktopServices.open(data, Map.of())) {
            assertTrue(desktop.app().knowledgeBase().documents("COMP603").isEmpty());
        }
    }
}

