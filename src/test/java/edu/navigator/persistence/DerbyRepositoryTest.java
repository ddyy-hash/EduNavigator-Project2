package edu.navigator.persistence;

import edu.navigator.auth.Role;
import edu.navigator.auth.UserRecord;
import edu.navigator.graph.Prerequisite;
import edu.navigator.model.Course;
import edu.navigator.model.KnowledgePoint;
import edu.navigator.model.PracticeRecord;
import edu.navigator.model.StudyPlan;
import edu.navigator.quiz.Difficulty;
import edu.navigator.quiz.QuestionRecord;
import edu.navigator.quiz.QuestionType;
import edu.navigator.rag.Chunk;
import edu.navigator.rag.Document;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class DerbyRepositoryTest {
    @Rule public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test public void courseRepositoryRoundTripsKnowledgePoints() throws Exception {
        withDatabase(database -> {
            Course course = new Course("COMP603", "Software Construction");
            course.addKnowledgePoint(new KnowledgePoint("OOP", "Object-oriented design", "Classes and objects"));
            database.courses().save(course);
            Course restored = database.courses().findAll().get(0);
            assertEquals("COMP603", restored.getId());
            assertEquals("OOP", restored.getKnowledgePoints().get(0).getId());
            assertEquals("Classes and objects", restored.getKnowledgePoints().get(0).getDescription());
        });
    }

    @Test public void failedPointInsertRollsBackCourseAndOriginalPoints() throws Exception {
        withDatabase(database -> {
            Course original = new Course("COMP603", "Original title");
            original.addKnowledgePoint(new KnowledgePoint("OOP", "Object-oriented design", ""));
            database.courses().save(original);

            Course replacement = new Course("COMP603", "Uncommitted title");
            replacement.addKnowledgePoint(new KnowledgePoint("X".repeat(101), "Oversized ID", ""));
            assertThrows(IOException.class, () -> database.courses().save(replacement));

            Course restored = database.courses().findAll().get(0);
            assertEquals("Original title", restored.getTitle());
            assertEquals(List.of("OOP"), restored.getKnowledgePoints().stream().map(KnowledgePoint::getId).toList());
        });
    }

    @Test public void userRepositoryPersistsAccountRecords() throws Exception {
        withDatabase(database -> {
            UserRecord account = new UserRecord("user-1", "student", "Student", Role.STUDENT, "hash", "salt");
            database.users().save(account);
            assertEquals(List.of(account), database.users().findAll());
        });
    }

    @Test public void practiceRepositoryAppendsAttemptsInOrder() throws Exception {
        withDatabase(database -> {
            LocalDateTime first = LocalDateTime.of(2026, 12, 1, 9, 0);
            LocalDateTime second = first.plusMinutes(5);
            database.practice().append(new PracticeRecord("COMP603", "OOP", false, first, "student"));
            database.practice().append(new PracticeRecord("COMP603", "OOP", true, second, "student"));
            List<PracticeRecord> records = database.practice().findAll();
            assertEquals(2, records.size());
            assertEquals(first, records.get(0).attemptedAt());
            assertTrue(records.get(1).correct());
        });
    }

    @Test public void planRepositoryRoundTripsSelectedKnowledgePoints() throws Exception {
        withDatabase(database -> {
            StudyPlan plan = new StudyPlan("plan-1", "COMP603", Set.of("OOP", "SOLID"),
                    LocalDate.of(2027, 1, 20), 30, false);
            database.plans().save(plan);
            assertEquals(plan, database.plans().findAll().get(0));
        });
    }

    @Test public void questionRepositoryUpdatesExistingQuestion() throws Exception {
        withDatabase(database -> {
            QuestionRecord original = new QuestionRecord("q1", "COMP603", "OOP", QuestionType.TRUE_FALSE,
                    "A class defines an object", Difficulty.EASY, "Explanation", List.of(), null, true, List.of(), "bank");
            database.questions().save(original);
            QuestionRecord updated = new QuestionRecord("q1", "COMP603", "OOP", QuestionType.TRUE_FALSE,
                    "An object is an instance of a class", Difficulty.MEDIUM, "Updated", List.of(), null, true, List.of(), "bank");
            database.questions().save(updated);
            assertEquals(List.of(updated), database.questions().findAll());
        });
    }

    @Test public void prerequisiteRepositoryReplacesLinks() throws Exception {
        withDatabase(database -> {
            Prerequisite link = new Prerequisite("COMP603", "OOP", "SOLID");
            database.prerequisites().saveAll(List.of(link));
            assertEquals(List.of(link), database.prerequisites().findAll());
            database.prerequisites().saveAll(List.of());
            assertTrue(database.prerequisites().findAll().isEmpty());
        });
    }

    @Test public void knowledgeBaseRepositoriesRoundTripDocumentsAndChunks() throws Exception {
        withDatabase(database -> {
            LocalDateTime imported = LocalDateTime.of(2026, 12, 5, 10, 0);
            Document document = new Document("doc-1", "COMP603", "Notes", "notes.md", 1, imported);
            Chunk chunk = new Chunk("chunk-1", "COMP603", "doc-1", "notes.md", 0, "SOLID principles");
            database.documents().save(document);
            database.chunks().addAll(List.of(chunk));
            assertEquals(List.of(document), database.documents().findAll());
            assertEquals(List.of(chunk), database.chunks().findAll());
            database.documents().delete(document.id());
            database.chunks().deleteByDocument(document.id());
            assertTrue(database.documents().findAll().isEmpty());
            assertTrue(database.chunks().findAll().isEmpty());
        });
    }

    @FunctionalInterface private interface DatabaseCheck { void accept(RepositorySet repositories) throws Exception; }

    private void withDatabase(DatabaseCheck work) throws Exception {
        try (DatabaseManager manager = new DatabaseManager(temporaryFolder.newFolder().toPath())) {
            work.accept(manager.repositories());
        }
    }
}
