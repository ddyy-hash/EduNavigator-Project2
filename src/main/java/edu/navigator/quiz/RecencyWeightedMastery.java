package edu.navigator.quiz;

import edu.navigator.model.PracticeRecord;
import java.util.List;

/**
 * Exponentially weighted accuracy: the newest attempt has weight 1 and each older one 0.7 times
 * the next, so recent answers matter more than old ones. No attempts gives 0.
 */
public final class RecencyWeightedMastery implements MasteryModel {
    static final double DECAY = 0.7;

    @Override public double mastery(List<PracticeRecord> attemptsOldestFirst) {
        if (attemptsOldestFirst == null || attemptsOldestFirst.isEmpty()) return 0;
        double weight = 1;
        double total = 0;
        double correct = 0;
        for (int i = attemptsOldestFirst.size() - 1; i >= 0; i--) {
            total += weight;
            if (attemptsOldestFirst.get(i).correct()) correct += weight;
            weight *= DECAY;
        }
        return correct / total * 100;
    }
}
