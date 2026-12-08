package com.aiplatform.governmentvalidation.pattern;

/** A known cause of an error code, with its fix and health statistics. */
public record ErrorPattern(
        String patternId,
        String errorCode,
        String name,
        PatternConditions conditions,
        String rootCause,
        String suggestedFix,
        PatternStatus status,
        int timesSeen,
        int timesConfirmed,
        int timesOverridden) {

    /** How often people agreed with this pattern when it was reviewed, or -1 if never reviewed. */
    public double confirmationRate() {
        int reviewed = timesConfirmed + timesOverridden;
        return reviewed == 0 ? -1 : 100.0 * timesConfirmed / reviewed;
    }
}
