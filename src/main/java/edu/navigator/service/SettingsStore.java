package edu.navigator.service;

import edu.navigator.i18n.Language;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Properties;

/** Non-secret user preferences in data/settings.properties. Unreadable files are ignored, never fatal. */
public final class SettingsStore {
    private final Path path;
    private final Properties values = new Properties();

    public SettingsStore(Path path) {
        this.path = path;
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) { values.load(reader); }
            catch (IOException | IllegalArgumentException ex) { values.clear(); }
        }
    }

    public Optional<Language> language() { return Language.parse(values.getProperty("language")); }

    public void saveLanguage(Language language) throws IOException {
        values.setProperty("language", language.code());
        Files.createDirectories(path.toAbsolutePath().getParent());
        try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            values.store(writer, "EduNavigator preferences (no secrets)");
        }
    }
}
