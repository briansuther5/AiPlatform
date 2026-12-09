package com.aiplatform.governmentvalidation.grouping;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Step 1: turns thousands of errors into tens of groups with one generic SQL statement per
 * grouping configuration. Which columns to group by comes from AI_GROUPING_CONFIG, per error code,
 * with the {@code '*'} row as the default.
 */
@Service
public class ErrorGroupingService {

    static final String DEFAULT_CONFIG = "*";

    private final NamedParameterJdbcTemplate jdbc;

    public ErrorGroupingService(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<ErrorGroup> groupBatch(String batchId) {
        Map<String, List<GroupingColumn>> config = loadConfig();
        List<String> codesInBatch = jdbc.queryForList(
                "SELECT DISTINCT ERROR_CODE FROM GOV_VALIDATION_ERROR WHERE BATCH_ID = :batchId",
                Map.of("batchId", batchId), String.class);

        // Error codes that share a column list are grouped by the same SQL statement.
        Map<List<GroupingColumn>, List<String>> codesByColumns = codesInBatch.stream()
                .collect(Collectors.groupingBy(
                        code -> config.getOrDefault(code, config.get(DEFAULT_CONFIG)),
                        LinkedHashMap::new, Collectors.toList()));

        List<UnnumberedGroup> groups = new ArrayList<>();
        codesByColumns.forEach((columns, codes) -> groups.addAll(runGroupingQuery(batchId, columns, codes)));

        // Number the groups G-1, G-2, ... by error code, then biggest first.
        groups.sort(Comparator.comparing(UnnumberedGroup::errorCode)
                .thenComparing(UnnumberedGroup::errorCount, Comparator.reverseOrder())
                .thenComparing(g -> String.join("|", g.columns().values())));
        List<ErrorGroup> numbered = new ArrayList<>();
        for (int i = 0; i < groups.size(); i++) {
            UnnumberedGroup g = groups.get(i);
            numbered.add(new ErrorGroup("G-" + (i + 1), batchId, g.errorCode(), g.columns(), g.errorCount(),
                    List.copyOf(g.policyIds())));
        }
        return numbered;
    }

    private List<UnnumberedGroup> runGroupingQuery(String batchId, List<GroupingColumn> columns, List<String> codes) {
        // e.g. SELECT e.ERROR_CODE AS ERROR_CODE, p.CROP_YEAR AS CROP_YEAR, ..., e.POLICY_ID, COUNT(*) AS ERROR_COUNT
        //      ... GROUP BY e.ERROR_CODE, p.CROP_YEAR, ..., e.POLICY_ID
        String selectList = columns.stream()
                .map(c -> c.sqlExpression() + " AS " + c.name())
                .collect(Collectors.joining(", "));
        String groupByList = columns.stream()
                .map(GroupingColumn::sqlExpression)
                .collect(Collectors.joining(", "));
        String sql = """
                SELECT %s, e.POLICY_ID, COUNT(*) AS ERROR_COUNT
                  FROM GOV_VALIDATION_ERROR e
                  JOIN GOV_POLICY p ON p.POLICY_ID = e.POLICY_ID
                 WHERE e.BATCH_ID = :batchId
                   AND e.ERROR_CODE IN (:codes)
                 GROUP BY %s, e.POLICY_ID
                 ORDER BY e.POLICY_ID
                """.formatted(selectList, groupByList);

        Map<Map<String, String>, UnnumberedGroup> byKey = new LinkedHashMap<>();
        jdbc.query(sql, new MapSqlParameterSource().addValue("batchId", batchId).addValue("codes", codes), rs -> {
            Map<String, String> values = new LinkedHashMap<>();
            for (GroupingColumn c : columns) {
                values.put(c.name(), rs.getString(c.name()));
            }
            String errorCode = values.get(GroupingColumn.ERROR_CODE.name());
            UnnumberedGroup group = byKey.computeIfAbsent(values,
                    v -> new UnnumberedGroup(errorCode, v, new ArrayList<>(), new int[1]));
            group.policyIds().add(rs.getLong("POLICY_ID"));
            group.errorCounter()[0] += rs.getInt("ERROR_COUNT");
        });
        return List.copyOf(byKey.values());
    }

    private Map<String, List<GroupingColumn>> loadConfig() {
        Map<String, List<GroupingColumn>> config = new LinkedHashMap<>();
        jdbc.query("SELECT ERROR_CODE, GROUP_COLUMNS FROM AI_GROUPING_CONFIG", rs -> {
            List<GroupingColumn> columns = Arrays.stream(rs.getString("GROUP_COLUMNS").split(","))
                    .map(String::trim)
                    .map(GroupingColumn::valueOf)
                    .toList();
            if (!columns.contains(GroupingColumn.ERROR_CODE)) {
                throw new IllegalStateException("Grouping config for " + rs.getString("ERROR_CODE")
                        + " must include ERROR_CODE so groups never mix error codes");
            }
            config.put(rs.getString("ERROR_CODE"), columns);
        });
        if (!config.containsKey(DEFAULT_CONFIG)) {
            throw new IllegalStateException("AI_GROUPING_CONFIG needs a default row with ERROR_CODE '*'");
        }
        return config;
    }

    private record UnnumberedGroup(String errorCode, Map<String, String> columns, List<Long> policyIds,
                                   int[] errorCounter) {
        int errorCount() {
            return errorCounter[0];
        }
    }
}
