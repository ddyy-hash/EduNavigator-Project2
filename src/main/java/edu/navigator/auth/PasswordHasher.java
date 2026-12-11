package edu.navigator.auth;

/** One-way password hashing; plain passwords are never stored. */
public interface PasswordHasher {
    /** A new random salt, Base64 encoded. */
    String newSalt();

    /** The Base64 hash of the password with the given salt. */
    String hash(String password, String salt);

    /** Constant-time comparison of a password against a stored hash. */
    boolean matches(String password, String salt, String expectedHash);
}
