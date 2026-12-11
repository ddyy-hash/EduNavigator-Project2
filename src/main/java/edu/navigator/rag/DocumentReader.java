package edu.navigator.rag;

import java.io.IOException;
import java.nio.file.Path;

/** Strategy for extracting plain text from one kind of file. */
public interface DocumentReader {
    boolean supports(Path file);
    String read(Path file) throws IOException;
}
