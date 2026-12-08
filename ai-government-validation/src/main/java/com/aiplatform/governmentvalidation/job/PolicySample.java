package com.aiplatform.governmentvalidation.job;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** One policy shown to Claude, as an outlier or as a random sample. */
public record PolicySample(
        long policyId,
        String policyNumber,
        String countyCode,
        String practiceCode,
        String typeCode,
        BigDecimal actualShare,
        Map<String, String> checkResults,
        List<String> alsoFits) {
}
