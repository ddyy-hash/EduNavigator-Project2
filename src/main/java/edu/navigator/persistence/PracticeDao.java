package edu.navigator.persistence;

import java.io.IOException;
import java.util.List;
import static edu.navigator.persistence.Jdbc.select;
import static edu.navigator.persistence.Jdbc.update;

import edu.navigator.repository.PracticeRepository;
import edu.navigator.model.PracticeRecord;
import java.sql.Timestamp;

final class PracticeDao implements PracticeRepository {
    private final DatabaseManager database;

    PracticeDao(DatabaseManager database) { this.database = database; }

    @Override public List<PracticeRecord> findAll() throws IOException {
        return database.read(connection -> select(connection, "SELECT * FROM attempts ORDER BY seq",
                row -> new PracticeRecord(row.getString("course_id"), row.getString("point_id"), row.getBoolean("correct"),
                        row.getTimestamp("attempted_at").toLocalDateTime(), row.getString("student_id"))));
    }

    @Override public void append(PracticeRecord record) throws IOException {
        database.write(connection -> update(connection,
                "INSERT INTO attempts (course_id, point_id, correct, attempted_at, student_id) VALUES (?, ?, ?, ?, ?)",
                record.courseId(), record.knowledgePointId(), record.correct(), Timestamp.valueOf(record.attemptedAt()),
                record.studentId()));
    }
}

