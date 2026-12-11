package edu.navigator.graph;

/** State of a knowledge point on a learner's path. */
public enum StepStatus {
    /** Mastered: accuracy at least 80% over at least 3 attempts. */
    DONE,
    /** Practised but weak: accuracy below 60%. */
    WEAK,
    /** All prerequisites are done; study this next. */
    NEXT,
    /** Waiting for a prerequisite. */
    LOCKED
}
