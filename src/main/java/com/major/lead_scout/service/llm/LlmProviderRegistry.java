package com.major.lead_scout.service.llm;

import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class LlmProviderRegistry {
    private final Map<String, LlmProvider> providers;

    public LlmProviderRegistry(java.util.List<LlmProvider> providers) {
        this.providers = providers.stream()
                .collect(Collectors.toUnmodifiableMap(LlmProvider::id, Function.identity()));
    }

    public JsonNode generateJson(String providerId, String apiKey, String baseUrl, String model,
                                 String systemPrompt, String userPrompt, double temperature, int timeoutMs) {
        return resolve(providerId).generateJson(apiKey, baseUrl, model, systemPrompt,
                userPrompt, temperature, timeoutMs);
    }

    public double[] embed(String providerId, String apiKey, String baseUrl, String model,
                          String input, String taskType, int dimensions, int timeoutMs) {
        return resolve(providerId).embed(apiKey, baseUrl, model, input, taskType, dimensions, timeoutMs);
    }

    public String embeddingProfile(String providerId, String baseUrl, String model, int dimensions) {
        LlmProvider provider = resolve(providerId);
        String normalizedBase = baseUrl == null || baseUrl.isBlank()
                ? provider.defaultBaseUrl()
                : baseUrl.trim().replaceAll("/+$", "");
        String profile = provider.id() + "|" + normalizedBase + "|"
                + (model == null ? "" : model.trim()) + "|" + dimensions;
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(profile.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private LlmProvider resolve(String providerId) {
        String normalized = providerId == null ? "" : providerId.trim().toLowerCase(Locale.ROOT);
        if (normalized.equals("openai") || normalized.equals("openai_compatible")) {
            normalized = "openai-compatible";
        }
        LlmProvider provider = providers.get(normalized);
        if (provider == null) {
            throw new IllegalArgumentException(
                    "Unsupported LLM provider '" + providerId + "'. Supported providers: openai-compatible, gemini.");
        }
        return provider;
    }
}
