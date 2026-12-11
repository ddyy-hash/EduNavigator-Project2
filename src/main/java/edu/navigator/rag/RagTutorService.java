package edu.navigator.rag;

import edu.navigator.i18n.InvalidInputException;
import edu.navigator.i18n.Language;
import edu.navigator.model.Course;
import edu.navigator.service.AiTutor;
import edu.navigator.service.CourseService;
import java.io.IOException;
import java.util.List;

/** Retrieval-augmented answers: the AI receives the best matching course passages and cites them as [n]. */
public final class RagTutorService {
    public static final int TOP_K = 4;
    private static final int MAX_PASSAGE = 1200;

    private final KnowledgeBaseService knowledgeBase;
    private final CourseService courses;

    public RagTutorService(KnowledgeBaseService knowledgeBase, CourseService courses) {
        this.knowledgeBase = knowledgeBase;
        this.courses = courses;
    }

    public RagAnswer answer(AiTutor tutor, String courseId, String question, Language language) throws IOException {
        if (question == null || question.isBlank()) throw new InvalidInputException("rag.queryBlank");
        if (question.length() > 4000) throw new InvalidInputException("rag.queryTooLong", 4000);
        Course course = courses.find(courseId);
        List<SearchHit> hits = knowledgeBase.search(course.getId(), question, TOP_K);
        String answer = tutor.answer(question, buildContext(course, hits, language));
        if (answer == null || answer.isBlank()) throw new InvalidInputException("rag.emptyAnswer");
        return new RagAnswer(answer, hits);
    }

    static String buildContext(Course course, List<SearchHit> hits, Language language) {
        StringBuilder context = new StringBuilder("Course: ").append(course.getTitle()).append(" [").append(course.getId()).append("]\n");
        if (hits.isEmpty()) {
            context.append("No course material matched this question. Say so briefly, then answer from general knowledge.\n");
        } else {
            context.append("Answer using the course passages below. Cite the passages you use as [1], [2] ... ")
                    .append("If they do not contain the answer, say so instead of inventing a citation.\n");
            for (int i = 0; i < hits.size(); i++) {
                Chunk chunk = hits.get(i).chunk();
                String text = chunk.text().length() > MAX_PASSAGE ? chunk.text().substring(0, MAX_PASSAGE) : chunk.text();
                context.append('[').append(i + 1).append("] ").append(chunk.label()).append('\n').append(text).append("\n\n");
            }
        }
        context.append("Answer language: ").append(language.nameForAi()).append('\n');
        return context.toString();
    }
}
