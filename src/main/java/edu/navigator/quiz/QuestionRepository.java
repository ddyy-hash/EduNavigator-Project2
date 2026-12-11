package edu.navigator.quiz;

import java.io.IOException;
import java.util.List;

/** Storage port for the question bank. */
public interface QuestionRepository {
    List<QuestionRecord> findAll() throws IOException;
    void save(QuestionRecord question) throws IOException;
    void saveAll(List<QuestionRecord> questions) throws IOException;
}
