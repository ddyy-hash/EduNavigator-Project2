package edu.navigator.rag;

import java.util.List;

/** Turns text into index terms. */
public interface Tokenizer {
    List<String> tokens(String text);
}
