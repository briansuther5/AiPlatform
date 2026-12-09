package com.aiplatform.governmentvalidation.pattern;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import tools.jackson.databind.json.JsonMapper;

/** Reads patterns from AI_ERROR_PATTERN and keeps their health statistics up to date. */
@Repository
public class PatternRepository {

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonMapper json;

    public PatternRepository(NamedParameterJdbcTemplate jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public List<ErrorPattern> findAll() {
        return jdbc.query("SELECT * FROM AI_ERROR_PATTERN ORDER BY PATTERN_ID", (rs, i) -> new ErrorPattern(
                rs.getString("PATTERN_ID"),
                rs.getString("ERROR_CODE"),
                rs.getString("NAME"),
                json.readValue(rs.getString("CONDITIONS"), PatternConditions.class),
                rs.getString("ROOT_CAUSE"),
                rs.getString("SUGGESTED_FIX"),
                PatternStatus.valueOf(rs.getString("STATUS")),
                rs.getInt("TIMES_SEEN"),
                rs.getInt("TIMES_CONFIRMED"),
                rs.getInt("TIMES_OVERRIDDEN")));
    }

    /** Called when a group matches the pattern. */
    public void recordSeen(String patternId, String batchId) {
        jdbc.update("""
                UPDATE AI_ERROR_PATTERN SET TIMES_SEEN = TIMES_SEEN + 1, LAST_SEEN_BATCH = :batchId
                 WHERE PATTERN_ID = :patternId
                """, Map.of("patternId", patternId, "batchId", batchId));
    }

    /** Called after review: Claude and the reviewer agreed with the pattern, or overrode it. */
    public void recordOutcome(String patternId, boolean confirmed) {
        String column = confirmed ? "TIMES_CONFIRMED" : "TIMES_OVERRIDDEN";
        jdbc.update("UPDATE AI_ERROR_PATTERN SET " + column + " = " + column + " + 1 WHERE PATTERN_ID = :patternId",
                Map.of("patternId", patternId));
    }
}
