package com.strrs.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

/**
 * Optional vision-based sign identification. Disabled by default so that the
 * project runs on low-end machines without any model or external service.
 * When enabled, the returned sign name is still resolved against the database.
 */
@Component
public class VisionSignClient {

    private static final Logger log = LoggerFactory.getLogger(VisionSignClient.class);

    private final boolean enabled;
    private final String provider;
    private final String apiKey;
    private final String model;
    private final String baseUrl;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public VisionSignClient(@Value("${strrs.sign.vision-enabled:false}") boolean enabled,
                            @Value("${strrs.ai.provider:openai}") String provider,
                            @Value("${strrs.ai.api-key:}") String apiKey,
                            @Value("${strrs.ai.model:gpt-4o-mini}") String model,
                            @Value("${strrs.ai.base-url:https://api.openai.com/v1}") String baseUrl,
                            @Value("${strrs.ai.timeout-seconds:20}") int timeoutSeconds,
                            ObjectMapper objectMapper) {
        this.enabled = enabled;
        this.provider = provider == null ? "openai" : provider.trim().toLowerCase();
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim();
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(java.time.Duration.ofSeconds(Math.min(timeoutSeconds, 10)));
        factory.setReadTimeout(java.time.Duration.ofSeconds(timeoutSeconds));
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    public boolean isAvailable() {
        return enabled && !apiKey.isBlank() && ("openai".equals(provider) || "gemini".equals(provider));
    }

    public Optional<String> identify(byte[] imageBytes, String contentType, List<String> candidateNames) {
        if (!isAvailable() || candidateNames.isEmpty()) {
            return Optional.empty();
        }
        try {
            String raw = "gemini".equals(provider)
                    ? callGemini(imageBytes, contentType, candidateNames)
                    : callOpenAi(imageBytes, contentType, candidateNames);
            String cleaned = stripCodeFences(raw).trim();
            return candidateNames.stream()
                    .filter(name -> cleaned.toLowerCase().contains(name.toLowerCase()))
                    .findFirst();
        } catch (Exception ex) {
            log.info("Optional vision sign recognition unavailable, using heuristic: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    private String callOpenAi(byte[] bytes, String contentType, List<String> candidates) throws IOException {
        String url = (baseUrl.isBlank() ? "https://api.openai.com/v1" : baseUrl) + "/chat/completions";
        String dataUrl = "data:" + contentType + ";base64," + Base64.getEncoder().encodeToString(bytes);
        String prompt = prompt(candidates);
        var body = java.util.Map.of(
                "model", model,
                "temperature", 0,
                "max_tokens", 30,
                "messages", List.of(
                        java.util.Map.of("role", "system", "content",
                                "You identify Indian traffic signs. Reply with exactly one sign name from the supplied list, nothing else."),
                        java.util.Map.of("role", "user", "content", List.of(
                                java.util.Map.of("type", "text", "text", prompt),
                                java.util.Map.of("type", "image_url", "image_url",
                                        java.util.Map.of("url", dataUrl, "detail", "low"))
                        ))
                )
        );
        String response = restClient.post()
                .uri(url)
                .header("Authorization", "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);
        JsonNode root = objectMapper.readTree(response == null ? "{}" : response);
        return root.path("choices").path(0).path("message").path("content").asText("");
    }

    private String callGemini(byte[] bytes, String contentType, List<String> candidates) throws IOException {
        String base = baseUrl.isBlank() || baseUrl.contains("openai")
                ? "https://generativelanguage.googleapis.com/v1beta"
                : baseUrl;
        String url = base + "/models/" + model + ":generateContent?key=" + apiKey;
        var body = java.util.Map.of(
                "contents", List.of(java.util.Map.of(
                        "parts", List.of(
                                java.util.Map.of("text",
                                        "You identify Indian traffic signs. Reply with exactly one sign name from the supplied list.\n"
                                                + prompt(candidates)),
                                java.util.Map.of("inline_data", java.util.Map.of(
                                        "mime_type", contentType,
                                        "data", Base64.getEncoder().encodeToString(bytes)
                                ))
                        )
                )),
                "generationConfig", java.util.Map.of("temperature", 0, "maxOutputTokens", 30)
        );
        String response = restClient.post()
                .uri(url)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);
        JsonNode root = objectMapper.readTree(response == null ? "{}" : response);
        return root.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText("");
    }

    private String prompt(List<String> candidates) {
        return "Choose the closest sign from this list and reply with only its exact name: "
                + String.join(" | ", candidates);
    }

    private String stripCodeFences(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("```json", "").replace("```", "").trim();
    }
}
