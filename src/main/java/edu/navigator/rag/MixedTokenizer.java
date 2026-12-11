package edu.navigator.rag;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * English and Chinese tokenizer without a dictionary: ASCII words (2+ characters, stop words
 * removed) and, for runs of Chinese characters, overlapping character bigrams.
 */
public final class MixedTokenizer implements Tokenizer {
    private static final Set<String> STOP_WORDS = Set.of(
            "the", "a", "an", "and", "or", "of", "to", "in", "on", "for", "is", "are", "was", "were", "be", "by",
            "with", "as", "at", "it", "its", "this", "that", "these", "those", "from", "how", "what", "why", "which",
            "do", "does", "can", "you", "your", "we", "our", "they", "their", "not", "but", "if", "then", "so");

    @Override public List<String> tokens(String text) {
        List<String> tokens = new ArrayList<>();
        if (text == null) return tokens;
        String lower = text.toLowerCase(Locale.ROOT);
        StringBuilder word = new StringBuilder();
        StringBuilder han = new StringBuilder();
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (isHan(c)) {
                flushWord(word, tokens);
                han.append(c);
            } else if (Character.isLetterOrDigit(c) && c < 128) {
                flushHan(han, tokens);
                word.append(c);
            } else {
                flushWord(word, tokens);
                flushHan(han, tokens);
            }
        }
        flushWord(word, tokens);
        flushHan(han, tokens);
        return tokens;
    }

    private static boolean isHan(char c) {
        return Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN;
    }

    private static void flushWord(StringBuilder word, List<String> tokens) {
        if (word.length() >= 2 && !STOP_WORDS.contains(word.toString())) tokens.add(word.toString());
        word.setLength(0);
    }

    private static void flushHan(StringBuilder han, List<String> tokens) {
        if (han.length() == 1) tokens.add(han.toString());
        for (int i = 0; i + 1 < han.length(); i++) tokens.add(han.substring(i, i + 2));
        han.setLength(0);
    }
}
