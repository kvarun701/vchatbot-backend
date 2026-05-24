package com.varun.demo.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import java.util.List;

@Service
public class OllamaClient {

    private final RestClient restClient;
    private final String modelName;

    public OllamaClient(
            @Value("${ollama.api.url:http://localhost:11434}") String ollamaUrl,
            @Value("${ollama.model.name:qwen2.5-coder:1.5b}") String modelName) {
        this.restClient = RestClient.builder().baseUrl(ollamaUrl).build();
        this.modelName = modelName;
    }

    /**
     * Generates an embedding vector for the provided text chunk.
     */
    public float[] getEmbedding(String text) {
        EmbeddingRequest request = new EmbeddingRequest(modelName, text);
        EmbeddingResponse response = restClient.post()
                .uri("/api/embeddings")
                .body(request)
                .retrieve()
                .body(EmbeddingResponse.class);

        if (response != null && response.embedding() != null) {
            return response.embedding();
        }
        throw new RuntimeException("Failed to generate embedding vector from local Ollama service.");
    }

    /**
     * Generates a chat completion given a list of messages.
     */
    public String getChatCompletion(List<ChatMessageDto> messages) {
        ChatRequest request = new ChatRequest(modelName, messages, false);
        ChatResponse response = restClient.post()
                .uri("/api/chat")
                .body(request)
                .retrieve()
                .body(ChatResponse.class);

        if (response != null && response.message() != null) {
            return response.message().content();
        }
        throw new RuntimeException("Failed to generate chat response from local Ollama service.");
    }

    // --- Data Transfer Objects (DTOs) ---

    public record ChatMessageDto(String role, String content) {}

    private record EmbeddingRequest(String model, String prompt) {}

    private record EmbeddingResponse(float[] embedding) {}

    private record ChatRequest(String model, List<ChatMessageDto> messages, boolean stream) {}

    private record ChatResponse(ChatMessageDto message) {}
}
