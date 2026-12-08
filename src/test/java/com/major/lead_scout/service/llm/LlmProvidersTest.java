package com.major.lead_scout.service.llm;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class LlmProvidersTest {
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    void openAiCompatibleProviderParsesChatAndEmbeddingResponses() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions",
                exchange -> respond(exchange, "{\"choices\":[{\"message\":{\"content\":\"{\\\"ok\\\":true}\"}}]}"));
        server.createContext("/v1/embeddings",
                exchange -> respond(exchange, "{\"data\":[{\"embedding\":[0.25,0.75]}]}"));
        server.start();
        try {
            String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
            OpenAiCompatibleProvider provider = new OpenAiCompatibleProvider();
            var result = provider.generateJson("test-key", baseUrl, "test-model",
                    "system", "prompt", 0.2, 1000);
            double[] embedding = provider.embed("test-key", baseUrl, "test-embedding-model",
                    "text", "RETRIEVAL_DOCUMENT", 0, 1000);

            assertEquals(true, result.path("ok").asBoolean());
            assertArrayEquals(new double[]{0.25, 0.75}, embedding, 0.0001);
        } finally {
            server.stop(0);
        }
    }

    @Test
    void geminiProviderParsesNativeChatAndEmbeddingResponses() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1beta/models/gemini-test:generateContent",
                exchange -> respond(exchange,
                        "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"{\\\"ok\\\":true}\"}]}}]}"));
        server.createContext("/v1beta/models/gemini-embedding-test:embedContent",
                exchange -> respond(exchange, "{\"embedding\":{\"values\":[0.1,0.9]}}"));
        server.start();
        try {
            String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1beta";
            GeminiProvider provider = new GeminiProvider();
            var result = provider.generateJson("test-key", baseUrl, "gemini-test",
                    "system", "prompt", 0.2, 1000);
            double[] embedding = provider.embed("test-key", baseUrl, "gemini-embedding-test",
                    "text", "RETRIEVAL_DOCUMENT", 0, 1000);

            assertEquals(true, result.path("ok").asBoolean());
            assertArrayEquals(new double[]{0.1, 0.9}, embedding, 0.0001);
        } finally {
            server.stop(0);
        }
    }

    private void respond(HttpExchange exchange, String body) throws IOException {
        exchange.getRequestBody().readAllBytes();
        byte[] response = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, response.length);
        exchange.getResponseBody().write(response);
        exchange.close();
    }
}
