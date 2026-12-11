package edu.navigator.repository;

import edu.navigator.model.Course;
import java.io.IOException;
import java.util.List;

public interface CourseRepository {
    List<Course> findAll() throws IOException;
    void save(Course course) throws IOException;
}
