package edu.navigator.auth;

import java.util.Objects;

/** A signed-in account. Subclasses fix the role, so permission checks are polymorphic. */
public abstract class User {
    private final String id;
    private final String username;
    private final String displayName;

    protected User(String id, String username, String displayName) {
        this.id = Objects.requireNonNull(id);
        this.username = Objects.requireNonNull(username);
        this.displayName = displayName == null || displayName.isBlank() ? username : displayName.trim();
    }

    public String getId() { return id; }
    public String getUsername() { return username; }
    public String getDisplayName() { return displayName; }

    public abstract Role role();

    public boolean can(Permission permission) { return role().allows(permission); }
}
