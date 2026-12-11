package edu.navigator.i18n;

import java.util.Locale;
import java.util.Optional;

/** User interface languages. English is the default. */
public enum Language {
    EN("en", "English", "English"),
    ZH("zh", "中文", "Simplified Chinese");

    private final String code;
    private final String displayName;
    private final String nameForAi;

    Language(String code, String displayName, String nameForAi) {
        this.code = code; this.displayName = displayName; this.nameForAi = nameForAi;
    }

    public String code() { return code; }
    public String displayName() { return displayName; }
    /** Language name used when asking the AI tutor to answer in this language. */
    public String nameForAi() { return nameForAi; }

    /** Accepts en, english, zh, cn, chinese, 中文 or a locale such as zh_CN. */
    public static Optional<Language> parse(String value) {
        if (value == null || value.isBlank()) return Optional.empty();
        String v = value.trim().toLowerCase(Locale.ROOT);
        if (v.startsWith("zh") || v.equals("cn") || v.equals("chinese") || v.equals("中文")) return Optional.of(ZH);
        if (v.startsWith("en") || v.equals("english")) return Optional.of(EN);
        return Optional.empty();
    }
}
