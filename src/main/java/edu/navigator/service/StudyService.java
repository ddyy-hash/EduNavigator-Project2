package edu.navigator.service;

import edu.navigator.model.*;
import edu.navigator.repository.PracticeRepository;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Practice results per learner. Methods without a student ID act on the default learner, so the
 * single-user flows (and older data files) keep working.
 */
public final class StudyService {
    private final PracticeRepository repository;
    private final CourseService courses;
    public StudyService(PracticeRepository repository, CourseService courses) { this.repository = repository; this.courses = courses; }

    public void recordAttempt(String courseId, String pointId, boolean correct) throws IOException {
        recordAttempt(PracticeRecord.DEFAULT_STUDENT, courseId, pointId, correct);
    }
    public void recordAttempt(String studentId, String courseId, String pointId, boolean correct) throws IOException {
        var course = courses.find(courseId);
        var point = courses.findPoint(course.getId(), pointId);
        repository.append(new PracticeRecord(course.getId(), point.getId(), correct, LocalDateTime.now(), studentId));
    }

    public List<PracticeRecord> history() throws IOException { return repository.findAll(); }
    public List<PracticeRecord> history(String studentId) throws IOException {
        return repository.findAll().stream().filter(r -> r.studentId().equals(studentId)).toList();
    }
    /** Attempts of one learner on one knowledge point, oldest first. */
    public List<PracticeRecord> attempts(String studentId, String courseId, String pointId) throws IOException {
        return repository.findAll().stream()
                .filter(r -> r.studentId().equals(studentId) && r.courseId().equals(courseId) && r.knowledgePointId().equals(pointId))
                .sorted(Comparator.comparing(PracticeRecord::attemptedAt)).toList();
    }

    public ProgressReport progress() throws IOException { return progress(PracticeRecord.DEFAULT_STUDENT); }
    public ProgressReport progress(String studentId) throws IOException { return report(history(studentId)); }

    public ProgressReport progressFor(String courseId, String pointId) throws IOException {
        return progressFor(PracticeRecord.DEFAULT_STUDENT, courseId, pointId);
    }
    public ProgressReport progressFor(String studentId, String courseId, String pointId) throws IOException {
        return report(attempts(studentId, courseId, pointId));
    }

    public Map<String, ProgressReport> courseProgress(String courseId) throws IOException {
        return courseProgress(PracticeRecord.DEFAULT_STUDENT, courseId);
    }
    public Map<String, ProgressReport> courseProgress(String studentId, String courseId) throws IOException {
        var course = courses.find(courseId);
        Map<String, ProgressReport> result = new LinkedHashMap<>();
        for (var point : course.getKnowledgePoints()) result.put(point.getId(), progressFor(studentId, course.getId(), point.getId()));
        return result;
    }

    /** Learners who have practised in this course, in first-seen order (used by the teacher view). */
    public Set<String> learnersIn(String courseId) throws IOException {
        var course = courses.find(courseId);
        Set<String> learners = new LinkedHashSet<>();
        for (PracticeRecord r : repository.findAll()) if (r.courseId().equals(course.getId())) learners.add(r.studentId());
        return learners;
    }

    private ProgressReport report(List<PracticeRecord> records) {
        return ProgressReport.from(records.size(), (int) records.stream().filter(PracticeRecord::correct).count());
    }
}
