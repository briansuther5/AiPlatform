package com.aiplatform.governmentvalidation.pattern;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.aiplatform.governmentvalidation.enrichment.PolicyCheckResults;
import com.aiplatform.governmentvalidation.grouping.ErrorGroup;

class PatternMatcherTest {

    private final PatternMatcher matcher = new PatternMatcher();

    private static ErrorGroup group(String errorCode, String plan, List<Long> policyIds) {
        Map<String, String> columns = new LinkedHashMap<>();
        columns.put("ERROR_CODE", errorCode);
        columns.put("PLAN", plan);
        return new ErrorGroup("G-1", "B1", errorCode, columns, policyIds.size(), policyIds);
    }

    private static ErrorPattern pattern(String id, PatternStatus status, Map<String, String> columns,
                                        Map<String, String> checks, Integer minPct) {
        return new ErrorPattern(id, "100", id, new PatternConditions(columns, checks, minPct), "cause", "fix",
                status, 0, 0, 0);
    }

    @Test
    void checksBasedPatternMatchesAndReportsOutliersThatFitAnotherPattern() {
        PolicyCheckResults checks = new PolicyCheckResults();
        for (long id = 1; id <= 9; id++) {
            checks.put(id, "A", "Y");
            checks.put(id, "B", "N");
        }
        checks.put(10L, "A", "N");
        checks.put(10L, "B", "Y");

        var p1 = pattern("P-1", PatternStatus.CONFIRMED, Map.of(), Map.of("A", "Y"), 80);
        var p2 = pattern("P-2", PatternStatus.CONFIRMED, Map.of(), Map.of("B", "Y"), 80);

        PatternMatch match = matcher.match(group("100", "02", List.of(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L)),
                List.of(p1, p2), checks);

        assertThat(match.matchType()).isEqualTo(MatchType.PATTERN_MATCH);
        assertThat(match.pattern().patternId()).isEqualTo("P-1");
        assertThat(match.matchPct()).isEqualTo(90.0);
        assertThat(match.outliers()).singleElement().satisfies(o -> {
            assertThat(o.policyId()).isEqualTo(10L);
            assertThat(o.alsoFits()).containsExactly("P-2");
        });
        assertThat(match.checkYesPct()).containsEntry("A", 90.0).containsEntry("B", 10.0);
    }

    @Test
    void belowMinMatchPctIsNotAMatch() {
        PolicyCheckResults checks = new PolicyCheckResults();
        checks.put(1L, "A", "Y");
        checks.put(2L, "A", "N");

        var p1 = pattern("P-1", PatternStatus.CONFIRMED, Map.of(), Map.of("A", "Y"), 80);

        assertThat(matcher.match(group("100", "02", List.of(1L, 2L)), List.of(p1), checks).matchType())
                .isEqualTo(MatchType.NO_MATCH);
    }

    @Test
    void columnsOnlyPatternIsACandidateAndChecksBasedWins() {
        PolicyCheckResults checks = new PolicyCheckResults();
        checks.put(1L, "A", "Y");
        var candidate = pattern("P-C", PatternStatus.CONFIRMED, Map.of("PLAN", "77"), Map.of(), null);
        var proven = pattern("P-A", PatternStatus.DRAFT, Map.of(), Map.of("A", "Y"), null);

        assertThat(matcher.match(group("100", "77", List.of(1L)), List.of(candidate), checks).matchType())
                .isEqualTo(MatchType.CANDIDATE_MATCH);
        assertThat(matcher.match(group("100", "77", List.of(1L)), List.of(candidate, proven), checks)
                .pattern().patternId()).isEqualTo("P-A");
    }

    @Test
    void retiredWrongCodeAndWrongColumnPatternsAreIgnored() {
        PolicyCheckResults checks = new PolicyCheckResults();
        var retired = pattern("P-R", PatternStatus.RETIRED, Map.of(), Map.of(), null);
        var otherPlan = pattern("P-X", PatternStatus.CONFIRMED, Map.of("PLAN", "01"), Map.of(), null);
        var otherCode = new ErrorPattern("P-O", "999", "other", new PatternConditions(null, null, null), "c", "f",
                PatternStatus.CONFIRMED, 0, 0, 0);

        assertThat(matcher.match(group("100", "77", List.of(1L)), List.of(retired, otherPlan, otherCode), checks)
                .matchType()).isEqualTo(MatchType.NO_MATCH);
    }
}
