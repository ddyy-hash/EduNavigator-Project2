package edu.navigator.model;

import edu.navigator.i18n.InvalidInputException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class Course extends LearningItem {
    private final List<KnowledgePoint> knowledgePoints = new ArrayList<>();

    public Course(String id, String title) { super(id, title); }

    public void addKnowledgePoint(KnowledgePoint point) {
        if (point == null) throw new InvalidInputException("error.point.required");
        if (knowledgePoints.stream().anyMatch(existing -> existing.getId().equalsIgnoreCase(point.getId()))) {
            throw new InvalidInputException("error.point.duplicate", point.getId());
        }
        knowledgePoints.add(point);
    }

    public List<KnowledgePoint> getKnowledgePoints() { return Collections.unmodifiableList(knowledgePoints); }
}
