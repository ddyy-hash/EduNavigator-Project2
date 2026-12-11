package edu.navigator.persistence;

import java.io.IOException;
import java.util.List;
import static edu.navigator.persistence.Jdbc.select;
import static edu.navigator.persistence.Jdbc.update;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import edu.navigator.quiz.Difficulty;
import edu.navigator.quiz.QuestionRecord;
import edu.navigator.quiz.QuestionRepository;
import edu.navigator.quiz.QuestionType;
import java.lang.reflect.Type;
import java.sql.Connection;
import java.sql.SQLException;

final class QuestionDao implements QuestionRepository {
    private static final Gson JSON = new Gson();
    private static final Type TEXT_LIST = new TypeToken<List<String>>() { }.getType();
    private final DatabaseManager database;

    QuestionDao(DatabaseManager database) { this.database = database; }

    @Override public List<QuestionRecord> findAll() throws IOException {
        return database.read(connection -> select(connection, "SELECT * FROM questions ORDER BY id", row ->
                new QuestionRecord(row.getString("id"), row.getString("course_id"), row.getString("point_id"),
                        QuestionType.valueOf(row.getString("kind")), row.getString("prompt"),
                        Difficulty.valueOf(row.getString("difficulty")), row.getString("explanation"),
                        JSON.fromJson(row.getString("choices"), TEXT_LIST), (Integer) row.getObject("correct_index"),
                        (Boolean) row.getObject("true_answer"), JSON.fromJson(row.getString("keywords"), TEXT_LIST),
                        row.getString("source_name"))));
    }

    @Override public void save(QuestionRecord question) throws IOException { saveAll(List.of(question)); }

    @Override public void saveAll(List<QuestionRecord> questions) throws IOException {
        database.write(connection -> {
            for (QuestionRecord question : questions) save(connection, question);
            return null;
        });
    }

    private void save(Connection connection, QuestionRecord question) throws SQLException {
        update(connection, "DELETE FROM questions WHERE id = ?", question.id());
        update(connection, "INSERT INTO questions VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                question.id(), question.courseId(), question.knowledgePointId(), question.type().name(),
                question.prompt(), question.difficulty().name(), question.explanation(), JSON.toJson(question.options()),
                question.correctIndex(), question.trueAnswer(), JSON.toJson(question.keywords()), question.source());
    }
}

