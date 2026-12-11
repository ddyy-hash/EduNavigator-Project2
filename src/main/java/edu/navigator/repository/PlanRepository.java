package edu.navigator.repository;

import edu.navigator.model.StudyPlan;
import java.io.IOException;
import java.util.List;

public interface PlanRepository {
    List<StudyPlan> findAll() throws IOException;
    void save(StudyPlan plan) throws IOException;
}
