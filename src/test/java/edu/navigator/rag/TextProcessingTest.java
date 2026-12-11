package edu.navigator.rag;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class TextProcessingTest {
    @Test void shortTextBecomesOneChunk() {
        assertEquals(List.of("Hello world."), new Chunker().split("  Hello world.  "));
        assertTrue(new Chunker().split(" \n\n ").isEmpty());
    }

    @Test void longTextIsSplitWithinSizeAndOverlaps() {
        String sentence = "Encapsulation keeps state private and exposes behaviour through methods. ";
        String text = sentence.repeat(40);
        List<String> chunks = new Chunker(800, 100).split(text);
        assertTrue(chunks.size() >= 3);
        for (String chunk : chunks) assertTrue(chunk.length() <= 800, "chunk too long: " + chunk.length());
        String tailOfFirst = chunks.get(0).substring(chunks.get(0).length() - 40);
        assertTrue(chunks.get(1).contains(tailOfFirst.strip()), "consecutive chunks overlap");
    }

    @Test void paragraphsAreKeptTogetherWhenTheyFit() {
        List<String> chunks = new Chunker(200, 20).split("First paragraph.\n\nSecond paragraph.");
        assertEquals(1, chunks.size());
        assertTrue(chunks.get(0).contains("First paragraph.\n\nSecond paragraph."));
    }

    @Test void englishTokensAreLowercasedWithoutStopWords() {
        assertEquals(List.of("polymorphism", "java", "oop2"), new MixedTokenizer().tokens("What is Polymorphism in Java? OOP2 a"));
    }

    @Test void chineseTextBecomesBigramsAndMixesWithEnglish() {
        assertEquals(List.of("多态", "态性", "java"), new MixedTokenizer().tokens("多态性 Java"));
        assertEquals(List.of("类"), new MixedTokenizer().tokens("类"));
    }
}
