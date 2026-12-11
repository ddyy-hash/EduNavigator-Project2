package edu.navigator.graph;

/** "from must be learned before to", both knowledge points of the same course. */
public record Prerequisite(String courseId, String fromPointId, String toPointId) { }
