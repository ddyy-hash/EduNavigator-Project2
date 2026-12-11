package edu.navigator.quiz;

import edu.navigator.model.PracticeRecord;
import java.util.List;

/** Estimates how well a learner knows one knowledge point, from 0 to 100. */
public interface MasteryModel {
    double mastery(List<PracticeRecord> attemptsOldestFirst);
}
