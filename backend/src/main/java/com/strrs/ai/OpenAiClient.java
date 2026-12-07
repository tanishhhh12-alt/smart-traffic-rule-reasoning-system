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
public class OpenAiClient implements LlmClient {

    private final boolean configured;
    private final String apiKey;
    private final String model;
    private final String baseUrl;
    private final double temperature;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public OpenAiClient(@Value("${strrs.ai.provider:openai}") String provider,
                        @Value("${strrs.ai.api-key:}") String apiKey,
                        @Value("${strrs.ai.model:gpt-4o-mini}") String model,
                        @Value("${strrs.ai.base-url:https://api.openai.com/v1}") String baseUrl,
                        @Value("${strrs.ai.temperature:0.1}") double temperature,
                        @Value("${strrs.ai.timeout-seconds:20}") int timeoutSeconds,
                        ObjectMapper objectMapper) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;
        this.baseUrl = (baseUrl == null || baseUrl.isBlank()) ? "https://api.openai.com/v1" : baseUrl.trim();
        this.temperature = temperature;
        this.objectMapper = objectMapper;
        this.configured = "openai".equalsIgnoreCase(provider) && !this.apiKey.isBlank();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(java.time.Duration.ofSeconds(Math.min(timeoutSeconds, 10)));
        factory.setReadTimeout(java.time.Duration.ofSeconds(timeoutSeconds));
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public String complete(String systemPrompt, String userPrompt) {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("model", model);
        body.put("temperature", temperature);
        body.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt)
        ));
        if (baseUrl.contains("api.openai.com")) {
            body.put("response_format", Map.of("type", "json_object"));
        }
        String response = restClient.post()
                .uri(baseUrl + "/chat/completions")
                .header("Authorization", "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);
        try {
            JsonNode root = objectMapper.readTree(response == null ? "{}" : response);
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            if (content.isMissingNode() || content.isNull()) {
                throw new IllegalStateException("OpenAI returned no message content");
            }
            return content.asText();
        } catch (Exception ex) {
            throw new IllegalStateException("Could not read the OpenAI response", ex);
        }
    }

    @Override
    public String providerName() {
        return "openai";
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
