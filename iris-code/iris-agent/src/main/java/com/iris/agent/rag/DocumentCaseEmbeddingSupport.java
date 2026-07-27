package com.iris.agent.rag;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;

import java.util.ArrayList;
import java.util.List;

/**
 * Thin holder so missing api-key does not break Spring context startup.
 */
public final class DocumentCaseEmbeddingSupport {
    private final EmbeddingModel model;

    private DocumentCaseEmbeddingSupport(EmbeddingModel model) {
        this.model = model;
    }

    public static DocumentCaseEmbeddingSupport of(EmbeddingModel model) {
        return new DocumentCaseEmbeddingSupport(model);
    }

    public static DocumentCaseEmbeddingSupport disabled() {
        return new DocumentCaseEmbeddingSupport(null);
    }

    public boolean isAvailable() {
        return model != null;
    }

    public float[] embedOne(String text) {
        if (model == null || text == null || text.isBlank()) {
            return null;
        }
        Response<Embedding> response = model.embed(text);
        return response.content().vector();
    }

    public List<float[]> embedAll(List<String> texts) {
        if (model == null || texts == null || texts.isEmpty()) {
            return List.of();
        }
        List<float[]> vectors = new ArrayList<>(texts.size());
        for (String text : texts) {
            Response<Embedding> response = model.embed(text);
            Embedding embedding = response.content();
            vectors.add(embedding.vector());
        }
        return vectors;
    }
}