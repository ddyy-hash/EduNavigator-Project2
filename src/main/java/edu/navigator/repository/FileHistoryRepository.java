package edu.navigator.repository;

import edu.navigator.model.TutorExchange;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public final class FileHistoryRepository implements HistoryRepository {
    private final JsonFile<TutorExchange> file;
    public FileHistoryRepository(Path path) { file = new JsonFile<>(path, TutorExchange.class); }
    @Override public List<TutorExchange> findAll() throws IOException { return file.read(); }
    @Override public void append(TutorExchange exchange) throws IOException {
        var items = file.read(); items.add(exchange); file.write(items);
    }
}
