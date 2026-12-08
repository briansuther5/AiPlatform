package com.aiplatform.governmentvalidation.enrichment;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Per-policy Y/N results of the named checks for one batch. */
public final class PolicyCheckResults {

    private final Map<Long, Map<String, String>> resultsByPolicy = new HashMap<>();

    public void put(long policyId, String checkName, String result) {
        resultsByPolicy.computeIfAbsent(policyId, id -> new TreeMap<>()).put(checkName, result);
    }

    /** The check's result for the policy, or {@code null} when the check did not run for it. */
    public String get(long policyId, String checkName) {
        return resultsByPolicy.getOrDefault(policyId, Map.of()).get(checkName);
    }

    public Map<String, String> forPolicy(long policyId) {
        return resultsByPolicy.getOrDefault(policyId, Map.of());
    }

    /** For each check that ran on these policies, the percentage of them that returned 'Y'. */
    public Map<String, Double> yesPercentages(List<Long> policyIds) {
        Map<String, int[]> counts = new TreeMap<>();
        for (Long policyId : policyIds) {
            forPolicy(policyId).forEach((check, result) -> {
                int[] c = counts.computeIfAbsent(check, k -> new int[2]);
                c[1]++;
                if ("Y".equals(result)) {
                    c[0]++;
                }
            });
        }
        Map<String, Double> pct = new TreeMap<>();
        counts.forEach((check, c) -> pct.put(check, 100.0 * c[0] / policyIds.size()));
        return pct;
    }
}
