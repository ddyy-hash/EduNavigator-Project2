package edu.navigator;

import edu.navigator.i18n.InvalidInputException;
import edu.navigator.i18n.Language;
import edu.navigator.i18n.Messages;
import edu.navigator.model.Course;
import org.junit.jupiter.api.Test;
import java.util.Set;
import java.util.TreeSet;
import static org.junit.jupiter.api.Assertions.*;

class MessagesTest {
    @Test void englishAndChineseBundlesHaveExactlyTheSameKeys() {
        Set<String> en = new TreeSet<>(Messages.of(Language.EN).keys());
        Set<String> zh = new TreeSet<>(Messages.of(Language.ZH).keys());
        Set<String> missingInZh = new TreeSet<>(en); missingInZh.removeAll(zh);
        Set<String> extraInZh = new TreeSet<>(zh); extraInZh.removeAll(en);
        assertTrue(missingInZh.isEmpty(), "missing in zh: " + missingInZh);
        assertTrue(extraInZh.isEmpty(), "missing in en: " + extraInZh);
    }

    @Test void everyPatternFormatsInBothLanguages() {
        for (Language language : Language.values()) {
            Messages text = Messages.of(language);
            for (String key : text.keys()) assertDoesNotThrow(() -> text.get(key, "a", "b", "c", "d", "e", "f"), language + " " + key);
        }
    }

    @Test void errorsAreTranslatedButKeepEnglishGetMessage() {
        var error = new InvalidInputException("error.course.notFound", "XYZ");
        assertEquals("Course not found: XYZ", error.getMessage());
        assertEquals("找不到课程：XYZ", Messages.of(Language.ZH).describe(error));
        assertEquals("Keep the question within 4000 characters.", Messages.of(Language.EN).get("error.question.tooLong", 4000));
    }

    @Test void parsesLanguageNamesAndFallsBackToEnglishTitle() {
        assertEquals(Language.ZH, Language.parse("zh_CN").orElseThrow());
        assertEquals(Language.EN, Language.parse("English").orElseThrow());
        assertTrue(Language.parse("fr").isEmpty());
        Course course = new Course("C1", "Java");
        assertEquals("Java", course.titleIn(Language.ZH));
        course.setTitleZh("Java 编程");
        assertEquals("Java 编程", course.titleIn(Language.ZH));
        assertEquals("Java", course.titleIn(Language.EN));
    }
}
