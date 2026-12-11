package edu.navigator.service;

import edu.navigator.i18n.InvalidInputException;
import edu.navigator.model.StudyPlan;
import edu.navigator.repository.PlanRepository;
import java.io.IOException;
import java.time.LocalDate;
import java.util.*;

public final class PlanService {
    private final PlanRepository repository;
    private final CourseService courses;
    public PlanService(PlanRepository repository, CourseService courses) { this.repository = repository; this.courses = courses; }
    public List<StudyPlan> listPlans() throws IOException { return repository.findAll(); }
    public StudyPlan create(String courseId, Set<String> pointIds, LocalDate target, int minutes) throws IOException {
        var course = courses.find(courseId);
        if (target == null || target.isBefore(LocalDate.now())) throw new InvalidInputException("error.date.past");
        Set<String> canonicalIds = new LinkedHashSet<>();
        for (String id : pointIds) canonicalIds.add(courses.findPoint(course.getId(), id).getId());
        var plan = new StudyPlan(UUID.randomUUID().toString().substring(0, 8), course.getId(), canonicalIds, target, minutes, false);
        repository.save(plan); return plan;
    }
    public void complete(String id) throws IOException {
        StudyPlan plan = repository.findAll().stream().filter(p -> p.id().equals(id.trim())).findFirst()
                .orElseThrow(() -> new InvalidInputException("error.plan.notFound", id.trim()));
        repository.save(plan.markCompleted());
    }
}
