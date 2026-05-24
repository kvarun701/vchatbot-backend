package com.varun.demo.service;

import com.varun.demo.model.ChatMessage;
import com.varun.demo.repository.ChatMessageRepository;
import com.varun.demo.service.OllamaClient.ChatMessageDto;
import com.varun.demo.service.RagService.RetrievedChunkDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class ChatService {

    private final ChatMessageRepository chatMessageRepository;
    private final RagService ragService;
    private final OllamaClient ollamaClient;

    public ChatService(ChatMessageRepository chatMessageRepository, RagService ragService, OllamaClient ollamaClient) {
        this.chatMessageRepository = chatMessageRepository;
        this.ragService = ragService;
        this.ollamaClient = ollamaClient;
    }

    /**
     * Executes RAG chatbot flow: retrieves relevant context, fetches chat history,
     * structures system/user prompts, queries local Ollama model, and persists history.
     */
    @Transactional
    public ChatResponseDto processChatMessage(String userQuery, String sessionId) {
        long startTime = System.currentTimeMillis();

        // 1. Retrieve context chunks from the database
        long retrievalStart = System.currentTimeMillis();
        List<RetrievedChunkDto> retrievedChunks = ragService.retrieveRelevantContext(userQuery, 3, 0.35);
        long retrievalTime = System.currentTimeMillis() - retrievalStart;

        // 2. Load conversational history for this session
        List<ChatMessage> history = chatMessageRepository.findBySessionIdOrderByTimestampAsc(sessionId);

        // 3. Construct System Prompt injecting retrieved context chunks
        String systemPrompt = constructSystemPrompt(retrievedChunks);

        // 4. Assemble the DTO list for Ollama Chat API
        List<ChatMessageDto> messagesDto = new ArrayList<>();
        messagesDto.add(new ChatMessageDto("system", systemPrompt));

        // Inject conversation history (limit to last 10 messages for context window space)
        int historyStartIndex = Math.max(0, history.size() - 10);
        for (int i = historyStartIndex; i < history.size(); i++) {
            ChatMessage msg = history.get(i);
            messagesDto.add(new ChatMessageDto(
                msg.getSender().toLowerCase(), 
                msg.getContent()
            ));
        }

        // Add the current user query
        messagesDto.add(new ChatMessageDto("user", userQuery));

        // 5. Generate completion via Local LLM
        long generationStart = System.currentTimeMillis();
        String aiResponse = ollamaClient.getChatCompletion(messagesDto);
        long generationTime = System.currentTimeMillis() - generationStart;

        // 6. Save current conversation interaction to the database
        chatMessageRepository.save(new ChatMessage(sessionId, "USER", userQuery));
        chatMessageRepository.save(new ChatMessage(sessionId, "ASSISTANT", aiResponse));

        long totalTime = System.currentTimeMillis() - startTime;

        // 7. Package and return the response
        ChatMetricsDto metrics = new ChatMetricsDto(retrievalTime, generationTime, totalTime);
        return new ChatResponseDto(aiResponse, sessionId, retrievedChunks, metrics);
    }

    /**
     * Constructs a distinct system prompt incorporating semantic context.
     */
    private String constructSystemPrompt(List<RetrievedChunkDto> chunks) {
        StringBuilder sb = new StringBuilder();
        sb.append("You are a helpful, professional, and knowledgeable AI assistant.\n");
        sb.append("Provide a concise and accurate response to the user's query.\n");
        sb.append("You have access to a verified local knowledge base. Use the provided context below to answer.\n");
        sb.append("If the context does not contain the answer, use your general knowledge but make it clear that the response was synthesized from general knowledge and not the verified database.\n\n");
        sb.append("--- VERIFIED KNOWLEDGE BASE CONTEXT ---\n");

        if (chunks.isEmpty()) {
            sb.append("[No specific matching context found in the database. Rely on general instructions.]\n");
        } else {
            for (int i = 0; i < chunks.size(); i++) {
                RetrievedChunkDto chunk = chunks.get(i);
                sb.append(String.format("Source Document [%d]: %s\n", i + 1, chunk.title()));
                sb.append(String.format("Content: %s\n\n", chunk.content()));
            }
        }
        sb.append("---------------------------------------\n");

        return sb.toString();
    }

    // --- Output DTOs ---

    public record ChatResponseDto(
        String response, 
        String sessionId, 
        List<RetrievedChunkDto> retrievedChunks,
        ChatMetricsDto metrics
    ) {}

    public record ChatMetricsDto(
        long retrievalTimeMs, 
        long generationTimeMs, 
        long totalExecutionTimeMs
    ) {}
}
