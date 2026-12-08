# Enterprise AI Platform

A reusable platform for integrating Anthropic Claude into the company's application ecosystem.
Business-specific agents plug into a domain-agnostic core. The first agent investigates nightly
government policy validation errors.

## Modules

| Module | Purpose |
|---|---|
| `ai-core` | Domain-agnostic agent contract (`AiAgent`), and later the Claude client, tool registry and prompt management. Must never contain business knowledge. |
| `ai-security` | Tool authorization, data masking and auditing. |
| `ai-observability` | Request logging, token usage and cost tracking. |
| `ai-government-validation` | The Government Validation Investigation Agent and its read-only tools. |
| `ai-application` | Spring Boot application that wires the platform and agents together. |

Modules are logical boundaries inside one deployable application, not separate services.

## Building

Requires JDK 21. The Gradle wrapper downloads the right Gradle version.

```bash
./gradlew build                     # compile and test every module
./gradlew :ai-application:bootRun   # start the application
```

Shared build settings live in `buildSrc/src/main/kotlin/aiplatform.java-conventions.gradle.kts`,
and dependency versions in `gradle/libs.versions.toml`.
