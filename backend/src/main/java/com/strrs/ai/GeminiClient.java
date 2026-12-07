package com.strrs.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Component
public class GeminiClient implements LlmClient {

    private final boolean configured;
    private final String apiKey;
    private final String model;
    private final String baseUrl;
    private final double temperature;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public GeminiClient(@Value("${strrs.ai.provider:openai}") String provider,
                        @Value("${strrs.ai.api-key:}") String apiKey,
                        @Value("${strrs.ai.model:gpt-4o-mini}") String model,
                        @Value("${strrs.ai.base-url:https://api.openai.com/v1}") String baseUrl,
                        @Value("${strrs.ai.temperature:0.1}") double temperature,
                        @Value("${strrs.ai.timeout-seconds:20}") int timeoutSeconds,
                        ObjectMapper objectMapper) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;
        this.baseUrl = (baseUrl == null || baseUrl.isBlank() || baseUrl.contains("openai"))
                ? "https://generativelanguage.googleapis.com/v1beta"
                : baseUrl.trim();
        this.temperature = temperature;
        this.objectMapper = objectMapper;
        this.configured = "gemini".equalsIgnoreCase(provider) && !this.apiKey.isBlank();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(java.time.Duration.ofSeconds(Math.min(timeoutSeconds, 10)));
        factory.setReadTimeout(java.time.Duration.ofSeconds(timeoutSeconds));
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public String complete(String systemPrompt, String userPrompt) {
        Map<String, Object> body = Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", systemPrompt))),
                "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", userPrompt)))),
                "generationConfig", Map.of(
                        "temperature", temperature,
                        "responseMimeType", "application/json"
                )
        );
        String response = restClient.post()
                .uri(baseUrl + "/models/" + model + ":generateContent?key=" + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);
        try {
            JsonNode root = objectMapper.readTree(response == null ? "{}" : response);
            JsonNode parts = root.path("candidates").path(0).path("content").path("parts");
            if (parts.isMissingNode() || !parts.isArray() || parts.isEmpty()) {
                throw new IllegalStateException("Gemini returned no content");
            }
            return parts.path(0).path("text").asText();
        } catch (Exception ex) {
            throw new IllegalStateException("Could not read the Gemini response", ex);
        }
    }

    @Override
    public String providerName() {
        return "gemini";
    }

    @Override
    public String modelName() {
        return model;
    }

    @Override
    public boolean isConfigured() {
        return configured;
    }
}
