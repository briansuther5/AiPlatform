package com.aiplatform.governmentvalidation.job;

/**
 * A unit of work for Claude, one per group.
 *
 * @param jobId     database id, {@code null} until saved
 * @param patternId matched pattern, {@code null} for INVESTIGATE jobs
 */
public record InvestigationJob(Long jobId, String batchId, String groupId, JobType jobType, String patternId,
                               JobPayload payload) {

    public InvestigationJob withJobId(long id) {
        return new InvestigationJob(id, batchId, groupId, jobType, patternId, payload);
    }
}
