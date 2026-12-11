package edu.navigator.model;

import edu.navigator.i18n.InvalidInputException;
import java.time.LocalDate;
import java.util.Set;

public record StudyPlan(String id, String courseId, Set<String> knowledgePointIds,
                        LocalDate targetDate, int minutesPerDay, boolean completed) {
    public StudyPlan {
        if (id == null || id.isBlank() || courseId == null || courseId.isBlank()) throw new InvalidInputException("error.plan.ids");
        id = id.trim(); courseId = courseId.trim();
        if (knowledgePointIds == null || knowledgePointIds.isEmpty()) throw new InvalidInputException("error.plan.points");
        knowledgePointIds = Set.copyOf(knowledgePointIds);
        if (targetDate == null) throw new InvalidInputException("error.date.required");
        if (minutesPerDay < 5 || minutesPerDay > 480) throw new InvalidInputException("error.minutes.range");
    }
    public StudyPlan markCompleted() { return new StudyPlan(id, courseId, knowledgePointIds, targetDate, minutesPerDay, true); }
}
