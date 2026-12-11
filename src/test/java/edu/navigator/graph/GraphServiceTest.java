package edu.navigator.graph;

import edu.navigator.i18n.InvalidInputException;
import edu.navigator.model.KnowledgePoint;
import edu.navigator.repository.FileCourseRepository;
import edu.navigator.repository.FilePracticeRepository;
import edu.navigator.service.CourseService;
import edu.navigator.service.StudyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class GraphServiceTest {
    @TempDir Path dir;
    private CourseService courses;
    private StudyService study;

    @BeforeEach void setUp() throws Exception {
        courses = new CourseService(new FileCourseRepository(dir.resolve("courses.json")));
        courses.createCourse("COMP603", "Program Design");
        for (String id : List.of("OOP", "SOLID", "COLLECTIONS", "IO")) courses.addKnowledgePoint("COMP603", new KnowledgePoint(id, id + " title", ""));
        study = new StudyService(new FilePracticeRepository(dir.resolve("practice.json")), courses);
    }

    private GraphService service() { return new GraphService(courses, new FilePrerequisiteRepository(dir.resolve("prerequisites.json")), study); }

    private void practise(String point, int right, int wrong) throws Exception {
        for (int i = 0; i < right; i++) study.recordAttempt("amy", "COMP603", point, true);
        for (int i = 0; i < wrong; i++) study.recordAttempt("amy", "COMP603", point, false);
    }

    @Test void rejectsCyclesSelfLinksDuplicatesAndUnknownPoints() throws Exception {
        var graph = service();
        graph.addPrerequisite("COMP603", "OOP", "SOLID");
        graph.addPrerequisite("COMP603", "SOLID", "IO");
        assertEquals("graph.cycle", assertThrows(InvalidInputException.class, () -> graph.addPrerequisite("COMP603", "IO", "OOP")).key());
        assertEquals("graph.self", assertThrows(InvalidInputException.class, () -> graph.addPrerequisite("COMP603", "OOP", "oop")).key());
        assertEquals("graph.duplicate", assertThrows(InvalidInputException.class, () -> graph.addPrerequisite("COMP603", "OOP", "SOLID")).key());
        assertEquals("error.point.notFound", assertThrows(InvalidInputException.class, () -> graph.addPrerequisite("COMP603", "OOP", "NOPE")).key());
    }

    @Test void topologicalOrderPutsPrerequisitesFirstAndKeepsCourseOrderForTies() throws Exception {
        var graph = service();
        graph.addPrerequisite("COMP603", "COLLECTIONS", "OOP");
        graph.addPrerequisite("COMP603", "IO", "SOLID");
        assertEquals(List.of("COLLECTIONS", "OOP", "IO", "SOLID"), graph.graph("COMP603").topologicalOrder());
    }

    @Test void findsTransitivePrerequisitesAndShortestPath() throws Exception {
        var graph = service();
        graph.addPrerequisite("COMP603", "OOP", "COLLECTIONS");
        graph.addPrerequisite("COMP603", "COLLECTIONS", "IO");
        graph.addPrerequisite("COMP603", "OOP", "IO");
        KnowledgeGraph g = graph.graph("COMP603");
        assertEquals(java.util.Set.of("OOP", "COLLECTIONS"), g.prerequisitesOf("IO"));
        assertEquals(List.of("OOP", "IO"), g.path("OOP", "IO"));
        assertTrue(g.path("IO", "OOP").isEmpty());
        assertEquals(3, g.edgeCount());
    }

    @Test void learningPathMarksDoneWeakNextAndLocked() throws Exception {
        var graph = service();
        graph.addPrerequisite("COMP603", "OOP", "SOLID");
        graph.addPrerequisite("COMP603", "SOLID", "IO");
        practise("OOP", 3, 0);
        practise("COLLECTIONS", 0, 2);
        var path = graph.learningPath("amy", "COMP603");
        assertEquals(StepStatus.DONE, step(path, "OOP").status());
        assertEquals(StepStatus.NEXT, step(path, "SOLID").status());
        assertEquals(StepStatus.WEAK, step(path, "COLLECTIONS").status());
        assertEquals(StepStatus.LOCKED, step(path, "IO").status());
        assertEquals(List.of("SOLID"), step(path, "IO").waitingFor());
    }

    @Test void rootCausesListWeakPrerequisitesDeepestFirst() throws Exception {
        var graph = service();
        graph.addPrerequisite("COMP603", "OOP", "COLLECTIONS");
        graph.addPrerequisite("COMP603", "COLLECTIONS", "IO");
        practise("OOP", 0, 3);
        practise("COLLECTIONS", 4, 0);
        var causes = graph.rootCauses("amy", "COMP603", "IO");
        assertEquals(List.of("OOP"), causes.stream().map(PathStep::pointId).toList());
        assertEquals(StepStatus.WEAK, causes.get(0).status());
    }

    @Test void removingALinkUnlocksThePoint() throws Exception {
        var graph = service();
        graph.addPrerequisite("COMP603", "OOP", "SOLID");
        graph.removePrerequisite("COMP603", "oop", "solid");
        assertEquals(StepStatus.NEXT, step(graph.learningPath("amy", "COMP603"), "SOLID").status());
        assertEquals("graph.notFound", assertThrows(InvalidInputException.class, () -> graph.removePrerequisite("COMP603", "OOP", "SOLID")).key());
    }

    @Test void linksSurviveARestartAndSeedOnlyOnce() throws Exception {
        assertTrue(service().seedSamplePrerequisites());
        assertFalse(service().seedSamplePrerequisites());
        assertEquals(3, service().prerequisites("COMP603").size(), "DATABASE links are skipped when that course does not exist");
    }

    private static PathStep step(List<PathStep> path, String id) {
        return path.stream().filter(s -> s.pointId().equals(id)).findFirst().orElseThrow();
    }
}
