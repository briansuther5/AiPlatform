package com.aiplatform.core;

/**
 * A tool the model may ask the platform to run on an agent's behalf.
 *
 * <p>Placeholder: the input schema and invocation contract are added with the tool registry.
 */
public interface AiTool {

    /** The name the model uses to call this tool. */
    String getName();

    /** A plain-language description that tells the model when to use this tool. */
    String getDescription();
}
