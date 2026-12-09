-- Made-up tables standing in for the Oracle schema. Names and columns are placeholders
-- chosen to show how the pieces fit together, not the real production design.

-- ---------------------------------------------------------------------------
-- Existing business data (owned by other systems; read-only for the agent)
-- ---------------------------------------------------------------------------

-- Reference copy of RMA PASS validation rules (from the D00001 PASS file).
CREATE TABLE GOV_VALIDATION_RULE (
    RULE_ID            VARCHAR(10)   PRIMARY KEY,
    RECORD_TYPE_CODE   VARCHAR(10)   NOT NULL,
    SEVERITY_ID        INT           NOT NULL,
    MESSAGE            VARCHAR(1000) NOT NULL,
    CONTROL_RECORD     VARCHAR(10)
);

CREATE TABLE GOV_POLICY (
    POLICY_ID          BIGINT AUTO_INCREMENT PRIMARY KEY,
    POLICY_NUMBER      VARCHAR(20)  NOT NULL,
    CROP_YEAR          INT          NOT NULL,
    STATE_CODE         VARCHAR(2)   NOT NULL,   -- FIPS state, e.g. 19 = Iowa
    COUNTY_CODE        VARCHAR(3)   NOT NULL,   -- FIPS county
    COMMODITY_CODE     VARCHAR(4)   NOT NULL,   -- RMA commodity, e.g. 0041 = Corn
    PLAN_CODE          VARCHAR(2)   NOT NULL,   -- RMA plan, e.g. 03 = RP-HPE
    PRACTICE_CODE      VARCHAR(3)   NOT NULL,
    TYPE_CODE          VARCHAR(3)   NOT NULL,
    ACTUAL_SHARE       DECIMAL(9,4) NOT NULL
);

-- ADM insurance offer (A00030): which year/state/county/commodity/plan/practice is offered,
-- and when the offer row was added.
CREATE TABLE ACTUARIAL_OFFERING (
    CROP_YEAR          INT         NOT NULL,
    STATE_CODE         VARCHAR(2)  NOT NULL,
    COUNTY_CODE        VARCHAR(3)  NOT NULL,
    COMMODITY_CODE     VARCHAR(4)  NOT NULL,
    PLAN_CODE          VARCHAR(2)  NOT NULL,
    PRACTICE_CODE      VARCHAR(3)  NOT NULL,
    TYPE_CODE          VARCHAR(3)  NOT NULL,
    ADDED_DATE         DATE        NOT NULL,
    PRIMARY KEY (CROP_YEAR, STATE_CODE, COUNTY_CODE, COMMODITY_CODE, PLAN_CODE, PRACTICE_CODE, TYPE_CODE)
);

