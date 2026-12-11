package edu.navigator.repository;

import edu.navigator.model.PracticeRecord;
import java.io.IOException;
import java.util.List;

public interface PracticeRepository {
    List<PracticeRecord> findAll() throws IOException;
    void append(PracticeRecord record) throws IOException;
}
