package com.aiplatform.governmentvalidation.job;

/** What Claude is asked to do with a group. Every group gets a job; none are skipped. */
public enum JobType {
    /** A pattern (or candidate) matched: confirm it, and explain the outliers. */
    VERIFY,
    /** Nothing matched: find the cause and propose a pattern. */
    INVESTIGATE
}
