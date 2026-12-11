package edu.navigator.model;

public record ProgressReport(int attempts, int correct, double accuracy) {
    public static ProgressReport from(int attempts, int correct) {
        return new ProgressReport(attempts, correct, attempts == 0 ? 0.0 : (correct * 100.0 / attempts));
    }
}
