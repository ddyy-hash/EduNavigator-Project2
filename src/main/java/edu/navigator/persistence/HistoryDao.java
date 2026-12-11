package edu.navigator.persistence;

import java.io.IOException;
import java.util.List;
import static edu.navigator.persistence.Jdbc.select;
import static edu.navigator.persistence.Jdbc.update;

import edu.navigator.repository.HistoryRepository;
import edu.navigator.model.TutorExchange;
import java.sql.Timestamp;

final class HistoryDao implements HistoryRepository {
    private final DatabaseManager database;

    HistoryDao(DatabaseManager database) { this.database = database; }

    @Override public List<TutorExchange> findAll() throws IOException {
        return database.read(connection -> select(connection, "SELECT * FROM tutor_history ORDER BY seq",
                row -> new TutorExchange(row.getString("id"), row.getString("provider"), row.getString("model_name"),
                        row.getString("course_id"), row.getString("purpose"), row.getString("question"),
                        row.getString("answer"), row.getTimestamp("created_at").toLocalDateTime())));
    }

    @Override public void append(TutorExchange exchange) throws IOException {
        database.write(connection -> update(connection, """
                INSERT INTO tutor_history (id, provider, model_name, course_id, purpose, question, answer, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, exchange.id(), exchange.provider(), exchange.model(), exchange.courseId(), exchange.purpose(),
                exchange.question(), exchange.answer(), Timestamp.valueOf(exchange.createdAt())));
    }
}

