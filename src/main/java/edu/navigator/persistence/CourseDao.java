package edu.navigator.persistence;

import java.io.IOException;
import java.util.List;
import static edu.navigator.persistence.Jdbc.select;
import static edu.navigator.persistence.Jdbc.update;

import edu.navigator.model.Course;
import edu.navigator.model.KnowledgePoint;
import edu.navigator.repository.CourseRepository;

final class CourseDao implements CourseRepository {
    private final DatabaseManager database;

    CourseDao(DatabaseManager database) { this.database = database; }

    @Override public List<Course> findAll() throws IOException {
        return database.read(connection -> {
            List<Course> courses = select(connection, "SELECT * FROM courses ORDER BY id", row -> {
                Course course = new Course(row.getString("id"), row.getString("title"));
                course.setTitleZh(row.getString("title_zh"));
                return course;
            });
            for (Course course : courses) {
                var points = select(connection, "SELECT * FROM points WHERE course_id = ? ORDER BY position", row -> {
                    var point = new KnowledgePoint(row.getString("id"), row.getString("title"), row.getString("description"));
                    point.setTitleZh(row.getString("title_zh"));
                    point.setDescriptionZh(row.getString("description_zh"));
                    return point;
                }, course.getId());
                points.forEach(course::addKnowledgePoint);
            }
            return courses;
        });
    }

    @Override public void save(Course course) throws IOException {
        database.write(connection -> {
            String id = course.getId();
            if (update(connection, "UPDATE courses SET title = ?, title_zh = ? WHERE id = ?",
                    course.getTitle(), course.getTitleZh(), id) == 0) {
                update(connection, "INSERT INTO courses VALUES (?, ?, ?)", id, course.getTitle(), course.getTitleZh());
            }
            update(connection, "DELETE FROM points WHERE course_id = ?", id);
            int position = 0;
            for (KnowledgePoint point : course.getKnowledgePoints()) {
                update(connection, "INSERT INTO points VALUES (?, ?, ?, ?, ?, ?, ?)", id,
                        point.getId(), position++, point.getTitle(), point.getTitleZh(),
                        point.getDescription(), point.getDescriptionZh());
            }
            return null;
        });
    }
}

