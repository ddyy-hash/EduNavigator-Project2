package edu.navigator.rag;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Reads .txt and .md files as UTF-8, falling back to GB18030 for files saved by Chinese Windows tools. */
public final class PlainTextReader implements DocumentReader {
    @Override public boolean supports(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".txt") || name.endsWith(".md");
    }

    @Override public String read(Path file) throws IOException {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (CharacterCodingException ex) {
            return Files.readString(file, java.nio.charset.Charset.forName("GB18030"));
        }
    }
}
