package com.aiplatform.governmentvalidation.pipeline;

import java.util.List;

import com.aiplatform.governmentvalidation.job.InvestigationJob;
import com.aiplatform.governmentvalidation.pattern.ErrorPattern;
import com.aiplatform.governmentvalidation.pattern.PatternMatch;

/** What one pipeline run produced, for logging, the demo and tests. */
public record BatchRunResult(
        String batchId,
        int totalErrors,
        List<ErrorPattern> patterns,
        List<PatternMatch> matches,
        List<InvestigationJob> jobs) {
}
