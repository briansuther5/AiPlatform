package com.aiplatform.core;

/**
 * Input to a single agent run.
 *
 * <p>Placeholder: fields such as correlation id and structured context are added later.
 *
 * @param userMessage the message that starts the agent run
 */
public record AiRequest(String userMessage) {
}
