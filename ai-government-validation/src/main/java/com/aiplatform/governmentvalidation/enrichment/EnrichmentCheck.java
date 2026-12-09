package com.aiplatform.governmentvalidation.enrichment;

import java.util.Set;

/**
 * A named check from AI_ENRICHMENT_CHECK.
 *
 * @param name        e.g. PRACTICE_NOT_IN_OFFERING
 * @param description plain-language meaning, passed to Claude with the results
 * @param errorCodes  error codes the check applies to; contains {@code "*"} for all
 * @param sql         returns POLICY_ID, RESULT ('Y'/'N'); takes :batchId and :errorCodes
 */
public record EnrichmentCheck(String name, String description, Set<String> errorCodes, String sql) {

    public boolean appliesTo(String errorCode) {
        return errorCodes.contains("*") || errorCodes.contains(errorCode);
    }
}
