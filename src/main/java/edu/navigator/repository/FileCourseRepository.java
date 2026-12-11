package edu.navigator.repository;

import edu.navigator.i18n.InvalidInputException;
import edu.navigator.i18n.LocalizedIOException;
import edu.navigator.model.Course;
import edu.navigator.model.KnowledgePoint;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

public final class FileCourseRepository implements CourseRepository {
    private final JsonFile<Course> file;
    public FileCourseRepository(Path path) { file = new JsonFile<>(path, Course.class); }

    @Override public List<Course> findAll() throws IOException {
        try {
            List<Course> result = new ArrayList<>();
            Set<String> ids = new HashSet<>();
            for (Course stored : file.read()) {
                Course copy = new Course(stored.getId(), stored.getTitle());
                copy.setTitleZh(stored.getTitleZh());
                if (!ids.add(copy.getId())) throw new InvalidInputException("error.course.duplicate");
                for (KnowledgePoint p : stored.getKnowledgePoints()) {
                    KnowledgePoint point = new KnowledgePoint(p.getId(), p.getTitle(), p.getDescription());
                    point.setTitleZh(p.getTitleZh());
                    point.setDescriptionZh(p.getDescriptionZh());
                    copy.addKnowledgePoint(point);
                }
                result.add(copy);
            }
            return result;
        } catch (RuntimeException ex) { throw new LocalizedIOException(ex, "error.data.courses"); }
    }

    @Override public void save(Course course) throws IOException {
        List<Course> items = findAll();
        items.removeIf(existing -> existing.getId().equals(course.getId()));
        items.add(course);
        file.write(items);
    }
}