-- Filled nightly by the existing loader from the government's pipe-delimited error file.
-- ERROR_CODE holds the RMA PASS Rule ID.
CREATE TABLE GOV_VALIDATION_ERROR (
    ERROR_ID           BIGINT AUTO_INCREMENT PRIMARY KEY,
    BATCH_ID           VARCHAR(30)   NOT NULL,
    POLICY_ID          BIGINT        NOT NULL REFERENCES GOV_POLICY (POLICY_ID),
    ERROR_CODE         VARCHAR(10)   NOT NULL REFERENCES GOV_VALIDATION_RULE (RULE_ID),
    LOADED_AT          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE INDEX IX_GVE_BATCH ON GOV_VALIDATION_ERROR (BATCH_ID, ERROR_CODE);

-- ---------------------------------------------------------------------------
-- AI configuration (owned by the agent; changed by people, not code)
-- ---------------------------------------------------------------------------

-- Which columns to group by, per error code. ERROR_CODE '*' is the default.
-- GROUP_COLUMNS is a comma-separated list of GroupingColumn names.
CREATE TABLE AI_GROUPING_CONFIG (
    ERROR_CODE         VARCHAR(10)  PRIMARY KEY,
    GROUP_COLUMNS      VARCHAR(200) NOT NULL
);

-- Named checks. CHECK_SQL takes :batchId and :errorCodes and returns POLICY_ID, RESULT ('Y'/'N')
-- for every policy in the batch that has one of the error codes.
CREATE TABLE AI_ENRICHMENT_CHECK (
    CHECK_NAME         VARCHAR(50)   PRIMARY KEY,
    DESCRIPTION        VARCHAR(500)  NOT NULL,
    ERROR_CODES        VARCHAR(200)  NOT NULL,   -- comma-separated, or '*'
    CHECK_SQL          VARCHAR(4000) NOT NULL,
    ACTIVE             CHAR(1)       DEFAULT 'Y' NOT NULL
);

-- Known causes. CONDITIONS is JSON:
--   {"columns": {"STATE": "19", ...}, "checks": {"CHECK_NAME": "Y", ...}, "minMatchPct": 80}
-- With checks -> pattern match (Option A). Columns only -> candidate match Claude must verify (Option B).
CREATE TABLE AI_ERROR_PATTERN (
    PATTERN_ID         VARCHAR(10)   PRIMARY KEY,
    ERROR_CODE         VARCHAR(10)   NOT NULL,
    NAME               VARCHAR(200)  NOT NULL,
    CONDITIONS         VARCHAR(4000) NOT NULL,
    ROOT_CAUSE         VARCHAR(2000) NOT NULL,
    SUGGESTED_FIX      VARCHAR(2000) NOT NULL,
    STATUS             VARCHAR(10)   NOT NULL,   -- DRAFT, CONFIRMED, RETIRED
    TIMES_SEEN         INT DEFAULT 0 NOT NULL,
    TIMES_CONFIRMED    INT DEFAULT 0 NOT NULL,
    TIMES_OVERRIDDEN   INT DEFAULT 0 NOT NULL,
    LAST_SEEN_BATCH    VARCHAR(30)
);

-- ---------------------------------------------------------------------------
-- AI working tables (written by the pipeline)
-- ---------------------------------------------------------------------------

CREATE TABLE AI_POLICY_CHECK_RESULT (
    BATCH_ID           VARCHAR(30) NOT NULL,
    POLICY_ID          BIGINT      NOT NULL,
    CHECK_NAME         VARCHAR(50) NOT NULL,
    RESULT             CHAR(1)     NOT NULL,
    PRIMARY KEY (BATCH_ID, POLICY_ID, CHECK_NAME)
);

CREATE TABLE AI_ERROR_GROUP (
    BATCH_ID           VARCHAR(30)   NOT NULL,
    GROUP_ID           VARCHAR(10)   NOT NULL,
    ERROR_CODE         VARCHAR(10)   NOT NULL,
    GROUP_KEY          VARCHAR(500)  NOT NULL,
    ERROR_COUNT        INT           NOT NULL,
    POLICY_COUNT       INT           NOT NULL,
    CHECK_SUMMARY      VARCHAR(2000),            -- JSON: check name -> % of policies with 'Y'
    MATCH_TYPE         VARCHAR(20)   NOT NULL,   -- PATTERN_MATCH, CANDIDATE_MATCH, NO_MATCH
    PATTERN_ID         VARCHAR(10),
    MATCH_PCT          DECIMAL(5,1),
    PRIMARY KEY (BATCH_ID, GROUP_ID)
);

CREATE TABLE AI_INVESTIGATION_JOB (
    JOB_ID             BIGINT AUTO_INCREMENT PRIMARY KEY,
    BATCH_ID           VARCHAR(30)  NOT NULL,
    GROUP_ID           VARCHAR(10)  NOT NULL,
    JOB_TYPE           VARCHAR(20)  NOT NULL,   -- VERIFY, INVESTIGATE
    PATTERN_ID         VARCHAR(10),
    STATUS             VARCHAR(20)  NOT NULL,   -- PENDING until Claude picks it up
    PAYLOAD            CLOB         NOT NULL,   -- JSON hand-off for Claude
    CREATED_AT         TIMESTAMP    DEFAULT CURRENT_TIMESTAMP NOT NULL
);
