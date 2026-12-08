package com.aiplatform.governmentvalidation.pattern;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.aiplatform.governmentvalidation.enrichment.PolicyCheckResults;
import com.aiplatform.governmentvalidation.grouping.ErrorGroup;

/**
 * Steps 3 and 4: the generic evaluator. It reads each pattern's conditions as data, so there is no
 * per-error-code logic here. Adding a pattern is a row in AI_ERROR_PATTERN.
 *
 * <p>Pure Java with no database access, so it is easy to unit test.
 */
@Component
public class PatternMatcher {

    // Best match first: checks-based beats columns-only, confirmed beats draft, then higher match %.
    private static final Comparator<Scored> BEST_FIRST = Comparator
            .comparing((Scored s) -> s.type() == MatchType.PATTERN_MATCH ? 0 : 1)
            .thenComparing(s -> s.pattern().status() == PatternStatus.CONFIRMED ? 0 : 1)
            .thenComparing(Scored::pct, Comparator.reverseOrder());

    public PatternMatch match(ErrorGroup group, List<ErrorPattern> patterns, PolicyCheckResults checks) {
        Map<String, Double> checkYesPct = checks.yesPercentages(group.policyIds());
        List<ErrorPattern> applicable = patterns.stream()
                .filter(p -> p.status() != PatternStatus.RETIRED)
                .filter(p -> p.errorCode().equals(group.errorCode()))
                .filter(p -> columnsMatch(p.conditions(), group))
                .toList();

        Optional<Scored> best = applicable.stream()
                .map(p -> score(p, group, checks))
                .flatMap(Optional::stream)
                .min(BEST_FIRST);

        if (best.isEmpty()) {
            return new PatternMatch(group, MatchType.NO_MATCH, null, 0, checkYesPct, List.of(), List.of());
        }
        Scored winner = best.get();
        if (winner.type() == MatchType.CANDIDATE_MATCH) {
            return new PatternMatch(group, MatchType.CANDIDATE_MATCH, winner.pattern(), 100, checkYesPct,
                    List.of(), group.policyIds());
        }

        List<Outlier> outliers = new ArrayList<>();
        List<Long> fitting = new ArrayList<>();
        for (Long policyId : group.policyIds()) {
            if (fits(winner.pattern().conditions(), policyId, checks)) {
                fitting.add(policyId);
            } else {
                List<String> alsoFits = applicable.stream()
                        .filter(p -> p != winner.pattern() && p.conditions().hasChecks())
                        .filter(p -> fits(p.conditions(), policyId, checks))
                        .map(ErrorPattern::patternId)
                        .toList();
                outliers.add(new Outlier(policyId, checks.forPolicy(policyId), alsoFits));
            }
        }
        return new PatternMatch(group, MatchType.PATTERN_MATCH, winner.pattern(), winner.pct(), checkYesPct,
                outliers, fitting);
    }

    private Optional<Scored> score(ErrorPattern pattern, ErrorGroup group, PolicyCheckResults checks) {
        PatternConditions conditions = pattern.conditions();
        if (!conditions.hasChecks()) {
            return Optional.of(new Scored(pattern, MatchType.CANDIDATE_MATCH, 100));
        }
        long fitting = group.policyIds().stream().filter(id -> fits(conditions, id, checks)).count();
        double pct = 100.0 * fitting / group.policyCount();
        return pct >= conditions.minMatchPct()
                ? Optional.of(new Scored(pattern, MatchType.PATTERN_MATCH, pct))
                : Optional.empty();
    }

    private static boolean columnsMatch(PatternConditions conditions, ErrorGroup group) {
        return conditions.columns().entrySet().stream()
                .allMatch(c -> c.getValue().equals(group.columns().get(c.getKey())));
    }

    private static boolean fits(PatternConditions conditions, long policyId, PolicyCheckResults checks) {
        return conditions.checks().entrySet().stream()
                .allMatch(c -> c.getValue().equals(checks.get(policyId, c.getKey())));
    }

    private record Scored(ErrorPattern pattern, MatchType type, double pct) {
    }
}
