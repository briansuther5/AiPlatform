package com.aiplatform.governmentvalidation.pattern;

import java.util.Map;

/**
 * The data-driven rule of a pattern, stored as JSON in AI_ERROR_PATTERN.CONDITIONS.
 *
 * <pre>{"columns": {"PLAN": "77"}, "checks": {"PRACTICE_NOT_IN_OFFERING": "Y"}, "minMatchPct": 80}</pre>
 *
 * @param columns     grouping column values the group must have (all must be equal)
 * @param checks      named check results a policy must have to fit the pattern
 * @param minMatchPct share of the group's policies that must fit for the group to match
 */
public record PatternConditions(Map<String, String> columns, Map<String, String> checks, Integer minMatchPct) {

    public static final int DEFAULT_MIN_MATCH_PCT = 80;

    public PatternConditions {
        columns = columns == null ? Map.of() : Map.copyOf(columns);
        checks = checks == null ? Map.of() : Map.copyOf(checks);
        minMatchPct = minMatchPct == null ? DEFAULT_MIN_MATCH_PCT : minMatchPct;
    }

    /** Option A when true (checks prove it), Option B when false (plain columns, Claude must verify). */
    public boolean hasChecks() {
        return !checks.isEmpty();
    }
}
