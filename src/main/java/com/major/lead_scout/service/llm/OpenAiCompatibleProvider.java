package com.major.lead_scout.service.llm;

import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class OpenAiCompatibleProvider implements LlmProvider {
    private static final String DEFAULT_BASE_URL = "https://api.openai.com/v1";
    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Override
    public String id() {
        return "openai-compatible";
    }

    @Override
    public String defaultBaseUrl() {
        return DEFAULT_BASE_URL;
    }

    @Override
    public JsonNode generateJson(String apiKey, String baseUrl, String model, String systemPrompt,
                                 String userPrompt, double temperature, int timeoutMs) {
        requireConfiguration(apiKey, model, "LLM_API_KEY", "LLM_MODEL");
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", model);
            body.put("temperature", temperature);
            body.put("messages", List.of(
                    Map.of("role", "system", "content", systemPrompt),
                    Map.of("role", "user", "content", userPrompt)));
            HttpRequest request = request(baseUrl, "/chat/completions", apiKey, body, timeoutMs);
            JsonNode root = jsonMapper.readTree(send(request, "LLM"));
            String content = root.path("choices").path(0).path("message").path("content").asText("");
            return parseJson(content, "LLM");
        } catch (IllegalStateException exception) {
            throw exception;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("LLM request was interrupted", exception);
        } catch (Exception exception) {
            throw new IllegalStateException("LLM request failed: " + exception.getClass().getSimpleName(), exception);
        }
    }

    @Override
    public double[] embed(String apiKey, String baseUrl, String model, String input,
                          String taskType, int dimensions, int timeoutMs) {
        requireConfiguration(apiKey, model, "EMBEDDING_API_KEY", "EMBEDDING_MODEL");
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", model);
            body.put("input", input);
            if (dimensions > 0) body.put("dimensions", dimensions);
            HttpRequest request = request(baseUrl, "/embeddings", apiKey, body, timeoutMs);
            JsonNode root = jsonMapper.readTree(send(request, "Embedding"));
            JsonNode values = root.path("data").path(0).path("embedding");
            return vector(values);
        } catch (IllegalStateException exception) {
            throw exception;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Embedding request was interrupted", exception);
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Embedding request failed: " + exception.getClass().getSimpleName(), exception);
        }
    }

    private HttpRequest request(String baseUrl, String path, String apiKey,
                                Map<String, Object> body, int timeoutMs) throws Exception {
        String base = baseUrl == null || baseUrl.isBlank() ? DEFAULT_BASE_URL : baseUrl;
        String url = base.replaceAll("/+$", "") + path;
        return HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofMillis(timeoutMs))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonMapper.writeValueAsString(body)))
                .build();
    }

    private String send(HttpRequest request, String operation) throws Exception {
        HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            String reason = response.statusCode() == 429 ? " (rate limit or quota exceeded)" : "";
            throw new IllegalStateException(operation + " provider returned HTTP "
                    + response.statusCode() + reason);
        }
        return response.body();
    }

    private JsonNode parseJson(String content, String operation) throws Exception {
        String json = content.replaceAll("^```(?:json)?\\s*", "").replaceAll("\\s*```$", "").trim();
        if (json.isBlank()) throw new IllegalStateException(operation + " provider returned empty output");
        return jsonMapper.readTree(json);
    }

    private double[] vector(JsonNode values) {
        if (!values.isArray() || values.isEmpty()) {
            throw new IllegalStateException("Embedding provider returned an invalid embedding response");
        }
        double[] vector = new double[values.size()];
        for (int i = 0; i < values.size(); i++) vector[i] = values.get(i).asDouble();
        return vector;
    }

    private void requireConfiguration(String apiKey, String model, String keySetting, String modelSetting) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("Set " + keySetting + " for the selected OpenAI-compatible provider.");
        }
        if (model == null || model.isBlank()) {
            throw new IllegalStateException("Set " + modelSetting + " for the selected OpenAI-compatible provider.");
        }
    }
}
