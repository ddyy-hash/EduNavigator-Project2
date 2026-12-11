package edu.navigator.graph;

import edu.navigator.i18n.InvalidInputException;
import edu.navigator.model.Course;
import edu.navigator.model.KnowledgePoint;
import edu.navigator.model.ProgressReport;
import edu.navigator.service.CourseService;
import edu.navigator.service.StudyService;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Prerequisite editing, personal learning paths and root-cause analysis of weak points. */
public final class GraphService {
    static final double MASTERED = 80;
    static final int MASTERED_ATTEMPTS = 3;
    static final double WEAK = 60;

    private final CourseService courses;
    private final PrerequisiteRepository links;
    private final StudyService study;

    public GraphService(CourseService courses, PrerequisiteRepository links, StudyService study) {
        this.courses = courses;
        this.links = links;
        this.study = study;
    }

    public void addPrerequisite(String courseId, String fromPointId, String toPointId) throws IOException {
        Course course = courses.find(courseId);
        String from = courses.findPoint(course.getId(), fromPointId).getId();
        String to = courses.findPoint(course.getId(), toPointId).getId();
        if (from.equals(to)) throw new InvalidInputException("graph.self", from);
        List<Prerequisite> all = new ArrayList<>(links.findAll());
        Prerequisite link = new Prerequisite(course.getId(), from, to);
        if (all.contains(link)) throw new InvalidInputException("graph.duplicate", from, to);
        if (graph(course).wouldCreateCycle(from, to)) throw new InvalidInputException("graph.cycle", from, to);
        all.add(link);
        links.saveAll(all);
    }

    public void removePrerequisite(String courseId, String fromPointId, String toPointId) throws IOException {
        Course course = courses.find(courseId);
        List<Prerequisite> all = new ArrayList<>(links.findAll());
        boolean removed = all.removeIf(l -> l.courseId().equals(course.getId())
                && l.fromPointId().equalsIgnoreCase(fromPointId.strip()) && l.toPointId().equalsIgnoreCase(toPointId.strip()));
        if (!removed) throw new InvalidInputException("graph.notFound", fromPointId, toPointId);
        links.saveAll(all);
    }

    public KnowledgeGraph graph(String courseId) throws IOException { return graph(courses.find(courseId)); }

    public List<Prerequisite> prerequisites(String courseId) throws IOException {
        String id = courses.find(courseId).getId();
        return links.findAll().stream().filter(l -> l.courseId().equals(id)).toList();
    }

    /** Topological order of the course with each point marked DONE, WEAK, NEXT or LOCKED for this learner. */
    public List<PathStep> learningPath(String studentId, String courseId) throws IOException {
        Course course = courses.find(courseId);
        KnowledgeGraph graph = graph(course);
        Map<String, ProgressReport> progress = study.courseProgress(studentId, course.getId());
        List<PathStep> steps = new ArrayList<>();
        for (String id : graph.topologicalOrder()) {
            ProgressReport report = progress.get(id);
            List<String> waiting = graph.directPrerequisites(id).stream().filter(p -> !isMastered(progress.get(p))).toList();
            StepStatus status = isMastered(report) ? StepStatus.DONE
                    : report.attempts() > 0 && report.accuracy() < WEAK ? StepStatus.WEAK
                    : waiting.isEmpty() ? StepStatus.NEXT : StepStatus.LOCKED;
            steps.add(new PathStep(id, title(course, id), status, report.accuracy(), report.attempts(), waiting));
        }
        return steps;
    }

    /** Weak or unpractised prerequisites behind a point, the most fundamental first. */
    public List<PathStep> rootCauses(String studentId, String courseId, String pointId) throws IOException {
        Course course = courses.find(courseId);
        String target = courses.findPoint(course.getId(), pointId).getId();
        KnowledgeGraph graph = graph(course);
        Set<String> ancestors = graph.prerequisitesOf(target);
        Map<String, ProgressReport> progress = study.courseProgress(studentId, course.getId());
        List<PathStep> causes = new ArrayList<>();
        for (String id : graph.topologicalOrder()) {
            if (!ancestors.contains(id)) continue;
            ProgressReport report = progress.get(id);
            if (report.attempts() == 0 || report.accuracy() < WEAK) {
                StepStatus status = report.attempts() == 0 ? StepStatus.LOCKED : StepStatus.WEAK;
                causes.add(new PathStep(id, title(course, id), status, report.accuracy(), report.attempts(), List.of()));
            }
        }
        return causes;
    }

    /** Demonstration content: prerequisite links for the bundled courses, added only when none exist. */
    public boolean seedSamplePrerequisites() throws IOException {
        if (!links.findAll().isEmpty()) return false;
        String[][] seed = {{"COMP603", "OOP", "SOLID"}, {"COMP603", "OOP", "COLLECTIONS"}, {"COMP603", "COLLECTIONS", "IO"},
                {"DATABASE", "KEYS", "NORMALIZATION"}};
        List<Prerequisite> created = new ArrayList<>();
        for (String[] s : seed) {
            boolean exists = courses.listCourses().stream().anyMatch(c -> c.getId().equals(s[0])
                    && c.getKnowledgePoints().stream().map(KnowledgePoint::getId).toList().containsAll(List.of(s[1], s[2])));
            if (exists) created.add(new Prerequisite(s[0], s[1], s[2]));
        }
        links.saveAll(created);
        return !created.isEmpty();
    }

    private KnowledgeGraph graph(Course course) throws IOException {
        List<String> ids = course.getKnowledgePoints().stream().map(KnowledgePoint::getId).toList();
        return new KnowledgeGraph(ids, links.findAll().stream().filter(l -> l.courseId().equals(course.getId())).toList());
    }

    private static boolean isMastered(ProgressReport report) {
        return report != null && report.attempts() >= MASTERED_ATTEMPTS && report.accuracy() >= MASTERED;
    }

    private static String title(Course course, String id) {
        return course.getKnowledgePoints().stream().filter(p -> p.getId().equals(id)).map(KnowledgePoint::getTitle).findFirst().orElse(id);
    }
}
