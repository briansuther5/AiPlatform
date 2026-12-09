package com.aiplatform.governmentvalidation.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Placeholder until the Claude client exists: logs the job instead of sending it.
 * Swap this for the real dispatcher once the Claude client is built.
 */
@Component
public class StubInvestigationJobDispatcher implements InvestigationJobDispatcher {

    private static final Logger log = LoggerFactory.getLogger(StubInvestigationJobDispatcher.class);

    @Override
    public void dispatch(InvestigationJob job) {
        // TODO: send job.payload() to Claude through ai-core's AiAgent once the client is built.
        log.info("[stub] Would send {} job {} for {} {} to Claude", job.jobType(), job.jobId(), job.batchId(),
                job.groupId());
    }
}
