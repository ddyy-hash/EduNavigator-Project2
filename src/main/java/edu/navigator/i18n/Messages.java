package edu.navigator.i18n;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.util.EnumMap;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/**
 * Translated text loaded from /i18n/messages_{code}.properties (UTF-8, MessageFormat patterns).
 * Missing Chinese entries fall back to English; a missing English entry shows the key itself.
 */
public final class Messages {
    private static final Map<Language, Messages> CACHE = new EnumMap<>(Language.class);
    private final Language language;
    private final Properties text;
    private final Properties fallback;

    private Messages(Language language, Properties text, Properties fallback) {
        this.language = language; this.text = text; this.fallback = fallback;
    }

    public static synchronized Messages of(Language language) {
        return CACHE.computeIfAbsent(language, l -> new Messages(l, load(l), l == Language.EN ? new Properties() : load(Language.EN)));
    }

    public Language language() { return language; }
    public Set<String> keys() { return text.stringPropertyNames(); }

    /** Arguments are inserted as plain strings, so numbers are never regrouped (4000, not 4,000). */
    public String get(String key, Object... args) {
        String pattern = text.getProperty(key, fallback.getProperty(key));
        if (pattern == null) return key;
        Object[] values = new Object[args.length];
        for (int i = 0; i < args.length; i++) values[i] = args[i] instanceof Throwable t ? describe(t) : String.valueOf(args[i]);
        return new MessageFormat(pattern, java.util.Locale.ROOT).format(values);
    }

    /** User-facing text for an error: translated when it carries a message key. */
    public String describe(Throwable error) {
        if (error instanceof LocalizedMessage localized) return get(localized.key(), localized.args());
        return error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
    }

    /** The core bundle is required; each feature module keeps its own optional bundle. */
    private static final String[] BUNDLES = {"messages", "auth", "graph", "rag", "quiz"};

    private static Properties load(Language language) {
        Properties properties = new Properties();
        for (String bundle : BUNDLES) {
            String resource = "/i18n/" + bundle + "_" + language.code() + ".properties";
            try (InputStream input = Messages.class.getResourceAsStream(resource)) {
                if (input == null) {
                    if (bundle.equals("messages")) throw new IllegalStateException("Missing resource " + resource);
                    continue;
                }
                properties.load(new InputStreamReader(input, StandardCharsets.UTF_8));
            } catch (IOException ex) { throw new UncheckedIOException(ex); }
        }
        return properties;
    }
}
