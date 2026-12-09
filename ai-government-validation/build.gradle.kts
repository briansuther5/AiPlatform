plugins {
    id("aiplatform.java-conventions")
}

description = "Government Validation Investigation Agent, the first business agent."

dependencies {
    implementation(project(":ai-core"))

    implementation(libs.spring.boot.starter.jdbc)
    implementation(libs.spring.boot.starter.jackson)

    testRuntimeOnly(libs.h2)
}
