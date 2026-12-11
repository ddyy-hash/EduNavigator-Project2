package edu.navigator.service;

import edu.navigator.i18n.InvalidInputException;
import edu.navigator.i18n.LocalizedIOException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.Map;

/** Calls K3 or DeepSeek through an OpenAI-compatible chat-completions API. */
public final class OpenAiCompatibleTutor implements AiTutor {
    private final String provider;
    private final String baseUrl;
    private final String model;
    private final String apiKey;
    private final HttpClient client;

    public OpenAiCompatibleTutor(String provider, String baseUrl, String model, String apiKey) {
        this.provider = require(provider, "provider");
        this.baseUrl = trimTrailingSlash(require(baseUrl, "base URL"));
        this.model = require(model, "model");
        this.apiKey = require(apiKey, "API key");
        this.client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    @Override public String answer(String question, String context) throws IOException {
        if (question == null || question.isBlank()) throw new InvalidInputException("error.question.blank");
        String system = "You are EduNavigator, a patient cross-course learning tutor. Use the supplied course context. "
                + "Explain concepts clearly and identify assumptions. Reply in the answer language named in the context, "
                + "or English if none is named.\nContext: " + (context == null ? "" : context);
        JsonObject payloadObject = new JsonObject();
        payloadObject.addProperty("model", model);
        payloadObject.addProperty("stream", false);
        // K3 always reasons and its reasoning shares the completion budget, so it needs more room.
        payloadObject.addProperty("max_tokens", provider.equals("k3") ? 16384 : 4096);
        if (provider.equals("k3")) payloadObject.addProperty("reasoning_effort", "low");
        else {
            JsonObject thinking = new JsonObject();
            thinking.addProperty("type", "disabled");
            payloadObject.add("thinking", thinking);
        }
        var messages = new com.google.gson.JsonArray();
        for (var entry : java.util.List.of(Map.entry("system", system), Map.entry("user", question.trim()))) {
            JsonObject message = new JsonObject();
            message.addProperty("role", entry.getKey());
            message.addProperty("content", entry.getValue());
            messages.add(message);
        }
        payloadObject.add("messages", messages);
        String payload = payloadObject.toString();
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions"))
                .timeout(Duration.ofSeconds(90))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload))
                .build();
        HttpResponse<String> response;
        try {
            response = client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new LocalizedIOException(ex, "error.ai.interrupted");
        } catch (IOException ex) {
            throw new LocalizedIOException(ex, "error.network", ex.getClass().getSimpleName());
        }
        if (response.statusCode() / 100 != 2) {
            String hint = switch (response.statusCode()) {
                case 401, 403 -> "error.http.auth";
                case 402, 429 -> "error.http.quota";
                case 400, 404 -> "error.http.model";
                default -> "error.http.unavailable";
            };
            throw new LocalizedIOException(hint, provider, response.statusCode());
        }
        return extractContent(response.body());
    }

    @Override public String providerName() { return provider; }
    @Override public String modelName() { return model; }

    private static String require(String value, String label) { if (value == null || value.isBlank()) throw new InvalidInputException("error.field.blank", label); return value.trim(); }
    private static String trimTrailingSlash(String value) { return value.replaceAll("/+$", ""); }
    private static String extractContent(String body) throws IOException {
        try {
            var choice = JsonParser.parseString(body).getAsJsonObject().getAsJsonArray("choices").get(0).getAsJsonObject();
            var content = choice.getAsJsonObject("message").get("content");
            if (content == null || content.isJsonNull() || content.getAsString().isBlank()) {
                throw new LocalizedIOException("error.ai.noAnswer");
            }
            if (choice.has("finish_reason") && "length".equals(choice.get("finish_reason").getAsString())) {
                throw new LocalizedIOException("error.ai.tooLong");
            }
            return content.getAsString();
        } catch (RuntimeException ex) {
            throw new LocalizedIOException(ex, "error.ai.invalid");
        }
    }
}
