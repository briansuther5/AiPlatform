package com.aiplatform.governmentvalidation.grouping;

import java.util.List;
import java.util.Map;

/**
 * Errors in one batch that share the same values for the configured grouping columns.
 *
 * @param groupId      short label, unique within the batch, such as {@code G-17}
 * @param batchId      the nightly batch
 * @param errorCode    the RMA rule id every error in the group shares
 * @param columns      grouping column name to value, in configured order
 * @param errorCount   number of errors (a policy can have more than one)
 * @param policyIds    distinct policies in the group
 */
public record ErrorGroup(
        String groupId,
        String batchId,
        String errorCode,
        Map<String, String> columns,
        int errorCount,
        List<Long> policyIds) {

    /** Human-readable key, such as {@code 3507|2027|19|0041|03}. */
    public String groupKey() {
        return String.join("|", columns.values());
    }

    public int policyCount() {
        return policyIds.size();
    }
}
