package edu.navigator.i18n;

import java.io.IOException;

/** A storage or network failure with a translatable explanation. */
public final class LocalizedIOException extends IOException implements LocalizedMessage {
    private final String key;
    private final Object[] args;

    public LocalizedIOException(String key, Object... args) { this(null, key, args); }

    public LocalizedIOException(Throwable cause, String key, Object... args) {
        super(cause);
        this.key = key; this.args = args.clone();
    }

    @Override public String key() { return key; }
    @Override public Object[] args() { return args.clone(); }
    @Override public String getMessage() { return englishText(); }
}
