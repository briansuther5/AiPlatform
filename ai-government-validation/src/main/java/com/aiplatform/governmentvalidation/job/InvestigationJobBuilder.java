package com.aiplatform.governmentvalidation.job;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

import com.aiplatform.governmentvalidation.enrichment.EnrichmentCheck;
import com.aiplatform.governmentvalidation.enrichment.PolicyCheckResults;
import com.aiplatform.governmentvalidation.pattern.ErrorPattern;
import com.aiplatform.governmentvalidation.pattern.MatchType;
import com.aiplatform.governmentvalidation.pattern.Outlier;
import com.aiplatform.governmentvalidation.pattern.PatternMatch;

/**
 * Step 5: turns a matched or unmatched group into a job. Matched groups become VERIFY jobs with the
 * pattern, the outliers and a few random samples; unmatched groups become INVESTIGATE jobs.
 */
@Service
public class InvestigationJobBuilder {

    static final int MAX_OUTLIERS = 25;
    static final int SAMPLE_SIZE = 5;

    private final NamedParameterJdbcTemplate jdbc;

    public InvestigationJobBuilder(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public InvestigationJob build(PatternMatch match, PolicyCheckResults checkResults, List<EnrichmentCheck> checks) {
        var group = match.group();
        JobType type = match.matchType() == MatchType.NO_MATCH ? JobType.INVESTIGATE : JobType.VERIFY;

        // Random samples come from the policies that fit (or the whole group when nothing matched).
        // Seeded by batch and group, so a re-run picks the same samples.
        List<Long> pool = new ArrayList<>(type == JobType.VERIFY ? match.fittingPolicies() : group.policyIds());
        Collections.shuffle(pool, new Random((group.batchId() + group.groupId()).hashCode()));
        List<Long> sampleIds = pool.subList(0, Math.min(SAMPLE_SIZE, pool.size()));
        List<Outlier> outliers = match.outliers().subList(0, Math.min(MAX_OUTLIERS, match.outliers().size()));

        List<Long> idsToLoad = new ArrayList<>(sampleIds);
        outliers.forEach(o -> idsToLoad.add(o.policyId()));
        Map<Long, PolicySample> policies = loadPolicies(idsToLoad, checkResults);
        Map<Long, List<String>> alsoFits = outliers.stream()
                .collect(Collectors.toMap(Outlier::policyId, Outlier::alsoFits));

        Map<String, String> checkDescriptions = checks.stream()
                .collect(Collectors.toMap(EnrichmentCheck::name, EnrichmentCheck::description));
        List<JobPayload.CheckSummary> checkSummaries = match.checkYesPct().entrySet().stream()
                .map(e -> new JobPayload.CheckSummary(e.getKey(), checkDescriptions.get(e.getKey()), round(e.getValue())))
                .toList();

        JobPayload payload = new JobPayload(
                instructionsFor(match),
                group.errorCode(),
                ruleMessage(group.errorCode()),
                group.groupKey(),
                group.columns(),
                group.errorCount(),
                group.policyCount(),
                match.matchType(),
                round(match.matchPct()),
                checkSummaries,
                summarize(match.pattern()),
                outliers.stream().map(o -> withAlsoFits(policies.get(o.policyId()), alsoFits.get(o.policyId()))).toList(),
                sampleIds.stream().map(policies::get).toList());

        return new InvestigationJob(null, group.batchId(), group.groupId(), type,
                match.pattern() == null ? null : match.pattern().patternId(), payload);
    }

    private static String instructionsFor(PatternMatch match) {
        return switch (match.matchType()) {
            case PATTERN_MATCH -> "Pattern " + match.pattern().patternId() + " matched by its checks. Confirm it "
                    + "explains this group using the samples, then explain each outlier: does it fit another "
                    + "pattern (see alsoFits) or does it need its own cause?";
            case CANDIDATE_MATCH -> "Pattern " + match.pattern().patternId() + " matched on columns only, so it "
                    + "is unproven. Verify the cause from the policy data before accepting it, and suggest a "
                    + "check that would prove it next time.";
            case NO_MATCH -> "No known pattern fits this group. Find the root cause, suggest a fix, and propose "
                    + "a new pattern (conditions and any new check) for a person to confirm.";
        };
    }

    private static JobPayload.PatternSummary summarize(ErrorPattern p) {
        if (p == null) {
            return null;
        }
        return new JobPayload.PatternSummary(p.patternId(), p.name(), p.status().name(), p.rootCause(),
                p.suggestedFix(), p.timesSeen(), round(p.confirmationRate()));
    }

    private String ruleMessage(String errorCode) {
        return jdbc.queryForObject("SELECT MESSAGE FROM GOV_VALIDATION_RULE WHERE RULE_ID = :id",
                Map.of("id", errorCode), String.class);
    }

    private Map<Long, PolicySample> loadPolicies(List<Long> ids, PolicyCheckResults checkResults) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return jdbc.query("SELECT * FROM GOV_POLICY WHERE POLICY_ID IN (:ids)", Map.of("ids", ids),
                        (rs, i) -> new PolicySample(
                                rs.getLong("POLICY_ID"),
                                rs.getString("POLICY_NUMBER"),
                                rs.getString("COUNTY_CODE"),
                                rs.getString("PRACTICE_CODE"),
                                rs.getString("TYPE_CODE"),
                                rs.getBigDecimal("ACTUAL_SHARE"),
                                checkResults.forPolicy(rs.getLong("POLICY_ID")),
                                List.of()))
                .stream().collect(Collectors.toMap(PolicySample::policyId, Function.identity()));
    }

    private static PolicySample withAlsoFits(PolicySample s, List<String> alsoFits) {
        return new PolicySample(s.policyId(), s.policyNumber(), s.countyCode(), s.practiceCode(), s.typeCode(),
                s.actualShare(), s.checkResults(), alsoFits);
    }

    private static double round(double value) {
        return Math.round(value * 10) / 10.0;
    }
}
