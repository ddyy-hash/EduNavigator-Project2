package edu.navigator.i18n;

/** An error whose user-facing text is looked up by key, so the CUI can show it in the chosen language. */
public interface LocalizedMessage {
    String key();
    Object[] args();

    /** English text, used by getMessage() for logs and tests. */
    default String englishText() { return Messages.of(Language.EN).get(key(), args()); }
}
