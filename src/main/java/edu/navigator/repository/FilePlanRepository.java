package edu.navigator.repository;

import edu.navigator.model.StudyPlan;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public final class FilePlanRepository implements PlanRepository {
    private final JsonFile<StudyPlan> file;
    public FilePlanRepository(Path path) { file = new JsonFile<>(path, StudyPlan.class); }
    @Override public List<StudyPlan> findAll() throws IOException { return file.read(); }
    @Override public void save(StudyPlan plan) throws IOException {
        var items = file.read(); items.removeIf(p -> p.id().equals(plan.id())); items.add(plan); file.write(items);
    }
}
