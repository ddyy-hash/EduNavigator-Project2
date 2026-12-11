package edu.navigator.service;

import edu.navigator.i18n.InvalidInputException;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Resolves provider settings. Precedence: signed-in session key, then environment, then the private
 * local file. Credential values are never printed.
 */
public final class ProviderConfig {
    private final Path path;
    private final Properties local = new Properties();
    private final Map<String,String> environment;
    private final Map<String,String> session = new HashMap<>();

    public ProviderConfig(Path path, Map<String,String> environment) throws IOException {
        this.path = path;
        this.environment = Map.copyOf(environment);
        if (Files.exists(path)) try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) { local.load(reader); }
    }
    public AiTutor create(String provider) {
        requireProvider(provider);
        String prefix = prefix(provider);
        String base = get(prefix + "_BASE_URL", provider.equals("k3") ? "https://api.moonshot.cn/v1" : "https://api.deepseek.com");
        String model = get(prefix + "_MODEL", provider.equals("k3") ? "kimi-k3" : "deepseek-flash");
        String key = apiKey(provider);
        if (key.isBlank()) throw new InvalidInputException("error.key.missing", label(provider));
        return new OpenAiCompatibleTutor(provider, base, model, key);
    }
    public boolean hasKey(String provider) { requireProvider(provider); return !apiKey(provider).isBlank(); }

    /** Uses a key for this run only, overriding environment and local settings. */
    public void signIn(String provider, String apiKey) {
        requireProvider(provider);
        if (apiKey == null || apiKey.isBlank() || apiKey.strip().contains(" ")) throw new InvalidInputException("error.key.invalid");
        session.put(prefix(provider) + "_API_KEY", apiKey.strip());
    }
    public void signOut() { session.clear(); }

    /** Remembers a learner's own key in the ignored local file (never part of the submission). */
    public void saveLocalKey(String provider, String apiKey) throws IOException {
        signIn(provider, apiKey);
        local.setProperty(prefix(provider) + "_API_KEY", apiKey.strip());
        Files.createDirectories(path.toAbsolutePath().getParent());
        try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            local.store(writer, "EduNavigator private settings - do not submit or share this file");
        }
    }
    public String describe(String provider) {
        return label(provider) + " [" + get(prefix(provider) + "_MODEL", provider.equals("k3") ? "kimi-k3" : "deepseek-flash") + "]";
    }
    public static String label(String provider) { return provider.equals("k3") ? "Kimi K3" : "DeepSeek 4.1 Flash"; }

    private String apiKey(String provider) {
        String key = get(prefix(provider) + "_API_KEY", "");
        if (provider.equals("k3") && key.isBlank()) key = get("MOONSHOT_API_KEY", "");
        return key;
    }
    private static void requireProvider(String provider) {
        if (!Set.of("k3", "deepseek").contains(provider)) throw new InvalidInputException("error.provider.choose");
    }
    private static String prefix(String provider) { return provider.equals("k3") ? "KIMI" : "DEEPSEEK"; }
    private String get(String name, String fallback) {
        String value = session.get(name);
        if (value == null || value.isBlank()) value = environment.get(name);
        if (value == null || value.isBlank()) value = local.getProperty(name);
        return value == null || value.isBlank() ? fallback : value.trim();
    }
}
