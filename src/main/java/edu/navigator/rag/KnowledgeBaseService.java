package edu.navigator.rag;

import edu.navigator.i18n.InvalidInputException;
import edu.navigator.i18n.LocalizedIOException;
import edu.navigator.model.Course;
import edu.navigator.service.CourseService;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Imports course materials, stores them as chunks and searches them. */
public final class KnowledgeBaseService {
    public static final long MAX_FILE_BYTES = 20L * 1024 * 1024;
    private static final String[] SAMPLE_MATERIALS = {"comp603-oop-notes.md", "comp603-solid-notes.md"};

    private final CourseService courses;
    private final DocumentReaders readers;
    private final Chunker chunker;
    private final ChunkRepository chunks;
    private final DocumentRepository documents;
    private final Retriever retriever;

    public KnowledgeBaseService(CourseService courses, DocumentReaders readers, Chunker chunker,
                                ChunkRepository chunks, DocumentRepository documents, Retriever retriever) {
        this.courses = courses;
        this.readers = readers;
        this.chunker = chunker;
        this.chunks = chunks;
        this.documents = documents;
        this.retriever = retriever;
    }

    public Document importFile(String courseId, Path file) throws IOException {
        Course course = courses.find(courseId);
        if (file == null || !Files.isRegularFile(file)) throw new InvalidInputException("rag.fileMissing", file);
        if (Files.size(file) > MAX_FILE_BYTES) throw new InvalidInputException("rag.fileTooLarge", file.getFileName(), 20);
        DocumentReader reader = readers.forFile(file)
                .orElseThrow(() -> new InvalidInputException("rag.unsupported", file.getFileName()));
        String text;
        try {
            text = reader.read(file);
        } catch (IOException ex) {
            throw new LocalizedIOException(ex, "rag.readFailed", file.getFileName());
        }
        return store(course.getId(), file.getFileName().toString(), text);
    }

    /** Stores text that is already extracted (used for bundled materials). */
    public Document importText(String courseId, String fileName, String text) throws IOException {
        return store(courses.find(courseId).getId(), fileName, text);
    }

    public List<Document> documents(String courseId) throws IOException {
        String id = courses.find(courseId).getId();
        return documents.findAll().stream().filter(d -> d.courseId().equals(id))
                .sorted(Comparator.comparing(Document::importedAt)).toList();
    }

    public void delete(String documentId) throws IOException {
        if (documentId == null || documents.findAll().stream().noneMatch(d -> d.id().equals(documentId.trim()))) {
            throw new InvalidInputException("rag.documentNotFound", documentId);
        }
        chunks.deleteByDocument(documentId.trim());
        documents.delete(documentId.trim());
        retriever.invalidate();
    }

    public List<SearchHit> search(String courseId, String query, int k) throws IOException {
        if (query == null || query.isBlank()) throw new InvalidInputException("rag.queryBlank");
        return retriever.search(courses.find(courseId).getId(), query, k);
    }

    /** Demonstration content: imports the bundled COMP603 notes when the knowledge base is empty. */
    public boolean seedSampleMaterials() throws IOException {
        if (!documents.findAll().isEmpty()) return false;
        if (courses.listCourses().stream().noneMatch(c -> c.getId().equals("COMP603"))) return false;
        for (String name : SAMPLE_MATERIALS) {
            try (InputStream input = KnowledgeBaseService.class.getResourceAsStream("/sample-materials/" + name)) {
                if (input == null) continue;
                importText("COMP603", name, new String(input.readAllBytes(), StandardCharsets.UTF_8));
            }
        }
        return true;
    }

    private Document store(String courseId, String fileName, String text) throws IOException {
        List<String> parts = chunker.split(text);
        if (parts.isEmpty()) throw new InvalidInputException("rag.emptyText", fileName);
        String documentId = UUID.randomUUID().toString();
        List<Chunk> created = new ArrayList<>();
        for (int i = 0; i < parts.size(); i++) {
            created.add(new Chunk(documentId + ":" + i, courseId, documentId, fileName, i, parts.get(i)));
        }
        String title = fileName.contains(".") ? fileName.substring(0, fileName.lastIndexOf('.')) : fileName;
        Document document = new Document(documentId, courseId, title, fileName, created.size(), LocalDateTime.now());
        chunks.addAll(created);
        documents.save(document);
        retriever.invalidate();
        return document;
    }
}
