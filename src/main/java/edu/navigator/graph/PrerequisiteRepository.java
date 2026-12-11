package edu.navigator.graph;

import java.io.IOException;
import java.util.List;

/** Storage port for prerequisite links. */
public interface PrerequisiteRepository {
    List<Prerequisite> findAll() throws IOException;
    void saveAll(List<Prerequisite> links) throws IOException;
}
