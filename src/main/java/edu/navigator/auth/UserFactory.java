package edu.navigator.auth;

/** Factory: turns a stored record into the matching User subclass. */
public final class UserFactory {
    private UserFactory() { }

    public static User fromRecord(UserRecord record) {
        return switch (record.role()) {
            case TEACHER -> new Teacher(record.id(), record.username(), record.displayName());
            case STUDENT -> new Student(record.id(), record.username(), record.displayName());
        };
    }
}
