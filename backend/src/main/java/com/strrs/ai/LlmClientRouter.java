package com.strrs.ai;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
public class LlmClientRouter {

    private final List<LlmClient> clients;

    public LlmClientRouter(OpenAiClient openAiClient, GeminiClient geminiClient) {
        this.clients = List.of(openAiClient, geminiClient);
    }

    public Optional<LlmClient> active() {
        return clients.stream().filter(LlmClient::isConfigured).findFirst();
    }
}
