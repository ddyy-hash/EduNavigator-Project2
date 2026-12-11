package edu.navigator.ui;

import com.sun.net.httpserver.HttpServer;
import edu.navigator.service.CredentialVault;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

/** Drives the real CUI with scripted keyboard input; the AI provider is a local HTTP server. */
class MainFlowTest {
    @TempDir Path data;
    private static final String STUDENT = "\n\n\n";           // Enter three times: demo student account
    private static final String TEACHER = "1\nteacher\nGroup18-Demo\n";
    private static final String DEMO_AI = "\n\n\n";            // Enter three times: demo AI key
    private static final String OFFLINE = "4\n";

    private String run(String input, Map<String, String> env, CredentialVault vault) throws Exception {
        var out = new ByteArrayOutputStream();
        var io = new ConsoleIO(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)), new PrintStream(out, true, StandardCharsets.UTF_8));
        new Main(data, io, env, vault).run();
        return out.toString(StandardCharsets.UTF_8);
    }

    private String runOffline(String input) throws Exception { return run(input, Map.of(), new CredentialVault(new Properties())); }

    private static CredentialVault demoVault() throws Exception {
        return new CredentialVault(CredentialVault.seal("marker", "deepseek", Main.DEMO_PASSWORD, "sealed-test-key"));
    }

    private HttpServer fakeProvider(int status, String content, List<String> requests) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/chat/completions", exchange -> {
            requests.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String json = "{\"choices\":[{\"message\":{\"content\":" + com.google.gson.JsonParser.parseString("\"" + content.replace("\"", "\\\"") + "\"") + "}}]}";
            byte[] body = (status == 200 ? json : "{}").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        return server;
    }

    private static Map<String, String> envFor(HttpServer server) {
        return Map.of("DEEPSEEK_BASE_URL", "http://127.0.0.1:" + server.getAddress().getPort());
    }

    @Test void studentAsksTheTutorAndTheAnswerCitesCourseMaterials() throws Exception {
        var requests = new CopyOnWriteArrayList<String>();
        HttpServer server = fakeProvider(200, "Depend on abstractions [1].", requests);
        try {
            String output = run(STUDENT + DEMO_AI + "6\nCOMP603\nWhat is the dependency inversion principle?\n8\n0\n", envFor(server), demoVault());
            assertTrue(output.contains("Welcome, Demo Student (student)"), output);
            assertTrue(output.contains("Connected with demo key 'marker'"), output);
            assertTrue(output.contains("Depend on abstractions [1]."), output);
            assertTrue(output.contains("[1] comp603-solid-notes.md#"), output);
            assertTrue(requests.get(requests.size() - 1).contains("Dependency Inversion Principle"), "the retrieved passage is sent to the model");
            assertFalse(output.contains("sealed-test-key"), "the key must never be printed");
            assertTrue(Files.readString(data.resolve("ai_history.json")).contains("RAG_QUESTION"));
            assertFalse(output.contains("Teaching tools"), "students do not see teacher tools");
        } finally { server.stop(0); }
    }

    @Test void wrongPasswordsAndFailedAiConnectionNeverCrash() throws Exception {
        var requests = new CopyOnWriteArrayList<String>();
        HttpServer server = fakeProvider(401, "", requests);
        try {
            String output = run("1\nstudent\nwrong\n" + STUDENT + "1\nmarker\nwrong\n" + DEMO_AI + OFFLINE + "6\nCOMP603\n1\n0\n",
                    envFor(server), demoVault());
            assertTrue(output.contains("Unable to sign in: Unknown username or wrong password."), output);
            assertTrue(output.contains("AI connection failed: Unknown key account or wrong password."), output);
            assertTrue(output.contains("Connection check failed"), output);
            assertTrue(output.contains("The AI tutor is not connected"), output);
            assertTrue(output.endsWith("Goodbye." + System.lineSeparator()), output);
        } finally { server.stop(0); }
    }

    @Test void adaptivePracticeGradesRecordsAndUpdatesMastery() throws Exception {
        String output = runOffline(STUDENT + OFFLINE + "2\nCOMP603\nz\nn\n3\n0\n");
        assertTrue(output.contains("Adaptive practice for Program Design and Construction"), output);
        assertTrue(output.contains("Answer with a letter") || output.contains("Answer t (true)") || output.contains("Not yet."), output);
        String second = runOffline(STUDENT + OFFLINE + "2\nCOMP603\nA\nn\n3\n0\n");
        assertTrue(second.contains("Mastery of"), second);
        assertTrue(second.contains("mastery"), second);
    }

    @Test void learningPathShowsStatusesFromTheKnowledgeGraph() throws Exception {
        String output = runOffline(STUDENT + OFFLINE + "4\nCOMP603\n0\n");
        assertTrue(output.contains("[NEXT] OOP"), output);
        assertTrue(output.contains("[LOCKED] SOLID"), output);
        assertTrue(output.contains("(waiting for OOP)"), output);
    }

    @Test void teacherImportsAMaterialEditsTheGraphAndSeesTheClass() throws Exception {
        Path notes = data.resolve("week5.md");
        Files.createDirectories(data);
        Files.writeString(notes, "Week 5 covers the Observer pattern and event listeners.");
        runOffline(STUDENT + OFFLINE + "2\nCOMP603\nA\nn\n0\n");
        String output = runOffline(TEACHER + OFFLINE + "11\nCOMP603\n" + notes + "\n9\nCOMP603\nobserver pattern\n"
                + "15\nCOMP603\n1\nSOLID\nOOP\n15\nCOMP603\n1\nIO\nSOLID\n18\nCOMP603\n0\n");
        assertTrue(output.contains("Welcome, Demo Teacher (teacher)"), output);
        assertTrue(output.contains("Imported week5.md: 1 passages indexed."), output);
        assertTrue(output.contains("week5.md#1"), output);
        assertTrue(output.contains("would create a cycle"), output);
        assertTrue(output.contains("Added: IO before SOLID."), output);
        assertTrue(output.contains("Class overview for Program Design and Construction (1 learners)"), output);
        assertTrue(output.contains("Demo Student: average mastery"), output);
    }

    @Test void studentsCannotUseTeacherCommands() throws Exception {
        String output = runOffline(STUDENT + OFFLINE + "11\n18\n0\n");
        assertEquals(2, output.split("Please choose one of the listed options.", -1).length - 1, output);
    }

    @Test void registeringAnAccountSignsItIn() throws Exception {
        String output = runOffline("2\nnew_user\nNew Learner\nshort\n1\n2\nnew_user\nNew Learner\nlongenough1\n1\n" + OFFLINE + "0\n");
        assertTrue(output.contains("Password must be at least 8 characters."), output);
        assertTrue(output.contains("Account new_user created and signed in."), output);
        assertTrue(output.contains("New Learner (student)"), output);
    }

    @Test void switchesToChineseRemembersItAndAsksTheTutorToAnswerInChinese() throws Exception {
        var requests = new CopyOnWriteArrayList<String>();
        HttpServer server = fakeProvider(200, "依赖倒置：依赖抽象 [1]。", requests);
        try {
            String output = run("/lang\n2\n" + STUDENT + DEMO_AI + "1\n6\nCOMP603\n什么是依赖倒置？\n0\n", envFor(server), demoVault());
            assertTrue(output.contains("语言已切换为中文。"), output);
            assertTrue(output.contains("=== 连接 AI 导师 ==="), output);
            assertTrue(output.contains("COMP603 - 程序设计与构建"), output);
            assertTrue(output.contains("OOP：封装与抽象"), output);
            assertTrue(output.contains("依赖倒置：依赖抽象 [1]。"), output);
            assertTrue(output.contains("再见。"), output);
            assertTrue(requests.get(requests.size() - 1).contains("Answer language: Simplified Chinese"));
            assertTrue(Files.readString(data.resolve("settings.properties")).contains("language=zh"));

            String restarted = runOffline(STUDENT + OFFLINE + "0\n");
            assertTrue(restarted.contains("课程与知识点"), "the saved language is used after restart");
        } finally { server.stop(0); }
    }

    @Test void invalidNumbersAndDatesGiveClearMessages() throws Exception {
        String output = runOffline(STUDENT + OFFLINE + "5\n1\nCOMP603\nOOP\n2026-13-40\n5\n1\nCOMP603\nOOP\n2999-01-01\nabc\n0\n");
        assertTrue(output.contains("Enter the date as YYYY-MM-DD"), output);
        assertTrue(output.contains("Enter a whole number, for example 30."), output);
    }

    @Test void dataPersistsAcrossRestartAndQuitWorksAtAnyPrompt() throws Exception {
        String first = runOffline(STUDENT + OFFLINE + "2\nCOMP603\nA\nmaybe\nn\n9\n/back\n/quit\n");
        assertTrue(first.contains("Enter y or n"), first);
        assertTrue(first.contains("Returned to main menu."), first);
        String second = runOffline(STUDENT + OFFLINE + "3\n0\n");
        assertTrue(second.contains("All courses: attempts=1"), second);
    }
}
