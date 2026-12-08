plugins {
    id("aiplatform.java-conventions")
    alias(libs.plugins.spring.boot)
}

description = "Spring Boot application that wires the platform and its agents together."

dependencies {
    implementation(project(":ai-core"))
    implementation(project(":ai-security"))
    implementation(project(":ai-observability"))
    implementation(project(":ai-government-validation"))

    implementation(libs.spring.boot.starter)
}
