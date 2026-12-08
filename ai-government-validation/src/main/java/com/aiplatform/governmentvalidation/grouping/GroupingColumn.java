package com.aiplatform.governmentvalidation.grouping;

/**
 * Columns a batch can be grouped by. Configuration names these, never raw SQL, so a config row
 * can't inject SQL. {@code e} is GOV_VALIDATION_ERROR and {@code p} is GOV_POLICY.
 */
public enum GroupingColumn {
    ERROR_CODE("e.ERROR_CODE"),
    CROP_YEAR("p.CROP_YEAR"),
    STATE("p.STATE_CODE"),
    COUNTY("p.COUNTY_CODE"),
    COMMODITY("p.COMMODITY_CODE"),
    PLAN("p.PLAN_CODE"),
    PRACTICE("p.PRACTICE_CODE"),
    TYPE("p.TYPE_CODE");

    private final String sqlExpression;

    GroupingColumn(String sqlExpression) {
        this.sqlExpression = sqlExpression;
    }

    public String sqlExpression() {
        return sqlExpression;
    }
}
