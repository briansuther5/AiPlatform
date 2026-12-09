package com.aiplatform.governmentvalidation.pipeline;

import java.util.Map;
import java.util.stream.Collectors;

import com.aiplatform.governmentvalidation.job.InvestigationJob;
import com.aiplatform.governmentvalidation.job.PolicySample;
import com.aiplatform.governmentvalidation.pattern.ErrorPattern;
import com.aiplatform.governmentvalidation.pattern.PatternMatch;

import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** Formats a {@link BatchRunResult} as plain text, so a person can follow each step of a run. */
public final class BatchRunReport {

    private static final int MAX_OUTLIER_LINES = 10;

    private BatchRunReport() {
    }

    /**
     * @param result          the run
     * @param showPayloadFor  group id whose full Claude payload is printed as JSON, or {@code null}
     */
    public static String format(BatchRunResult result, String showPayloadFor) {
        StringBuilder out = new StringBuilder();
        out.append("%n=== Batch %s: %,d errors grouped into %d groups ===%n"
                .formatted(result.batchId(), result.totalErrors(), result.matches().size()));

        out.append("%n-- Known patterns --%n".formatted());
        for (ErrorPattern p : result.patterns()) {
            out.append("  %-6s rule %-7s %-10s seen %3d, confirmed %3d, overridden %2d  %s%n".formatted(
                    p.patternId(), p.errorCode(), p.status(), p.timesSeen(), p.timesConfirmed(),
                    p.timesOverridden(), p.name()));
        }

        out.append("%n-- 1-4. Groups, check roll-ups and matches --%n".formatted());
        for (PatternMatch m : result.matches()) {
            var g = m.group();
            out.append("  %-5s %-22s %4d errors / %4d policies  %s%n".formatted(
                    g.groupId(), g.groupKey(), g.errorCount(), g.policyCount(), describeMatch(m)));
            if (!m.checkYesPct().isEmpty()) {
                out.append("        checks: %s%n".formatted(m.checkYesPct().entrySet().stream()
                        .map(e -> "%s %.1f%% Y".formatted(e.getKey(), e.getValue()))
                        .collect(Collectors.joining(", "))));
            }
        }

        out.append("%n-- 5. Outliers --%n".formatted());
        for (InvestigationJob job : result.jobs()) {
            if (job.payload().outliers().isEmpty()) {
                continue;
            }
            out.append("  %s (pattern %s): %d policies don't fit%n".formatted(
                    job.groupId(), job.patternId(), job.payload().outliers().size()));
            var outliers = job.payload().outliers();
            for (PolicySample o : outliers.subList(0, Math.min(MAX_OUTLIER_LINES, outliers.size()))) {
                out.append("    %-10s county %s practice %s share %-7s %s  %s%n".formatted(
                        o.policyNumber(), o.countyCode(), o.practiceCode(), o.actualShare().stripTrailingZeros()
                                .toPlainString(), o.checkResults(),
                        o.alsoFits().isEmpty() ? "fits no known pattern" : "also fits " + o.alsoFits()));
            }
            if (outliers.size() > MAX_OUTLIER_LINES) {
                out.append("    ... and %d more%n".formatted(outliers.size() - MAX_OUTLIER_LINES));
            }
        }

        out.append("%n-- 6. Jobs handed off to Claude (stubbed) --%n".formatted());
        for (InvestigationJob job : result.jobs()) {
            out.append("  job %-3d %-11s %-5s pattern %-6s %d outliers, %d samples%n".formatted(
                    job.jobId(), job.jobType(), job.groupId(), job.patternId() == null ? "-" : job.patternId(),
                    job.payload().outliers().size(), job.payload().samples().size()));
        }
        Map<Object, Long> byType = result.jobs().stream()
                .collect(Collectors.groupingBy(InvestigationJob::jobType, Collectors.counting()));
        out.append("  Totals: %s%n".formatted(byType));

        if (showPayloadFor != null) {
            result.jobs().stream().filter(j -> j.groupId().equals(showPayloadFor)).findFirst().ifPresent(job -> {
                JsonMapper pretty = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();
                out.append("%n-- What Claude would receive for %s --%n%s%n".formatted(
                        showPayloadFor, pretty.writeValueAsString(job.payload())));
            });
        }
        return out.toString();
    }

    private static String describeMatch(PatternMatch m) {
        return switch (m.matchType()) {
            case PATTERN_MATCH -> "PATTERN_MATCH   %s %.1f%%, %d outliers -> VERIFY".formatted(
                    m.pattern().patternId(), m.matchPct(), m.outliers().size());
            case CANDIDATE_MATCH -> "CANDIDATE_MATCH %s (columns only) -> VERIFY".formatted(m.pattern().patternId());
            case NO_MATCH -> "NO_MATCH -> INVESTIGATE";
        };
    }
}
