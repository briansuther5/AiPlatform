package com.aiplatform.governmentvalidation.job;

import java.util.Map;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import tools.jackson.databind.json.JsonMapper;

/** Saves jobs to AI_INVESTIGATION_JOB with status PENDING. */
@Repository
public class InvestigationJobRepository {

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonMapper json;

    public InvestigationJobRepository(NamedParameterJdbcTemplate jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public InvestigationJob save(InvestigationJob job) {
        var keys = new GeneratedKeyHolder();
        jdbc.update("""
                INSERT INTO AI_INVESTIGATION_JOB (BATCH_ID, GROUP_ID, JOB_TYPE, PATTERN_ID, STATUS, PAYLOAD)
                VALUES (:batchId, :groupId, :jobType, :patternId, 'PENDING', :payload)
                """, new MapSqlParameterSource()
                .addValue("batchId", job.batchId())
                .addValue("groupId", job.groupId())
                .addValue("jobType", job.jobType().name())
                .addValue("patternId", job.patternId())
                .addValue("payload", json.writeValueAsString(job.payload())), keys, new String[] {"JOB_ID"});
        return job.withJobId(keys.getKey().longValue());
    }

    public void deleteBatch(String batchId) {
        jdbc.update("DELETE FROM AI_INVESTIGATION_JOB WHERE BATCH_ID = :batchId", Map.of("batchId", batchId));
    }
}
