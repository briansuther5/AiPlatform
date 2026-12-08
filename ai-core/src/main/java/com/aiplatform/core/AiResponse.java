package com.aiplatform.core;

/**
 * Result of a single agent run.
 *
 * <p>Placeholder: structured output, token usage and stop reason are added later.
 *
 * @param content the final text the agent produced
 */
public record AiResponse(String content) {
}
