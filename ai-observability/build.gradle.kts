plugins {
    id("aiplatform.java-conventions")
}

description = "Request logging, token usage and cost tracking for AI calls."

dependencies {
    api(project(":ai-core"))
}
