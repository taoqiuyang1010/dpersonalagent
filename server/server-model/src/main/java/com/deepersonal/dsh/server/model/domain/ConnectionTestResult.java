package com.deepersonal.deepersonal.server.model.domain;

/**
 * Provider connectivity check result.
 *
 * @param ok whether the upstream answered successfully
 * @param message safe status message
 * @param latencyMs elapsed milliseconds
 */
public record ConnectionTestResult(boolean ok, String message, long latencyMs) {
}
