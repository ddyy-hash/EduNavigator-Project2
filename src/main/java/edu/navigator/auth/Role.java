package edu.navigator.auth;

import java.util.EnumSet;
import java.util.Set;

/** Account roles and the permissions each one grants. */
public enum Role {
    STUDENT(EnumSet.of(Permission.PRACTISE, Permission.ASK_TUTOR, Permission.VIEW_OWN_PROGRESS)),
    TEACHER(EnumSet.allOf(Permission.class));

    private final Set<Permission> permissions;

    Role(Set<Permission> permissions) { this.permissions = Set.copyOf(permissions); }

    public Set<Permission> permissions() { return permissions; }
    public boolean allows(Permission permission) { return permissions.contains(permission); }
}
