package com.deepersonal.deepersonal.server.model.domain;

/**
 * Token usage reported by an upstream completion.
 *
 * @param promptTokens prompt tokens
 * @param completionTokens completion tokens
 * @param totalTokens total tokens
 */
public record TokenUsage(long promptTokens, long completionTokens, long totalTokens) {
}
