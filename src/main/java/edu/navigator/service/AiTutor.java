package edu.navigator.service;

import java.io.IOException;

/** Provider-neutral boundary for the external AI tutor. */
public interface AiTutor {
    String answer(String question, String context) throws IOException;
    String providerName();
    String modelName();
}
