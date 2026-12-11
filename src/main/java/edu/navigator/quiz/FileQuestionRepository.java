package edu.navigator.quiz;

import edu.navigator.repository.JsonFile;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/** The question bank in questions.json. */
public final class FileQuestionRepository implements QuestionRepository {
    public static final String FILE_NAME = "questions.json";
    private final JsonFile<QuestionRecord> file;

    public FileQuestionRepository(Path path) { file = new JsonFile<>(path, QuestionRecord.class); }

    @Override public List<QuestionRecord> findAll() throws IOException { return file.read(); }

    @Override public void save(QuestionRecord question) throws IOException {
        List<QuestionRecord> items = file.read();
        items.removeIf(q -> q.id().equals(question.id()));
        items.add(question);
        file.write(items);
    }

    @Override public void saveAll(List<QuestionRecord> questions) throws IOException {
        List<QuestionRecord> items = file.read();
        for (QuestionRecord question : questions) {
            items.removeIf(q -> q.id().equals(question.id()));
            items.add(question);
        }
        file.write(items);
    }
}
