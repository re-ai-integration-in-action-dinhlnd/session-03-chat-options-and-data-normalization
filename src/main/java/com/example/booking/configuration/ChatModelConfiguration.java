package com.example.booking.configuration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaOptions;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;

/**
 * Configuration class supporting Hybrid Runtime LLM Switching.
 * Uses Spring Profiles to alternate between local runtime (Ollama) and cloud runtime (9Router/OpenAI API).
 */
@Configuration
public class ChatModelConfiguration {

    private static final Logger log = LoggerFactory.getLogger(ChatModelConfiguration.class);

    // ==========================================
    // LOCAL PROFILE: Ollama Runtime Configuration
    // ==========================================
    @Configuration
    @Profile("local")
    public static class LocalChatModelConfiguration {

        @Value("${spring.ai.ollama.base-url:}")
        private String baseUrl;

        @Value("${spring.ai.ollama.chat.options.model:}")
        private String modelName;

        @Value("${spring.ai.ollama.chat.options.temperature:}")
        private Double defaultTemperature;

        @Bean(name = {"chatModel", "customOllamaChatModel"})
        @Primary
        public ChatModel customOllamaChatModel() {
            log.info("Initializing Local Hybrid Profile using Ollama ChatModel at [{}] with model [{}]", baseUrl, modelName);
            
            OllamaApi ollamaApi = new OllamaApi(baseUrl);
            
            OllamaOptions defaultOptions = OllamaOptions.create()
                    .withModel(modelName)
                    .withTemperature(defaultTemperature != null ? defaultTemperature.floatValue() : 0.2f);

            return new OllamaChatModel(ollamaApi, defaultOptions);
        }
    }

    // ==========================================
    // CLOUD PROFILE: Google Gemini / GenAI Configuration (OpenAI Compatible)
    // ==========================================
    @Configuration
    @Profile("cloud")
    public static class CloudChatModelConfiguration {

        @Value("${spring.ai.openai.base-url:}")
        private String baseUrl;

        @Value("${spring.ai.openai.api-key:}")
        private String apiKey;

        @Value("${spring.ai.openai.chat.options.model:}")
        private String modelName;

        @Value("${spring.ai.openai.chat.options.temperature:}")
        private Double defaultTemperature;

        @Bean(name = {"chatModel", "customOpenAiChatModel"})
        @Primary
        public ChatModel customOpenAiChatModel() {
            log.info("Initializing Cloud Profile using OpenRouter at [{}] with model [{}]", baseUrl, modelName);
            
            OpenAiApi openAiApi = new OpenAiApi(baseUrl, apiKey);
            
            OpenAiChatOptions defaultOptions = OpenAiChatOptions.builder()
                    .withModel(modelName)
                    .withTemperature(defaultTemperature != null ? defaultTemperature.floatValue() : 0.5f)
                    .build();

            return new OpenAiChatModel(openAiApi, defaultOptions);
        }
    }

    /**
     * Exposes a unified ChatClient.Builder bean constructed from whichever ChatModel bean is active.
     * 
     * @param chatModel Active ChatModel bean (Ollama or OpenAI)
     * @return Configured ChatClient.Builder
     */
    @Bean
    public ChatClient.Builder chatClientBuilder(ChatModel chatModel) {
        log.info("Building unified ChatClient.Builder with active ChatModel implementation: {}", chatModel.getClass().getSimpleName());
        return ChatClient.builder(chatModel);
    }
}
