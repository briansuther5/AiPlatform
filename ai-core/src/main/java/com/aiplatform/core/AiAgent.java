package com.aiplatform.core;

import java.util.List;

/**
 * Contract every business-specific agent implements.
 *
 * <p>The core platform runs agents through this interface and must not know about any
 * business domain (policies, actuarial data, government validation rules, and so on).
 */
public interface AiAgent {

    /** A stable, unique name for the agent, used in logs, audit records and configuration. */
    String getAgentName();

    /** The system prompt that frames every conversation this agent has with the model. */
    String getSystemPrompt();

    /** The tools the model may call while this agent runs. */
    List<AiTool> getTools();

    /** Runs the agent for a single request. */
    AiResponse execute(AiRequest request);
}
