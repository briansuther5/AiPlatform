package com.aiplatform.governmentvalidation.pattern;

import java.util.List;
import java.util.Map;

/**
 * A policy in a matched group that does not fit the matched pattern.
 *
 * @param policyId     the policy
 * @param checkResults the policy's check results, so Claude can see why it failed
 * @param alsoFits     other patterns for the same error code whose checks this policy does pass
 */
public record Outlier(long policyId, Map<String, String> checkResults, List<String> alsoFits) {
}
