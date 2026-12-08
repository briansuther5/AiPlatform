plugins {
    id("aiplatform.java-conventions")
}

description = "Tool authorization, data masking and auditing for AI agents."

dependencies {
    api(project(":ai-core"))
}
