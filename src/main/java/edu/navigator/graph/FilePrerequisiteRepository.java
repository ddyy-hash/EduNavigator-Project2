package edu.navigator.graph;

import edu.navigator.repository.JsonFile;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/** Prerequisite links in prerequisites.json. */
public final class FilePrerequisiteRepository implements PrerequisiteRepository {
    public static final String FILE_NAME = "prerequisites.json";
    private final JsonFile<Prerequisite> file;

    public FilePrerequisiteRepository(Path path) { file = new JsonFile<>(path, Prerequisite.class); }

    @Override public List<Prerequisite> findAll() throws IOException { return file.read(); }
    @Override public void saveAll(List<Prerequisite> links) throws IOException { file.write(List.copyOf(links)); }
}
