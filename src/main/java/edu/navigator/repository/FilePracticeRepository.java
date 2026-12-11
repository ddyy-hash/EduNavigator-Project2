package edu.navigator.repository;

import edu.navigator.model.PracticeRecord;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public final class FilePracticeRepository implements PracticeRepository {
    private final JsonFile<PracticeRecord> file;
    public FilePracticeRepository(Path path) { file = new JsonFile<>(path, PracticeRecord.class); }
    @Override public List<PracticeRecord> findAll() throws IOException { return file.read(); }
    @Override public void append(PracticeRecord record) throws IOException {
        var items = file.read(); items.add(record); file.write(items);
    }
}
