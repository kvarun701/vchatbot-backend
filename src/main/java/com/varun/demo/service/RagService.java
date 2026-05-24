package com.varun.demo.service;

import com.varun.demo.model.KnowledgeChunk;
import com.varun.demo.repository.KnowledgeChunkRepository;
import com.varun.demo.util.VectorMathUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class RagService {

    private final KnowledgeChunkRepository chunkRepository;
    private final OllamaClient ollamaClient;

    public RagService(KnowledgeChunkRepository chunkRepository, OllamaClient ollamaClient) {
        this.chunkRepository = chunkRepository;
        this.ollamaClient = ollamaClient;
    }

    /**
     * Ingests a new text document, breaks it down into overlapping chunks,
     * computes embeddings, and persists them into the MySQL database.
     */
    @Transactional
    public int ingestDocument(String title, String content) {
        if (content == null || content.trim().isEmpty()) {
            return 0;
        }

        // Standard sliding window chunker: 150 words per chunk, 30 words overlap
        List<String> chunks = chunkText(content, 150, 30);
        List<KnowledgeChunk> entitiesToSave = new ArrayList<>();

        for (String chunkText : chunks) {
            float[] embedding = ollamaClient.getEmbedding(chunkText);
            entitiesToSave.add(new KnowledgeChunk(title, chunkText, embedding));
        }

        chunkRepository.saveAll(entitiesToSave);
        return entitiesToSave.size();
    }

    /**
     * Finds the most relevant knowledge chunks in the database for the given user query.
     */
    public List<RetrievedChunkDto> retrieveRelevantContext(String query, int topK, double minThreshold) {
        float[] queryEmbedding = ollamaClient.getEmbedding(query);
        List<KnowledgeChunk> allChunks = chunkRepository.findAll();

        return allChunks.stream()
                .map(chunk -> {
                    double score = VectorMathUtils.cosineSimilarity(queryEmbedding, chunk.getEmbedding());
                    return new RetrievedChunkDto(chunk.getId(), chunk.getTitle(), chunk.getContent(), score);
                })
                .filter(dto -> dto.similarityScore() >= minThreshold)
                .sorted(Comparator.comparingDouble(RetrievedChunkDto::similarityScore).reversed())
                .limit(topK)
                .collect(Collectors.toList());
    }

    /**
     * Returns all chunks stored in the database.
     */
    public List<KnowledgeChunk> getAllChunks() {
        return chunkRepository.findAll();
    }

    /**
     * Deletes a specific knowledge chunk from the database.
     */
    @Transactional
    public boolean deleteChunk(Long id) {
        if (chunkRepository.existsById(id)) {
            chunkRepository.deleteById(id);
            return true;
        }
        return false;
    }

    /**
     * Clears all knowledge chunks from the database.
     */
    @Transactional
    public void deleteAllChunks() {
        chunkRepository.deleteAll();
    }

    /**
     * Text chunking algorithm based on word counts.
     */
    private List<String> chunkText(String text, int chunkSize, int overlap) {
        List<String> chunks = new ArrayList<>();
        String[] words = text.split("\\s+");

        if (words.length <= chunkSize) {
            chunks.add(text);
            return chunks;
        }

        int step = chunkSize - overlap;
        if (step <= 0) {
            step = chunkSize / 2; // Safeguard against weird overlap params
        }

        for (int i = 0; i < words.length; i += step) {
            int end = Math.min(i + chunkSize, words.length);
            StringBuilder chunkBuilder = new StringBuilder();
            for (int j = i; j < end; j++) {
                chunkBuilder.append(words[j]).append(" ");
            }
            chunks.add(chunkBuilder.toString().trim());

            if (end == words.length) {
                break;
            }
        }

        return chunks;
    }

    // --- Retrieved Context DTO ---
    public record RetrievedChunkDto(Long id, String title, String content, double similarityScore) {}
}
