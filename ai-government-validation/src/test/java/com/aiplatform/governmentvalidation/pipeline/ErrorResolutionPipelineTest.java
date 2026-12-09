package com.aiplatform.governmentvalidation.pipeline;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

import com.aiplatform.governmentvalidation.enrichment.EnrichmentService;
import com.aiplatform.governmentvalidation.grouping.ErrorGroupingService;
import com.aiplatform.governmentvalidation.job.InvestigationJob;
import com.aiplatform.governmentvalidation.job.InvestigationJobBuilder;
import com.aiplatform.governmentvalidation.job.InvestigationJobRepository;
import com.aiplatform.governmentvalidation.job.JobType;
import com.aiplatform.governmentvalidation.pattern.MatchType;
import com.aiplatform.governmentvalidation.pattern.PatternMatch;
import com.aiplatform.governmentvalidation.pattern.PatternMatcher;
import com.aiplatform.governmentvalidation.pattern.PatternRepository;

import tools.jackson.databind.json.JsonMapper;

/** Runs the whole flow against the seeded H2 demo data and prints the report. */
class ErrorResolutionPipelineTest {

    private EmbeddedDatabase db;
    private NamedParameterJdbcTemplate jdbc;
    private final List<InvestigationJob> dispatched = new ArrayList<>();
    private ErrorResolutionPipeline pipeline;

    @BeforeEach
    void setUp() {
        db = new EmbeddedDatabaseBuilder()
                .setType(EmbeddedDatabaseType.H2)
                .generateUniqueName(true)
                .addScripts("db/gov-validation/schema.sql", "db/gov-validation/data.sql")
                .build();
        jdbc = new NamedParameterJdbcTemplate(db);
        JsonMapper json = JsonMapper.builder().build();
        pipeline = new ErrorResolutionPipeline(jdbc, json, new ErrorGroupingService(jdbc),
                new EnrichmentService(jdbc), new PatternRepository(jdbc, json), new PatternMatcher(),
                new InvestigationJobBuilder(jdbc), new InvestigationJobRepository(jdbc, json), dispatched::add);
    }

    @AfterEach
    void tearDown() {
        db.shutdown();
    }

    @Test
    void groupsMatchesFindsOutliersAndCreatesAJobForEveryGroup() {
        BatchRunResult result = pipeline.run("B20261208");
        System.out.println(BatchRunReport.format(result, "G-17"));

        assertThat(result.totalErrors()).isEqualTo(1910);
        assertThat(result.matches()).hasSize(19);

        // G-17: Iowa Corn RP-HPE, mostly P-001, with outliers that fit P-002 and two nothing explains.
        PatternMatch g17 = find(result, "G-17");
        assertThat(g17.group().groupKey()).isEqualTo("3507|2027|19|0041|03");
        assertThat(g17.matchType()).isEqualTo(MatchType.PATTERN_MATCH);
        assertThat(g17.pattern().patternId()).isEqualTo("P-001");
        assertThat(g17.outliers()).hasSize(10);
        assertThat(g17.outliers().stream().filter(o -> o.alsoFits().contains("P-002"))).hasSize(8);
        assertThat(g17.outliers().stream().filter(o -> o.alsoFits().isEmpty())).hasSize(2);

        assertThat(find(result, "G-18").pattern().patternId()).isEqualTo("P-002");
        assertThat(find(result, "G-12").matchType()).isEqualTo(MatchType.CANDIDATE_MATCH);

        // Custom grouping for 3509 (by county), two errors per policy, no pattern.
        PatternMatch g19 = find(result, "G-19");
        assertThat(g19.group().groupKey()).isEqualTo("3509|2027|20|055");
        assertThat(g19.group().errorCount()).isEqualTo(60);
        assertThat(g19.group().policyCount()).isEqualTo(30);
        assertThat(g19.matchType()).isEqualTo(MatchType.NO_MATCH);

        // 101228 only has a retired pattern.
        assertThat(find(result, "G-1").matchType()).isEqualTo(MatchType.NO_MATCH);

        // Every group gets a job; none are skipped.
        assertThat(dispatched).hasSize(19);
        assertThat(dispatched.stream().filter(j -> j.jobType() == JobType.INVESTIGATE)).hasSize(2);
        assertThat(jdbc.getJdbcTemplate().queryForObject(
                "SELECT COUNT(*) FROM AI_INVESTIGATION_JOB WHERE STATUS = 'PENDING'", Integer.class)).isEqualTo(19);
        assertThat(jdbc.getJdbcTemplate().queryForObject(
                "SELECT TIMES_SEEN FROM AI_ERROR_PATTERN WHERE PATTERN_ID = 'P-001'", Integer.class)).isEqualTo(13);
    }

    @Test
    void rerunningABatchReplacesItsGroupsAndJobs() {
        pipeline.run("B20261208");
        pipeline.run("B20261208");

        assertThat(jdbc.getJdbcTemplate().queryForObject("SELECT COUNT(*) FROM AI_INVESTIGATION_JOB", Integer.class))
                .isEqualTo(19);
        assertThat(jdbc.getJdbcTemplate().queryForObject("SELECT COUNT(*) FROM AI_ERROR_GROUP", Integer.class))
                .isEqualTo(19);
    }

    private static PatternMatch find(BatchRunResult result, String groupId) {
        return result.matches().stream().filter(m -> m.group().groupId().equals(groupId)).findFirst().orElseThrow();
    }
}
