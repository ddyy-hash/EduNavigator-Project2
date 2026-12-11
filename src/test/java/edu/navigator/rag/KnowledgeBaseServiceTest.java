package edu.navigator.rag;

import edu.navigator.i18n.InvalidInputException;
import edu.navigator.i18n.Language;
import edu.navigator.model.KnowledgePoint;
import edu.navigator.repository.FileCourseRepository;
import edu.navigator.service.AiTutor;
import edu.navigator.service.CourseService;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

class KnowledgeBaseServiceTest {
    @TempDir Path dir;
    private CourseService courses;

    @BeforeEach void setUp() throws Exception {
        courses = new CourseService(new FileCourseRepository(dir.resolve("courses.json")));
        courses.createCourse("COMP603", "Program Design");
        courses.addKnowledgePoint("COMP603", new KnowledgePoint("OOP", "OOP", ""));
    }

    private KnowledgeBaseService service() {
        ChunkRepository chunks = new FileChunkRepository(dir.resolve("chunks.json"));
        return new KnowledgeBaseService(courses, DocumentReaders.standard(), new Chunker(),
                chunks, new FileDocumentRepository(dir.resolve("documents.json")), new Bm25Retriever(chunks, new MixedTokenizer()));
    }

    private Path write(String name, String text) throws Exception {
        Path file = dir.resolve(name);
        Files.writeString(file, text);
        return file;
    }

    @Test void importsMarkdownAndFindsTheMatchingPassageFirst() throws Exception {
        var kb = service();
        kb.importFile("comp603", write("notes.md", "# Encapsulation\n\nPrivate fields protect object state.\n\n"
                + "# Polymorphism\n\nOverridden methods are chosen at run time by dynamic dispatch."));
        kb.importFile("COMP603", write("other.txt", "Normalization reduces update anomalies in relational tables."));
        var hits = kb.search("COMP603", "dynamic dispatch polymorphism", 3);
        assertFalse(hits.isEmpty());
        assertTrue(hits.get(0).chunk().text().contains("dynamic dispatch"));
        assertEquals("notes.md", hits.get(0).chunk().source());
    }

    @Test void returnsNothingForUnrelatedWords() throws Exception {
        var kb = service();
        kb.importFile("COMP603", write("notes.txt", "Encapsulation protects object state."));
        assertTrue(kb.search("COMP603", "volcano basalt", 3).isEmpty());
    }

    @Test void searchesChineseTextWithBigrams() throws Exception {
        var kb = service();
        kb.importFile("COMP603", write("zh.md", "封装保护对象的状态。\n\n多态让同一个调用在运行时有不同的行为。"));
        var hits = kb.search("COMP603", "什么是多态", 1);
        assertEquals(1, hits.size());
        assertTrue(hits.get(0).chunk().text().contains("多态"));
    }

    @Test void importsTheTextLayerOfAPdf() throws Exception {
        Path pdf = dir.resolve("lecture.pdf");
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                stream.beginText();
                stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                stream.newLineAtOffset(72, 700);
                stream.showText("The Liskov substitution principle keeps subclasses substitutable.");
                stream.endText();
            }
            document.save(pdf.toFile());
        }
        var kb = service();
        Document imported = kb.importFile("COMP603", pdf);
        assertEquals("lecture", imported.title());
        assertTrue(kb.search("COMP603", "Liskov substitution", 1).get(0).chunk().text().contains("substitutable"));
    }

    @Test void rejectsMissingUnsupportedAndEmptyFiles() throws Exception {
        var kb = service();
        assertEquals("rag.fileMissing", assertThrows(InvalidInputException.class, () -> kb.importFile("COMP603", dir.resolve("none.md"))).key());
        assertEquals("rag.unsupported", assertThrows(InvalidInputException.class, () -> kb.importFile("COMP603", write("slides.pptx", "x"))).key());
        assertEquals("rag.emptyText", assertThrows(InvalidInputException.class, () -> kb.importFile("COMP603", write("blank.txt", " \n\n "))).key());
        assertEquals("error.course.notFound", assertThrows(InvalidInputException.class, () -> kb.importFile("NOPE", write("a.txt", "text"))).key());
    }

    @Test void deletingADocumentRemovesItsChunksFromSearch() throws Exception {
        var kb = service();
        Document doc = kb.importFile("COMP603", write("notes.txt", "Encapsulation protects object state."));
        assertFalse(kb.search("COMP603", "encapsulation", 3).isEmpty());
        kb.delete(doc.id());
        assertTrue(kb.search("COMP603", "encapsulation", 3).isEmpty());
        assertTrue(kb.documents("COMP603").isEmpty());
        assertEquals("rag.documentNotFound", assertThrows(InvalidInputException.class, () -> kb.delete(doc.id())).key());
    }

    @Test void knowledgeBaseSurvivesARestart() throws Exception {
        service().importFile("COMP603", write("notes.txt", "Interfaces support dependency inversion."));
        var restarted = service();
        assertEquals(1, restarted.documents("COMP603").size());
        assertFalse(restarted.search("COMP603", "dependency inversion", 2).isEmpty());
    }

    @Test void seedsBundledNotesOnce() throws Exception {
        var kb = service();
        assertTrue(kb.seedSampleMaterials());
        assertFalse(kb.seedSampleMaterials());
        assertEquals(2, kb.documents("COMP603").size());
        assertTrue(kb.search("COMP603", "Liskov substitution", 1).get(0).chunk().source().contains("solid"));
    }

    @Test void tutorReceivesNumberedPassagesAndAnswerKeepsTheSources() throws Exception {
        var kb = service();
        kb.importFile("COMP603", write("notes.md", "Dependency inversion: depend on abstractions, not concrete classes."));
        AtomicReference<String> seen = new AtomicReference<>();
        AiTutor fake = new AiTutor() {
            public String answer(String question, String context) { seen.set(context); return "Depend on interfaces [1]."; }
            public String providerName() { return "test"; }
            public String modelName() { return "test-model"; }
        };
        RagAnswer answer = new RagTutorService(kb, courses).answer(fake, "COMP603", "What is dependency inversion?", Language.ZH);
        assertEquals("Depend on interfaces [1].", answer.answer());
        assertEquals(1, answer.sources().size());
        assertTrue(seen.get().contains("[1] notes.md#1"));
        assertTrue(seen.get().contains("Answer language: Simplified Chinese"));
    }

    @Test void tutorIsToldWhenNoMaterialMatches() throws Exception {
        AtomicReference<String> seen = new AtomicReference<>();
        AiTutor fake = new AiTutor() {
            public String answer(String question, String context) { seen.set(context); return "General answer."; }
            public String providerName() { return "test"; }
            public String modelName() { return "test-model"; }
        };
        RagAnswer answer = new RagTutorService(service(), courses).answer(fake, "COMP603", "What is a monad?", Language.EN);
        assertTrue(answer.sources().isEmpty());
        assertTrue(seen.get().contains("No course material matched"));
    }
}
