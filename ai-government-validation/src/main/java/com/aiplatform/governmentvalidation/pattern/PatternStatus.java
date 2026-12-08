package com.aiplatform.governmentvalidation.pattern;

/** Lifecycle of a known pattern. Retired patterns are kept for history but never matched. */
public enum PatternStatus {
    /** Proposed (often by Claude) and not yet confirmed by a person. */
    DRAFT,
    /** Confirmed by a person; the preferred match. */
    CONFIRMED,
    /** No longer applies. */
    RETIRED
}
