package edu.navigator.graph;

import java.util.List;

/** One knowledge point on a learning path, with its status and the prerequisites it waits for. */
public record PathStep(String pointId, String title, StepStatus status, double accuracy, int attempts, List<String> waitingFor) {
    public PathStep { waitingFor = List.copyOf(waitingFor); }
}
