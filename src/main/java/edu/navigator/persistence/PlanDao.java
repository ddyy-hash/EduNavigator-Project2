package edu.navigator.persistence;

import java.io.IOException;
import java.util.List;
import static edu.navigator.persistence.Jdbc.select;
import static edu.navigator.persistence.Jdbc.update;

import edu.navigator.model.StudyPlan;
import edu.navigator.repository.PlanRepository;
import java.sql.Date;
import java.util.LinkedHashSet;

final class PlanDao implements PlanRepository {
    private final DatabaseManager database;

    PlanDao(DatabaseManager database) { this.database = database; }

    @Override public List<StudyPlan> findAll() throws IOException {
        return database.read(connection -> select(connection, "SELECT * FROM plans ORDER BY target_date, id", row -> {
            String id = row.getString("id");
            var points = select(connection, "SELECT point_id FROM plan_points WHERE plan_id = ?",
                    point -> point.getString(1), id);
            return new StudyPlan(id, row.getString("course_id"), new LinkedHashSet<>(points),
                    row.getDate("target_date").toLocalDate(), row.getInt("minutes_per_day"), row.getBoolean("completed"));
        }));
    }

    @Override public void save(StudyPlan plan) throws IOException {
        database.write(connection -> {
            if (update(connection, "UPDATE plans SET course_id = ?, target_date = ?, minutes_per_day = ?, completed = ? WHERE id = ?",
                    plan.courseId(), Date.valueOf(plan.targetDate()), plan.minutesPerDay(), plan.completed(), plan.id()) == 0) {
                update(connection, "INSERT INTO plans VALUES (?, ?, ?, ?, ?)", plan.id(), plan.courseId(),
                        Date.valueOf(plan.targetDate()), plan.minutesPerDay(), plan.completed());
            }
            update(connection, "DELETE FROM plan_points WHERE plan_id = ?", plan.id());
            for (String point : plan.knowledgePointIds()) {
                update(connection, "INSERT INTO plan_points VALUES (?, ?)", plan.id(), point);
            }
            return null;
        });
    }
}

