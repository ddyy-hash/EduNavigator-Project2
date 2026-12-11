package edu.navigator;

import edu.navigator.model.KnowledgePoint;
import edu.navigator.repository.FileCourseRepository;
import edu.navigator.service.CourseService;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class CourseServiceTest {
    @Test void savesAndLoadsCourseAndKnowledgePoint() throws Exception {
        Path dir = Files.createTempDirectory("edunavigator");
        CourseService service = new CourseService(new FileCourseRepository(dir.resolve("courses.data")));
        service.createCourse("CS", "Programming");
        service.addKnowledgePoint("CS", new KnowledgePoint("OOP", "Encapsulation", "Protect object state"));
        var loaded = service.listCourses();
        assertEquals(1, loaded.size());
        assertEquals("OOP", loaded.get(0).getKnowledgePoints().get(0).getId());
    }
    @Test void rejectsDuplicateCourseId() throws Exception {
        Path dir = Files.createTempDirectory("edunavigator");
        CourseService service = new CourseService(new FileCourseRepository(dir.resolve("courses.data")));
        service.createCourse("CS", "Programming");
        assertThrows(IllegalArgumentException.class, () -> service.createCourse("CS", "Other"));
    }
}
