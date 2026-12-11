package edu.navigator.persistence;

import edu.navigator.auth.UserRepository;
import edu.navigator.graph.PrerequisiteRepository;
import edu.navigator.quiz.QuestionRepository;
import edu.navigator.rag.ChunkRepository;
import edu.navigator.rag.DocumentRepository;
import edu.navigator.repository.CourseRepository;
import edu.navigator.repository.HistoryRepository;
import edu.navigator.repository.PlanRepository;
import edu.navigator.repository.PracticeRepository;

/** Connects the existing storage interfaces to their Derby implementations. */
public record RepositorySet(CourseRepository courses, UserRepository users, PracticeRepository practice,
                            PlanRepository plans, HistoryRepository history, QuestionRepository questions,
                            PrerequisiteRepository prerequisites, DocumentRepository documents,
                            ChunkRepository chunks) {
    RepositorySet(DatabaseManager database) {
        this(new CourseDao(database), new UserDao(database), new PracticeDao(database), new PlanDao(database),
                new HistoryDao(database), new QuestionDao(database), new PrerequisiteDao(database),
                new DocumentDao(database), new ChunkDao(database));
    }
}

