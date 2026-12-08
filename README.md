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

## Error grouping and pattern matching (government validation)

`ai-government-validation` turns a nightly batch of validation errors into a small number of jobs for
Claude. The tables and data are made up for now (H2 in memory, standing in for Oracle); the rule IDs
and messages are real, from RMA's 2027 D00001 PASS file.

1. **Group** (`ErrorGroupingService`): one generic SQL statement groups the batch's errors joined to
   policies, by columns configured per error code in `AI_GROUPING_CONFIG` (default: error code,
   crop year, state, commodity, plan). About 1,900 errors become 19 groups.
2. **Enrich** (`EnrichmentService`): named checks in `AI_ENRICHMENT_CHECK` (a SQL statement that
   returns Y/N per policy) run for the error codes they apply to. Results go to
   `AI_POLICY_CHECK_RESULT` and are rolled up per group as percentages.
3. **Match** (`PatternMatcher`): patterns in `AI_ERROR_PATTERN` hold their conditions as JSON
   (column values, check results, `minMatchPct`). A checks-based pattern gives a pattern match; a
   columns-only pattern gives a candidate match that Claude must verify. Retired patterns are ignored.
4. **Outliers**: policies in a matched group that fail the pattern's checks, with any other patterns
   they do fit.
5. **Jobs** (`InvestigationJobBuilder`): every group becomes a job, never skipped. Matched groups get
   a VERIFY job (pattern cause and fix, group summary, outliers and random samples); unmatched groups
   get an INVESTIGATE job. Jobs are saved to `AI_INVESTIGATION_JOB` and handed to
   `InvestigationJobDispatcher`, which is a logging stub until the Claude client exists.

Run `./gradlew :ai-application:bootRun` to see the demo report for batch `B20261208`, including
the full payload Claude would receive for group G-17. Set `aiplatform.demo.enabled=false` to turn
it off. The schema and seed data are in
`ai-government-validation/src/main/resources/db/gov-validation/`.
