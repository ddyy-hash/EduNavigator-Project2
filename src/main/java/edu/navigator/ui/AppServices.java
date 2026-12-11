package edu.navigator.ui;

import edu.navigator.auth.AuthService;
import edu.navigator.auth.FileUserRepository;
import edu.navigator.auth.Pbkdf2PasswordHasher;
import edu.navigator.graph.FilePrerequisiteRepository;
import edu.navigator.graph.GraphService;
import edu.navigator.i18n.LocalizedIOException;
import edu.navigator.quiz.AdaptiveSelector;
import edu.navigator.quiz.FileQuestionRepository;
import edu.navigator.quiz.MasteryModel;
import edu.navigator.quiz.PracticeService;
import edu.navigator.quiz.QuestionGenerator;
import edu.navigator.quiz.RecencyWeightedMastery;
import edu.navigator.rag.Bm25Retriever;
import edu.navigator.rag.Chunker;
import edu.navigator.rag.DocumentReaders;
import edu.navigator.rag.FileChunkRepository;
import edu.navigator.rag.FileDocumentRepository;
import edu.navigator.rag.KnowledgeBaseService;
import edu.navigator.rag.MixedTokenizer;
import edu.navigator.rag.RagTutorService;
import edu.navigator.repository.FileCourseRepository;
import edu.navigator.repository.FileHistoryRepository;
import edu.navigator.repository.FilePlanRepository;
import edu.navigator.repository.FilePracticeRepository;
import edu.navigator.service.CourseService;
import edu.navigator.service.PlanService;
import edu.navigator.service.ProviderConfig;
import edu.navigator.service.SettingsStore;
import edu.navigator.service.StudyService;
import edu.navigator.service.TutorService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Random;

/**
 * Composition root: the only place that chooses concrete classes (JSON repositories, BM25, PBKDF2 ...).
 * Every service receives its collaborators through its constructor, so Project 2 can swap the file
 * repositories for Derby DAOs here without touching the services or the screens.
 */
record AppServices(CourseService courses, StudyService study, PlanService plans, TutorService tutor,
                   ProviderConfig providerConfig, SettingsStore settings, AuthService auth,
                   KnowledgeBaseService knowledgeBase, RagTutorService ragTutor,
                   PracticeService practice, QuestionGenerator generator, GraphService graph) {

    static AppServices create(Path dataDir, Map<String, String> environment) throws IOException {
        seedCourses(dataDir);
        var courses = new CourseService(new FileCourseRepository(dataDir.resolve("courses.json")));
        var study = new StudyService(new FilePracticeRepository(dataDir.resolve("practice.json")), courses);
        var plans = new PlanService(new FilePlanRepository(dataDir.resolve("plans.json")), courses);
        var tutor = new TutorService(courses, study, new FileHistoryRepository(dataDir.resolve("ai_history.json")));
        var providerConfig = new ProviderConfig(dataDir.resolve("config.local.properties"), environment);
        var settings = new SettingsStore(dataDir.resolve("settings.properties"));
        var auth = new AuthService(new FileUserRepository(dataDir.resolve(FileUserRepository.FILE_NAME)), new Pbkdf2PasswordHasher());

        var chunks = new FileChunkRepository(dataDir.resolve(FileChunkRepository.FILE_NAME));
        var knowledgeBase = new KnowledgeBaseService(courses, DocumentReaders.standard(), new Chunker(), chunks,
                new FileDocumentRepository(dataDir.resolve(FileDocumentRepository.FILE_NAME)), new Bm25Retriever(chunks, new MixedTokenizer()));
        var ragTutor = new RagTutorService(knowledgeBase, courses);

        var questions = new FileQuestionRepository(dataDir.resolve(FileQuestionRepository.FILE_NAME));
        MasteryModel mastery = new RecencyWeightedMastery();
        var practice = new PracticeService(questions, new AdaptiveSelector(questions, courses, study, mastery, new Random()),
                study, courses, mastery);
        var generator = new QuestionGenerator(courses, questions);
        var graph = new GraphService(courses, new FilePrerequisiteRepository(dataDir.resolve(FilePrerequisiteRepository.FILE_NAME)), study);

        // Demonstration content, created only when the corresponding data file is still empty.
        auth.seedDemoUsers();
        knowledgeBase.seedSampleMaterials();
        practice.seedSampleQuestions();
        graph.seedSamplePrerequisites();
        return new AppServices(courses, study, plans, tutor, providerConfig, settings, auth, knowledgeBase, ragTutor,
                practice, generator, graph);
    }

    private static void seedCourses(Path directory) throws IOException {
        Path courses = directory.resolve("courses.json");
        if (!Files.exists(courses)) {
            Files.createDirectories(directory);
            try (var input = AppServices.class.getResourceAsStream("/sample-courses.json")) {
                if (input == null) throw new LocalizedIOException("error.data.sample");
                Files.copy(input, courses);
            }
        }
    }
}
