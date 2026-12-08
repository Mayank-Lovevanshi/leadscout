package com.major.lead_scout.service;

import com.major.lead_scout.entity.Company;
import com.major.lead_scout.entity.RagChunk;
import com.major.lead_scout.repository.RagChunkRepository;
import com.major.lead_scout.service.llm.LlmProviderRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

@Service
public class RagService {
    private final RagChunkRepository chunks;
    private final LlmProviderRegistry llmProviders;
    private final String provider;
    private final String apiKey;
    private final String baseUrl;
    private final String model;
    private final int dimensions;
    private final int timeoutMs;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public RagService(RagChunkRepository chunks, LlmProviderRegistry llmProviders,
                      @Value("${leadscout.embedding.provider:${leadscout.llm.provider:openai-compatible}}") String provider,
                      @Value("${leadscout.embedding.api-key:${leadscout.llm.api-key:}}") String apiKey,
                      @Value("${leadscout.embedding.base-url:}") String baseUrl,
                      @Value("${leadscout.embedding.model:}") String model,
                      @Value("${leadscout.embedding.dimensions:0}") int dimensions,
                      @Value("${leadscout.research.timeout-ms:8000}") int timeoutMs) {
        this.chunks = chunks;
        this.llmProviders = llmProviders;
        this.provider = provider;
        this.apiKey = apiKey;
        this.baseUrl = baseUrl;
        this.model = model;
        this.dimensions = dimensions;
        this.timeoutMs = timeoutMs;
    }

    public boolean isEnabled() {
        return apiKey != null && !apiKey.isBlank();
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void indexCompany(Company company) {
        if (!isEnabled()) return;
        String content = ((company.getDescription() == null ? "" : company.getDescription()) + " "
                + (company.getServices() == null ? "" : company.getServices())).trim();
        if (content.isBlank()) return;

        String profile = llmProviders.embeddingProfile(provider, baseUrl, model, dimensions);
        for (String chunkContent : chunkContent(content, 600)) {
            String hash = sha256(chunkContent);
            if (chunks.existsByCompanyAndEmbeddingProfileAndChunkHash(company, profile, hash)) continue;
            RagChunk chunk = new RagChunk(company.getOwner(), company,
                    profile, company.getSourceUrl() == null ? "" : company.getSourceUrl(),
                    chunkContent, hash);
            chunk.setEmbeddingJson(jsonMapper.writeValueAsString(
                    embed(chunkContent, "RETRIEVAL_DOCUMENT")));
            chunks.save(chunk);
        }
    }

    public List<RagResult> retrieve(Company company, String query, int limit) {
        if (!isEnabled()) {
            throw new IllegalStateException(
                    "Embeddings are not configured. Set EMBEDDING_API_KEY or LLM_API_KEY.");
        }
        String profile = llmProviders.embeddingProfile(provider, baseUrl, model, dimensions);
        List<RagChunk> companyChunks = chunks.findByCompanyAndEmbeddingProfile(company, profile).stream()
                .filter(chunk -> chunk.getEmbeddingJson() != null)
                .toList();
        if (companyChunks.isEmpty()) return List.of();

        double[] queryEmbedding = embed(query, "RETRIEVAL_QUERY");
        List<RagResult> ranked = new ArrayList<>();
        for (RagChunk chunk : companyChunks) {
            try {
                JsonNode node = jsonMapper.readTree(chunk.getEmbeddingJson());
                double[] vector = new double[node.size()];
                for (int i = 0; i < node.size(); i++) vector[i] = node.get(i).asDouble();
                ranked.add(new RagResult(cosineSimilarity(queryEmbedding, vector),
                        chunk.getContent(), chunk.getSourceUrl()));
            } catch (Exception ignored) {
                // Ignore corrupted vectors; they are not mixed across companies.
            }
        }
        ranked.sort((left, right) -> Double.compare(right.score(), left.score()));
        return ranked.size() <= limit ? ranked : ranked.subList(0, limit);
    }

    private double[] embed(String input, String taskType) {
        return llmProviders.embed(provider, apiKey, baseUrl, model, input,
                taskType, dimensions, timeoutMs);
    }

    private List<String> chunkContent(String content, int size) {
        List<String> chunks = new ArrayList<>();
        String normalized = content.replaceAll("\\s+", " ").trim();
        for (int start = 0; start < normalized.length(); start += size) {
            int end = Math.min(normalized.length(), start + size);
            chunks.add(normalized.substring(start, end));
        }
        return chunks;
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : bytes) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (Exception exception) {
            throw new IllegalStateException("Could not hash RAG chunk");
        }
    }

    private double cosineSimilarity(double[] left, double[] right) {
        if (left.length != right.length || left.length == 0) return -1;
        double dot = 0, leftNorm = 0, rightNorm = 0;
        for (int i = 0; i < left.length; i++) {
            dot += left[i] * right[i];
            leftNorm += left[i] * left[i];
            rightNorm += right[i] * right[i];
        }
        return dot / (Math.sqrt(leftNorm) * Math.sqrt(rightNorm));
    }

    public record RagResult(double score, String content, String sourceUrl) {}
}
