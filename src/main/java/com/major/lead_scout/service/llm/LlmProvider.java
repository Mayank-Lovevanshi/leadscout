package com.major.lead_scout.service.llm;

import tools.jackson.databind.JsonNode;

public interface LlmProvider {
    String id();

    String defaultBaseUrl();

    JsonNode generateJson(String apiKey, String baseUrl, String model, String systemPrompt,
                          String userPrompt, double temperature, int timeoutMs);

    double[] embed(String apiKey, String baseUrl, String model, String input,
                   String taskType, int dimensions, int timeoutMs);
}
