package com.deepersonal.deepersonal.server.knowledge.application;

import java.util.List;

/**
 * Embedding vectors returned by the configured model.
 *
 * @param model model id
 * @param vectors vectors in input order
 */
public record EmbeddingResult(String model, List<double[]> vectors) {
}
