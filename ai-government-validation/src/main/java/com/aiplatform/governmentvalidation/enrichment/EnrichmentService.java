package com.aiplatform.governmentvalidation.enrichment;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Step 2: runs each active named check for the error codes it applies to, and stores the per-policy
 * results in AI_POLICY_CHECK_RESULT. Adding a check is a config row, not a code change.
 */
@Service
public class EnrichmentService {

    private final NamedParameterJdbcTemplate jdbc;

    public EnrichmentService(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<EnrichmentCheck> loadChecks() {
        return jdbc.query("""
                SELECT CHECK_NAME, DESCRIPTION, ERROR_CODES, CHECK_SQL
                  FROM AI_ENRICHMENT_CHECK WHERE ACTIVE = 'Y' ORDER BY CHECK_NAME
                """, (rs, i) -> new EnrichmentCheck(
                rs.getString("CHECK_NAME"),
                rs.getString("DESCRIPTION"),
                Arrays.stream(rs.getString("ERROR_CODES").split(",")).map(String::trim)
                        .collect(Collectors.toUnmodifiableSet()),
                rs.getString("CHECK_SQL")));
    }

    public PolicyCheckResults runChecks(String batchId, Collection<String> errorCodesInBatch,
                                        List<EnrichmentCheck> checks) {
        jdbc.update("DELETE FROM AI_POLICY_CHECK_RESULT WHERE BATCH_ID = :batchId", Map.of("batchId", batchId));
        PolicyCheckResults results = new PolicyCheckResults();

        for (EnrichmentCheck check : checks) {
            List<String> codes = errorCodesInBatch.stream().filter(check::appliesTo).toList();
            if (codes.isEmpty()) {
                continue;
            }
            MapSqlParameterSource params = new MapSqlParameterSource()
                    .addValue("batchId", batchId)
                    .addValue("errorCodes", codes);
            jdbc.query(check.sql(), params, rs -> {
                results.put(rs.getLong("POLICY_ID"), check.name(), rs.getString("RESULT"));
            });
        }
        save(batchId, results, checks);
        return results;
    }

    private void save(String batchId, PolicyCheckResults results, List<EnrichmentCheck> checks) {
        // Re-read through the public API so this stays simple; a production version would batch as it streams.
        List<MapSqlParameterSource> rows = jdbc.queryForList(
                        "SELECT DISTINCT POLICY_ID FROM GOV_VALIDATION_ERROR WHERE BATCH_ID = :batchId",
                        Map.of("batchId", batchId), Long.class).stream()
                .flatMap(policyId -> checks.stream()
                        .filter(c -> results.get(policyId, c.name()) != null)
                        .map(c -> new MapSqlParameterSource()
                                .addValue("batchId", batchId)
                                .addValue("policyId", policyId)
                                .addValue("checkName", c.name())
                                .addValue("result", results.get(policyId, c.name()))))
                .toList();
        jdbc.batchUpdate("""
                INSERT INTO AI_POLICY_CHECK_RESULT (BATCH_ID, POLICY_ID, CHECK_NAME, RESULT)
                VALUES (:batchId, :policyId, :checkName, :result)
                """, rows.toArray(MapSqlParameterSource[]::new));
    }
}
