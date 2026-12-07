package com.strrs.ai;

public interface LlmClient {

    String complete(String systemPrompt, String userPrompt);

    String providerName();

    String modelName();

    boolean isConfigured();
}
