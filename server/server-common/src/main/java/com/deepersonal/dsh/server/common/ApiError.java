package com.deepersonal.deepersonal.server.common;

/**
 * Stable error payload returned by server APIs.
 *
 * @param code stable machine-readable code
 * @param message operator-facing message
 * @param traceId request correlation id
 */
public record ApiError(String code, String message, String traceId) {
}
