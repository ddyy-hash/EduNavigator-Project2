package edu.navigator.i18n;

/** Rejected user input or a broken business rule; the learner can correct it and try again. */
public final class InvalidInputException extends IllegalArgumentException implements LocalizedMessage {
    private final String key;
    private final Object[] args;

    public InvalidInputException(String key, Object... args) { this.key = key; this.args = args.clone(); }

    @Override public String key() { return key; }
    @Override public Object[] args() { return args.clone(); }
    @Override public String getMessage() { return englishText(); }
}
