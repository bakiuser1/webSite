package com.website.ai.agentlab.service;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.regex.Pattern;
import java.util.ArrayList;
import java.util.List;

/**
 * Agent Lab 的确定性教学嵌入模型。它让 VectorStore 在没有额外 Embedding API 配置时也能运行，
 * 后续可以替换为 OpenAiEmbeddingModel，而不改变检索链路。
 */
@Component
public class TeachingEmbeddingModel implements EmbeddingModel {

    private static final int DIMENSIONS = 128;
    private static final Pattern WORDS = Pattern.compile("[^\\p{L}\\p{Nd}]+", Pattern.UNICODE_CHARACTER_CLASS);

    @Override
    public float[] embed(Document document) {
        return embedText(document == null ? "" : document.getText());
    }

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<Embedding> embeddings = new ArrayList<>();
        List<String> instructions = request == null || request.getInstructions() == null
                ? List.of() : request.getInstructions();
        for (int index = 0; index < instructions.size(); index++) {
            embeddings.add(new Embedding(embedText(instructions.get(index)), index));
        }
        return new EmbeddingResponse(embeddings);
    }

    @Override
    public int dimensions() {
        return DIMENSIONS;
    }

    private float[] embedText(String text) {
        float[] vector = new float[DIMENSIONS];
        String normalized = text == null ? "" : text.toLowerCase(Locale.ROOT);
        for (String word : WORDS.split(normalized)) {
            if (word.isBlank()) {
                continue;
            }
            int hash = word.hashCode();
            vector[Math.floorMod(hash, DIMENSIONS)] += 1.0f;
            vector[Math.floorMod(hash * 31 + 17, DIMENSIONS)] += 0.35f;
        }
        float norm = 0.0f;
        for (float value : vector) {
            norm += value * value;
        }
        if (norm > 0.0f) {
            float scale = (float) (1.0 / Math.sqrt(norm));
            for (int index = 0; index < vector.length; index++) {
                vector[index] *= scale;
            }
        }
        return vector;
    }
}
