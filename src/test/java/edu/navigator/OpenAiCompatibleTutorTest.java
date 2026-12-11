package edu.navigator;

import edu.navigator.service.OpenAiCompatibleTutor;
import org.junit.jupiter.api.Test;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OpenAiCompatibleTutorTest {
    @Test void requiresApiKeyBeforeNetworkUse() {
        assertThrows(IllegalArgumentException.class, () -> new OpenAiCompatibleTutor("deepseek", "https://example.test", "deepseek-v4.1", ""));
    }

    @Test void parsesFormattedJsonAndUnicodeUsingActualHttpTransport() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/chat/completions", exchange -> {
            String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(request.contains("Encapsulation"));
            assertTrue(request.contains("kimi-k3"));
            byte[] response = "{\n \"choices\": [{\"message\": {\"content\" : \"Hello \\u4e16\\u754c\\nJava\"}}]}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        try {
            var tutor = new OpenAiCompatibleTutor("k3", "http://127.0.0.1:" + server.getAddress().getPort(), "kimi-k3", "test-key");
            assertEquals("Hello 世界\nJava", tutor.answer("Explain Java", "Encapsulation"));
        } finally { server.stop(0); }
    }

    @Test void reportsAuthenticationFailureWithoutPrintingSecretOrBody() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/chat/completions", exchange -> {
            byte[] body = "sensitive-test-key".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(401, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            var tutor = new OpenAiCompatibleTutor("k3", "http://127.0.0.1:" + server.getAddress().getPort(), "kimi-k3", "sensitive-test-key");
            IOException error = assertThrows(IOException.class, () -> tutor.answer("Explain Java", ""));
            assertTrue(error.getMessage().contains("401"));
            assertTrue(!error.getMessage().contains("sensitive-test-key"));
        } finally { server.stop(0); }
    }
}
