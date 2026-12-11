package edu.navigator.auth;

/** A learner: practises, asks the tutor and sees only their own progress. */
public final class Student extends User {
    public Student(String id, String username, String displayName) { super(id, username, displayName); }

    @Override public Role role() { return Role.STUDENT; }
}
