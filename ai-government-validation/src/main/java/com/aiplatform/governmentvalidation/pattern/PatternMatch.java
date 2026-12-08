package com.aiplatform.governmentvalidation.pattern;

import java.util.List;
import java.util.Map;

import com.aiplatform.governmentvalidation.grouping.ErrorGroup;

/**
 * The result of matching one group.
 *
 * @param group           the group
 * @param matchType       pattern, candidate or none
 * @param pattern         the matched pattern, or {@code null} for {@link MatchType#NO_MATCH}
 * @param matchPct        share of the group's policies that fit the pattern's checks (100 for candidates)
 * @param checkYesPct     per check, the share of the group's policies that returned 'Y'
 * @param outliers        policies that don't fit the matched pattern
 * @param fittingPolicies policies that do fit (all of them for candidates)
 */
public record PatternMatch(
        ErrorGroup group,
        MatchType matchType,
        ErrorPattern pattern,
        double matchPct,
        Map<String, Double> checkYesPct,
        List<Outlier> outliers,
        List<Long> fittingPolicies) {
}
