package edu.navigator.quiz;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import edu.navigator.i18n.InvalidInputException;
import edu.navigator.model.Course;
import edu.navigator.model.KnowledgePoint;
import edu.navigator.service.AiTutor;
import edu.navigator.service.CourseService;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Asks the AI for one new question as strict JSON, validates it like a teacher-written question
 * and saves it to the bank. Anything the model gets wrong is rejected instead of being stored.
 */
public final class QuestionGenerator {
    private final CourseService courses;
    private final QuestionRepository questions;

    public QuestionGenerator(CourseService courses, QuestionRepository questions) {
        this.courses = courses;
        this.questions = questions;
    }

    public Question generate(AiTutor tutor, String courseId, String pointId, Difficulty difficulty, QuestionType type) throws IOException {
        Course course = courses.find(courseId);
        KnowledgePoint point = courses.findPoint(course.getId(), pointId);
        String reply = tutor.answer(instructions(type, difficulty), context(course, point));
        Question question = parse(reply, course.getId(), point.getId(), difficulty, type);
        questions.save(QuestionFactory.toRecord(question, "ai:" + tutor.modelName()));
        return question;
    }

    static String instructions(QuestionType type, Difficulty difficulty) {
        String shape = switch (type) {
            case MULTIPLE_CHOICE -> "{\"prompt\":\"...\",\"options\":[\"...\",\"...\",\"...\",\"...\"],\"answer\":0,\"explanation\":\"...\"} where answer is the 0-based index of the one correct option";
            case TRUE_FALSE -> "{\"prompt\":\"a statement\",\"answer\":true,\"explanation\":\"...\"}";
            case SHORT_ANSWER -> "{\"prompt\":\"...\",\"keywords\":[\"...\",\"...\",\"...\"],\"explanation\":\"...\"} with 2 to 5 keywords a correct answer must contain";
        };
        return "Write one " + difficulty.name().toLowerCase(Locale.ROOT) + " " + type.name().toLowerCase(Locale.ROOT).replace('_', ' ')
                + " practice question about the knowledge point in the context. Reply with JSON only, no Markdown, exactly: " + shape;
    }

    private static String context(Course course, KnowledgePoint point) {
        return "Course: " + course.getTitle() + "\nKnowledge point: " + point.getTitle() + " - " + point.getDescription()
                + "\nAnswer language: English";
    }

    /** Package-private for tests: turns the model reply into a validated question. */
    static Question parse(String reply, String courseId, String pointId, Difficulty difficulty, QuestionType type) {
        JsonObject json = extractJson(reply);
        try {
            String id = "ai-" + UUID.randomUUID().toString().substring(0, 8);
            String prompt = json.get("prompt").getAsString();
            String explanation = json.has("explanation") ? json.get("explanation").getAsString() : "";
            QuestionRecord record = switch (type) {
                case MULTIPLE_CHOICE -> new QuestionRecord(id, courseId, pointId, type, prompt, difficulty, explanation,
                        strings(json.getAsJsonArray("options")), json.get("answer").getAsInt(), null, null, null);
                case TRUE_FALSE -> new QuestionRecord(id, courseId, pointId, type, prompt, difficulty, explanation,
                        null, null, json.get("answer").getAsBoolean(), null, null);
                case SHORT_ANSWER -> new QuestionRecord(id, courseId, pointId, type, prompt, difficulty, explanation,
                        null, null, null, strings(json.getAsJsonArray("keywords")), null);
            };
            return QuestionFactory.create(record);
        } catch (RuntimeException ex) {
            throw new InvalidInputException("quiz.generateInvalid");
        }
    }

    /** Accepts a bare JSON object or one wrapped in a ```json fence or extra text. */
    private static JsonObject extractJson(String reply) {
        if (reply == null) throw new InvalidInputException("quiz.generateInvalid");
        int start = reply.indexOf('{');
        int end = reply.lastIndexOf('}');
        if (start < 0 || end <= start) throw new InvalidInputException("quiz.generateInvalid");
        try {
            JsonElement element = JsonParser.parseString(reply.substring(start, end + 1));
            if (!element.isJsonObject()) throw new InvalidInputException("quiz.generateInvalid");
            return element.getAsJsonObject();
        } catch (RuntimeException ex) {
            throw new InvalidInputException("quiz.generateInvalid");
        }
    }

    private static List<String> strings(JsonArray array) {
        List<String> values = new ArrayList<>();
        for (JsonElement element : array) values.add(element.getAsString());
        return values;
    }
}
