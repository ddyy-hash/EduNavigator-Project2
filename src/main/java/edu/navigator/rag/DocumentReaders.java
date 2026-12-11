package edu.navigator.rag;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/** Chooses the reader for a file by its extension (strategy selection). */
public final class DocumentReaders {
    private final List<DocumentReader> readers;

    public DocumentReaders(List<DocumentReader> readers) { this.readers = List.copyOf(readers); }

    public static DocumentReaders standard() { return new DocumentReaders(List.of(new PlainTextReader(), new PdfReader())); }

    public Optional<DocumentReader> forFile(Path file) {
        return readers.stream().filter(reader -> reader.supports(file)).findFirst();
    }
}
