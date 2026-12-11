package edu.navigator;

import edu.navigator.model.Course;
import edu.navigator.model.KnowledgePoint;
import edu.navigator.repository.FileCourseRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import static org.junit.jupiter.api.Assertions.*;

class PersistenceTest {
    @TempDir Path directory;

    @Test void preservesEmptyCourseAcrossRepositoryRestart() throws Exception {
        Path path = directory.resolve("courses.json");
        new FileCourseRepository(path).save(new Course("COMP603", "程序设计"));
        assertEquals("程序设计", new FileCourseRepository(path).findAll().get(0).getTitle());
    }

    @Test void preservesUnicodeDelimitersAndLiteralBackslashes() throws Exception {
        Path path = directory.resolve("courses.json");
        Course course = new Course("C|1", "课程|Java");
        course.addKnowledgePoint(new KnowledgePoint("K1", "封装", "literal \\n and \\p, quote \" and newline\nnext"));
        new FileCourseRepository(path).save(course);
        assertEquals(course.getKnowledgePoints().get(0).getDescription(), new FileCourseRepository(path).findAll().get(0).getKnowledgePoints().get(0).getDescription());
    }

    @Test void reportsCorruptionAndDoesNotOverwriteExistingData() throws Exception {
        Path path = directory.resolve("courses.json");
        Files.writeString(path, "{broken json");
        var repository = new FileCourseRepository(path);
        assertThrows(IOException.class, repository::findAll);
        assertThrows(IOException.class, () -> repository.save(new Course("C1", "Java")));
        assertEquals("{broken json", Files.readString(path));
    }
}
