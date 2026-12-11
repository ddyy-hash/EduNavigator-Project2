package edu.navigator.repository;

import edu.navigator.model.TutorExchange;
import java.io.IOException;
import java.util.List;

public interface HistoryRepository {
    List<TutorExchange> findAll() throws IOException;
    void append(TutorExchange exchange) throws IOException;
}
