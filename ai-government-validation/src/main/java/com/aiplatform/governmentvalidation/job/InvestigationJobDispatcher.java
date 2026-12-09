package com.aiplatform.governmentvalidation.job;

/**
 * The hand-off point to Claude. The real implementation will build an {@code AiRequest} from the job
 * payload and run the Government Validation agent through ai-core.
 */
public interface InvestigationJobDispatcher {

    void dispatch(InvestigationJob job);
}
