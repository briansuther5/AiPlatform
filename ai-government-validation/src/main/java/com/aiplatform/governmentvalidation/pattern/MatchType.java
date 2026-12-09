package com.aiplatform.governmentvalidation.pattern;

/** How a group relates to the known patterns. */
public enum MatchType {
    /** Option A: enough policies pass the pattern's checks. Claude verifies and reviews outliers. */
    PATTERN_MATCH,
    /** Option B: the group's columns fit a pattern that has no checks. Claude must verify the cause. */
    CANDIDATE_MATCH,
    /** No pattern fits. Claude investigates from scratch. */
    NO_MATCH
}
