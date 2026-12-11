package edu.navigator.persistence;

import java.io.IOException;
import java.util.List;
import static edu.navigator.persistence.Jdbc.select;
import static edu.navigator.persistence.Jdbc.update;

import edu.navigator.graph.PrerequisiteRepository;
import edu.navigator.graph.Prerequisite;

final class PrerequisiteDao implements PrerequisiteRepository {
    private final DatabaseManager database;

    PrerequisiteDao(DatabaseManager database) { this.database = database; }

    @Override public List<Prerequisite> findAll() throws IOException {
        return database.read(connection -> select(connection, "SELECT * FROM prerequisites ORDER BY course_id, from_point, to_point",
                row -> new Prerequisite(row.getString("course_id"), row.getString("from_point"), row.getString("to_point"))));
    }

    @Override public void saveAll(List<Prerequisite> links) throws IOException {
        database.write(connection -> {
            update(connection, "DELETE FROM prerequisites");
            for (Prerequisite link : links) {
                update(connection, "INSERT INTO prerequisites VALUES (?, ?, ?)",
                        link.courseId(), link.fromPointId(), link.toPointId());
            }
            return null;
        });
    }
}

