package edu.navigator.auth;

/** Stored form of an account in users.json. Only the salted hash of the password is kept. */
public record UserRecord(String id, String username, String displayName, Role role, String passwordHash, String salt) { }
