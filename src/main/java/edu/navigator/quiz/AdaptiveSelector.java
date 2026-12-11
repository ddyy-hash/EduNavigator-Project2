package edu.navigator.quiz;

import edu.navigator.model.Course;
import edu.navigator.model.KnowledgePoint;
import edu.navigator.model.PracticeRecord;
import edu.navigator.service.CourseService;
import edu.navigator.service.StudyService;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.stream.Collectors;

/**
 * Adaptive choice: the knowledge point with the lowest mastery (unpractised first), a difficulty
 * that matches it (EASY below 40, MEDIUM below 75, otherwise HARD), avoiding the question just
 * answered. Falls back to the nearest difficulty when no question of the target level exists.
 */
public final class AdaptiveSelector implements QuestionSelector {
    private final QuestionRepository questions;
    private final CourseService courses;
    private final StudyService study;
    private final MasteryModel mastery;
    private final Random random;
    private final Map<String, String> lastAsked = new java.util.HashMap<>();

    public AdaptiveSelector(QuestionRepository questions, CourseService courses, StudyService study, MasteryModel mastery, Random random) {
        this.questions = questions;
        this.courses = courses;
        this.study = study;
        this.mastery = mastery;
        this.random = random;
    }

    public static Difficulty difficultyFor(double mastery) {
        if (mastery < 40) return Difficulty.EASY;
        if (mastery < 75) return Difficulty.MEDIUM;
        return Difficulty.HARD;
    }

    @Override public Optional<Question> next(String studentId, String courseId) throws IOException {
        Course course = courses.find(courseId);
        Map<String, List<Question>> byPoint = questions.findAll().stream()
                .filter(r -> r.courseId().equals(course.getId()))
                .map(QuestionFactory::create)
                .collect(Collectors.groupingBy(Question::knowledgePointId));
        List<PointState> candidates = new ArrayList<>();
        for (KnowledgePoint point : course.getKnowledgePoints()) {
            if (!byPoint.containsKey(point.getId())) continue;
            List<PracticeRecord> attempts = study.attempts(studentId, course.getId(), point.getId());
            candidates.add(new PointState(point.getId(), attempts.isEmpty(), mastery.mastery(attempts)));
        }
        if (candidates.isEmpty()) return Optional.empty();
        candidates.sort(Comparator.comparing((PointState p) -> !p.unpractised).thenComparingDouble(p -> p.mastery));
        PointState weakest = candidates.get(0);
        Question chosen = pick(byPoint.get(weakest.pointId), difficultyFor(weakest.mastery), lastAsked.get(studentId));
        lastAsked.put(studentId, chosen.id());
        return Optional.of(chosen);
    }

    private Question pick(List<Question> pool, Difficulty target, String avoidId) {
        List<Question> fresh = pool.size() > 1 ? pool.stream().filter(q -> !q.id().equals(avoidId)).toList() : pool;
        int bestDistance = fresh.stream().mapToInt(q -> Math.abs(q.difficulty().ordinal() - target.ordinal())).min().orElse(0);
        List<Question> best = fresh.stream().filter(q -> Math.abs(q.difficulty().ordinal() - target.ordinal()) == bestDistance).toList();
        return best.get(random.nextInt(best.size()));
    }

    private record PointState(String pointId, boolean unpractised, double mastery) { }
}
