package com.aiplatform.governmentvalidation.job;

import java.util.List;
import java.util.Map;

import com.aiplatform.governmentvalidation.pattern.MatchType;

/**
 * Everything Claude gets for one group: a summary and a handful of policies, never the whole batch.
 * Stored as JSON in AI_INVESTIGATION_JOB.PAYLOAD.
 */
public record JobPayload(
        String instructions,
        String errorCode,
        String ruleMessage,
        String groupKey,
        Map<String, String> groupColumns,
        int errorCount,
        int policyCount,
        MatchType matchType,
        double matchPct,
        List<CheckSummary> checks,
        PatternSummary pattern,
        List<PolicySample> outliers,
        List<PolicySample> samples) {

    /** A named check rolled up over the group. */
    public record CheckSummary(String name, String description, double yesPct) {
    }

    /** The matched pattern, with its health so Claude can weigh it. */
    public record PatternSummary(String patternId, String name, String status, String rootCause,
                                 String suggestedFix, int timesSeen, double confirmationRatePct) {
    }
}
