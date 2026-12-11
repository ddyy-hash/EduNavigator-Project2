package edu.navigator.service;

import edu.navigator.i18n.InvalidInputException;
import edu.navigator.model.*;
import edu.navigator.repository.CourseRepository;
import java.io.IOException;
import java.util.List;

public final class CourseService {
    private final CourseRepository repository;
    public CourseService(CourseRepository repository) { this.repository = repository; }
    public List<Course> listCourses() throws IOException { return repository.findAll(); }
    public Course createCourse(String id, String title) throws IOException {
        Course course = new Course(id, title);
        if (repository.findAll().stream().anyMatch(c -> c.getId().equalsIgnoreCase(course.getId()))) {
            throw new InvalidInputException("error.course.duplicate");
        }
        repository.save(course); return course;
    }
    public void addKnowledgePoint(String courseId, KnowledgePoint point) throws IOException {
        Course course = find(courseId);
        course.addKnowledgePoint(point); repository.save(course);
    }
    public void renameCourse(String id, String title) throws IOException {
        Course course = find(id); course.rename(title); repository.save(course);
    }
    public Course find(String id) throws IOException {
        return repository.findAll().stream().filter(c -> c.getId().equalsIgnoreCase(id.trim())).findFirst()
                .orElseThrow(() -> new InvalidInputException("error.course.notFound", id));
    }
    public KnowledgePoint findPoint(String courseId, String pointId) throws IOException {
        return find(courseId).getKnowledgePoints().stream().filter(p -> p.getId().equalsIgnoreCase(pointId.trim())).findFirst()
                .orElseThrow(() -> new InvalidInputException("error.point.notFound", pointId));
    }
}
