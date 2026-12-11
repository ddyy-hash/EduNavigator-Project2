package edu.navigator;

import edu.navigator.repository.FilePracticeRepository;
import edu.navigator.repository.FileCourseRepository;
import edu.navigator.service.CourseService;
import edu.navigator.model.KnowledgePoint;
import edu.navigator.service.StudyService;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import static org.junit.jupiter.api.Assertions.assertEquals;

class StudyServiceTest {
    @Test void calculatesAccuracyFromPersistedAttempts() throws Exception {
        var repo = new FilePracticeRepository(Files.createTempDirectory("edunavigator").resolve("practice.data"));
        var courses = new CourseService(new FileCourseRepository(Files.createTempDirectory("courses").resolve("courses.json")));
        courses.createCourse("JAVA", "Java");
        courses.addKnowledgePoint("JAVA", new KnowledgePoint("OOP", "Encapsulation", ""));
        var service = new StudyService(repo, courses);
        service.recordAttempt("JAVA", "OOP", true);
        service.recordAttempt("JAVA", "OOP", false);
        assertEquals(2, service.progress().attempts());
        assertEquals(50.0, service.progress().accuracy());
    }
}
