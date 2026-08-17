package com.example.booking.controller;

import com.example.booking.dto.StreamRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaOptions;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

/**
 * Controller exposing Real-Time Streaming APIs (Server-Sent Events - text/event-stream)
 * with dynamic ChatOptions (temperature, maxTokens) compatible with both Ollama and OpenAI/9Router.
 */
@RestController
@RequestMapping("/api/v1/ai")
public class StreamAIController {

    private static final Logger log = LoggerFactory.getLogger(StreamAIController.class);

    private final ChatClient chatClient;
    private final ChatModel chatModel;

    @Value("${spring.ai.ollama.chat.options.model:}")    
    private String ollamaModel;

    @Value("${spring.ai.openai.chat.options.model:}")
    private String openAiModel;

    /**
     * Constructor Injection for ChatClient.Builder & ChatModel.
     */
    public StreamAIController(ChatClient.Builder chatClientBuilder, ChatModel chatModel) {
        this.chatClient = chatClientBuilder.build();
        this.chatModel = chatModel;
    }

    /**
     * SSE Streaming via GET method (suitable for standard EventSource in web browsers).
     * 
     * @param prompt User prompt query
     * @param temperature Dynamic temperature (0.0 to 1.0/2.0)
     * @param maxTokens Dynamic max tokens limit
     * @return Real-time stream of response text chunks (text/event-stream)
     */
    @GetMapping(value = "/stream", produces = { MediaType.TEXT_EVENT_STREAM_VALUE, MediaType.APPLICATION_JSON_VALUE })
    public Flux<String> streamGet(
            @RequestParam("prompt") String prompt,
            @RequestParam(value = "temperature", required = false, defaultValue = "0.5") Double temperature,
            @RequestParam(value = "maxTokens", required = false, defaultValue = "1000") Integer maxTokens) {

        log.info("Receiving GET SSE Stream Request. Temp: {}, MaxTokens: {}, Prompt: [{}]", 
                temperature, maxTokens, prompt);

        ChatOptions dynamicOptions = buildDynamicOptions(temperature, maxTokens);

        return chatClient.prompt()
                .user(prompt)
                .options(dynamicOptions)
                .stream()
                .content();
    }

    /**
     * SSE Streaming via POST method returning structured ServerSentEvent wrapper.
     * 
     * @param request StreamRequest containing prompt, temperature, maxTokens
     * @return Flux of ServerSentEvent<String>
     */
    @PostMapping(value = "/stream", produces = { MediaType.TEXT_EVENT_STREAM_VALUE, MediaType.APPLICATION_JSON_VALUE })
    public Flux<ServerSentEvent<String>> streamPost(
            @Valid @RequestBody(required = false) StreamRequest request,
            @RequestParam(value = "prompt", required = false) String promptParam,
            @RequestParam(value = "temperature", required = false) Double tempParam,
            @RequestParam(value = "maxTokens", required = false) Integer tokensParam) {

        String prompt = (request != null && request.prompt() != null && !request.prompt().isBlank()) 
                ? request.prompt() 
                : (promptParam != null && !promptParam.isBlank() ? promptParam : "Hello! Please provide a short greeting and summary.");

        double temp = (request != null && request.temperature() != null) 
                ? request.temperature() 
                : (tempParam != null ? tempParam : 0.5);

        int tokens = (request != null && request.maxTokens() != null) 
                ? request.maxTokens() 
                : (tokensParam != null ? tokensParam : 1000);

        log.info("Receiving POST SSE Stream Request. Temp: {}, MaxTokens: {}, Prompt: [{}]",
                temp, tokens, prompt);

        ChatOptions dynamicOptions = buildDynamicOptions(temp, tokens);

        return chatClient.prompt()
                .user(prompt)
                .options(dynamicOptions)
                .stream()
                .content()
                .map(chunk -> ServerSentEvent.<String>builder()
                        .data(chunk)
                        .event("message")
                        .build());
    }

    /**
     * Helper method to construct dynamic ChatOptions based on active LLM runtime.
     * Ensures model name is explicitly specified so Ollama/OpenAI API calls do not fail with null model name.
     */
    private ChatOptions buildDynamicOptions(Double temperature, Integer maxTokens) {
        float tempFloat = temperature != null ? temperature.floatValue() : 0.5f;
        int tokenLimit = maxTokens != null ? maxTokens : 1000;

        if (chatModel instanceof OllamaChatModel) {
            log.debug("Building OllamaOptions for Local runtime with model [{}]", ollamaModel);
            return OllamaOptions.create()
                    .withModel(ollamaModel)
                    .withTemperature(tempFloat)
                    .withNumPredict(tokenLimit);
        } else {
            log.debug("Building OpenAiChatOptions for Cloud runtime (OpenRouter) with model [{}]", openAiModel);
            return OpenAiChatOptions.builder()
                    .withModel(openAiModel)
                    .withTemperature(tempFloat)
                    .withMaxTokens(tokenLimit)
                    .build();
        }
    }
}
