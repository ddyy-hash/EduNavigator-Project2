package edu.navigator.auth;

/** A teacher: manages courses, materials, questions and the graph, and sees class progress. */
public final class Teacher extends User {
    public Teacher(String id, String username, String displayName) { super(id, username, displayName); }

    @Override public Role role() { return Role.TEACHER; }
}
