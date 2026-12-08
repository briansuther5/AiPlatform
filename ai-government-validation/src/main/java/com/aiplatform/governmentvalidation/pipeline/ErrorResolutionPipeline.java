package com.aiplatform.governmentvalidation.pipeline;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

import com.aiplatform.governmentvalidation.enrichment.EnrichmentCheck;
import com.aiplatform.governmentvalidation.enrichment.EnrichmentService;
import com.aiplatform.governmentvalidation.enrichment.PolicyCheckResults;
import com.aiplatform.governmentvalidation.grouping.ErrorGroup;
import com.aiplatform.governmentvalidation.grouping.ErrorGroupingService;
import com.aiplatform.governmentvalidation.job.InvestigationJob;
import com.aiplatform.governmentvalidation.job.InvestigationJobBuilder;
import com.aiplatform.governmentvalidation.job.InvestigationJobDispatcher;
import com.aiplatform.governmentvalidation.job.InvestigationJobRepository;
import com.aiplatform.governmentvalidation.pattern.ErrorPattern;
import com.aiplatform.governmentvalidation.pattern.PatternMatch;
import com.aiplatform.governmentvalidation.pattern.PatternMatcher;
import com.aiplatform.governmentvalidation.pattern.PatternRepository;

import tools.jackson.databind.json.JsonMapper;

/**
 * Runs the nightly flow for one batch: group, enrich, match, find outliers, build jobs, hand off.
 * Every group becomes a job, so Claude sees all of them, including ones a known pattern explains.
 */
@Service
public class ErrorResolutionPipeline {

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonMapper json;
    private final ErrorGroupingService grouping;
    private final EnrichmentService enrichment;
    private final PatternRepository patterns;
    private final PatternMatcher matcher;
    private final InvestigationJobBuilder jobBuilder;
    private final InvestigationJobRepository jobs;
    private final InvestigationJobDispatcher dispatcher;

    public ErrorResolutionPipeline(NamedParameterJdbcTemplate jdbc, JsonMapper json, ErrorGroupingService grouping,
                                   EnrichmentService enrichment, PatternRepository patterns, PatternMatcher matcher,
                                   InvestigationJobBuilder jobBuilder, InvestigationJobRepository jobs,
                                   InvestigationJobDispatcher dispatcher) {
        this.jdbc = jdbc;
        this.json = json;
        this.grouping = grouping;
        this.enrichment = enrichment;
        this.patterns = patterns;
        this.matcher = matcher;
        this.jobBuilder = jobBuilder;
        this.jobs = jobs;
        this.dispatcher = dispatcher;
    }

    public BatchRunResult run(String batchId) {
        // 1. Group
        List<ErrorGroup> groups = grouping.groupBatch(batchId);
        List<String> errorCodes = groups.stream().map(ErrorGroup::errorCode).distinct().toList();

        // 2. Enrich
        List<EnrichmentCheck> checks = enrichment.loadChecks();
        PolicyCheckResults checkResults = enrichment.runChecks(batchId, errorCodes, checks);

        // 3 and 4. Match, and find outliers
        List<ErrorPattern> knownPatterns = patterns.findAll();
        List<PatternMatch> matches = groups.stream()
                .map(g -> matcher.match(g, knownPatterns, checkResults))
                .toList();

        // 5. Build, save and hand off one job per group
        clearPreviousRun(batchId);
        List<InvestigationJob> created = new ArrayList<>();
        for (PatternMatch match : matches) {
            saveGroup(match);
            if (match.pattern() != null) {
                patterns.recordSeen(match.pattern().patternId(), batchId);
            }
            InvestigationJob job = jobs.save(jobBuilder.build(match, checkResults, checks));
            dispatcher.dispatch(job);
            created.add(job);
        }

        int totalErrors = groups.stream().mapToInt(ErrorGroup::errorCount).sum();
        return new BatchRunResult(batchId, totalErrors, knownPatterns, matches, created);
    }

    private void clearPreviousRun(String batchId) {
        jdbc.update("DELETE FROM AI_ERROR_GROUP WHERE BATCH_ID = :batchId", Map.of("batchId", batchId));
        jobs.deleteBatch(batchId);
    }

    private void saveGroup(PatternMatch match) {
        ErrorGroup g = match.group();
        jdbc.update("""
                INSERT INTO AI_ERROR_GROUP (BATCH_ID, GROUP_ID, ERROR_CODE, GROUP_KEY, ERROR_COUNT, POLICY_COUNT,
                                            CHECK_SUMMARY, MATCH_TYPE, PATTERN_ID, MATCH_PCT)
                VALUES (:batchId, :groupId, :errorCode, :groupKey, :errorCount, :policyCount,
                        :checkSummary, :matchType, :patternId, :matchPct)
                """, new MapSqlParameterSource()
                .addValue("batchId", g.batchId())
                .addValue("groupId", g.groupId())
                .addValue("errorCode", g.errorCode())
                .addValue("groupKey", g.groupKey())
                .addValue("errorCount", g.errorCount())
                .addValue("policyCount", g.policyCount())
                .addValue("checkSummary", json.writeValueAsString(match.checkYesPct()))
                .addValue("matchType", match.matchType().name())
                .addValue("patternId", match.pattern() == null ? null : match.pattern().patternId())
                .addValue("matchPct", match.matchPct()));
    }
}
