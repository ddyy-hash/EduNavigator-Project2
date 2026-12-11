package edu.navigator.ui;

import edu.navigator.auth.AuthService;
import edu.navigator.auth.Pbkdf2PasswordHasher;
import edu.navigator.graph.GraphService;
import edu.navigator.i18n.Language;
import edu.navigator.persistence.DatabaseManager;
import edu.navigator.quiz.AdaptiveSelector;
import edu.navigator.quiz.PracticeService;
import edu.navigator.quiz.QuestionGenerator;
import edu.navigator.quiz.RecencyWeightedMastery;
import edu.navigator.rag.Bm25Retriever;
import edu.navigator.rag.Chunker;
import edu.navigator.rag.Document;
import edu.navigator.rag.DocumentReaders;
import edu.navigator.rag.KnowledgeBaseService;
import edu.navigator.rag.MixedTokenizer;
import edu.navigator.rag.RagTutorService;
import edu.navigator.rag.RagAnswer;
import edu.navigator.repository.FileCourseRepository;
import edu.navigator.service.CourseService;
import edu.navigator.service.AiTutor;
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

record DesktopServices(DatabaseManager database, AppServices app) implements AutoCloseable {
    static DesktopServices open(Path data, Map<String, String> environment) throws IOException {
        var database = new DatabaseManager(data);
        try {
            var repos = database.repositories();
            var courses = new CourseService(repos.courses());
            var study = new StudyService(repos.practice(), courses);
            var auth = new AuthService(repos.users(), new Pbkdf2PasswordHasher());
            var mastery = new RecencyWeightedMastery();
            var practice = new PracticeService(repos.questions(),
                    new AdaptiveSelector(repos.questions(), courses, study, mastery, new Random()), study, courses, mastery);
            var materials = new KnowledgeBaseService(courses, DocumentReaders.standard(), new Chunker(),
                    repos.chunks(), repos.documents(), new Bm25Retriever(repos.chunks(), new MixedTokenizer()));
            var graph = new GraphService(courses, repos.prerequisites(), study);
            var app = new AppServices(courses, study, new PlanService(repos.plans(), courses),
                    new TutorService(courses, study, repos.history()),
                    new ProviderConfig(data.resolve("config.local.properties"), environment),
                    new SettingsStore(data.resolve("settings.properties")), auth, materials,
                    new RagTutorService(materials, courses), practice, new QuestionGenerator(courses, repos.questions()), graph);

            database.initializeOnce(() -> {
                if (courses.listCourses().isEmpty()) {
                    Path sample = Files.createTempFile("edunavigator-courses-", ".json");
                    try (var input = DesktopServices.class.getResourceAsStream("/sample-courses.json")) {
                        if (input == null) throw new IOException("Bundled courses are missing.");
                        Files.copy(input, sample, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        for (var course : new FileCourseRepository(sample).findAll()) repos.courses().save(course);
                    } finally {
                        Files.deleteIfExists(sample);
                    }
                }
                auth.seedDemoUsers();
                practice.seedSampleQuestions();
                materials.seedSampleMaterials();
                graph.seedSamplePrerequisites();
                return null;
            });
            return new DesktopServices(database, app);
        } catch (IOException | RuntimeException failure) {
            try {
                database.close();
            } catch (IOException closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw failure;
        }
    }

    RagAnswer askTutor(AiTutor tutor, String courseId, String question) throws IOException {
        var answer = app.ragTutor().answer(tutor, courseId, question, Language.EN);
        app.tutor().record(tutor, courseId, "RAG", question, answer.answer());
        return answer;
    }

    Document importMaterial(String courseId, Path source) throws IOException {
        return database.transaction(() -> app.knowledgeBase().importFile(courseId, source));
    }

    void deleteMaterial(String documentId) throws IOException {
        database.transaction(() -> {
            app.knowledgeBase().delete(documentId);
            return null;
        });
    }

    @Override public void close() throws IOException { database.close(); }
}

