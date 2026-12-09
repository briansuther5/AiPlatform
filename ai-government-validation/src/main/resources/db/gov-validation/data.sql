-- Made-up demo data for batch B20261208. Uses H2's SYSTEM_RANGE to generate volume.
-- Rule IDs and messages are real, from RMA's 2027 D00001 PASS file; everything else is invented.
-- Codes: states 19 IA, 17 IL, 31 NE, 20 KS, 27 MN; commodities 0041 Corn, 0081 Soybeans, 0011 Wheat;
-- plans 01 YP, 02 RP, 03 RP-HPE.

INSERT INTO GOV_VALIDATION_RULE (RULE_ID, RECORD_TYPE_CODE, SEVERITY_ID, MESSAGE, CONTROL_RECORD) VALUES
('3507',   'P09',  9, 'Record must be valid; edit with Insurance Offer ADM "A00030" record when Valid Practice Code exists and Valid Type Code exists.', 'A00030'),
('3509',   'P09',  9, 'This record must be unique in the batch using the following key: AIP Code, Reinsurance Year, Policy Number, Location State Code, Location County Code, Commodity Code, Commodity Year when ... (conditions abbreviated)', NULL),
('101228', 'P19B', 9, 'Associated AIP Location County Code must be valid; edit with County ADM "A00440" record.', 'A00440'),
('119243', 'P28',  9, 'Actual Share must be greater than 0 and less than or equal to 1.', NULL),
('223302', 'P09',  9, 'Added County Indicator Code must be empty when Insurance Plan Code is ''77''.', NULL);

-- ---------------------------------------------------------------------------
-- Policies
-- ---------------------------------------------------------------------------

-- Rule 119243 (share): 5 states x 2 commodities x 120 policies = 10 groups.
-- 19 of 20 have the share keyed as a whole percent (50 instead of 0.50); 1 in 20 has a zero share.
INSERT INTO GOV_POLICY (POLICY_NUMBER, CROP_YEAR, STATE_CODE, COUNTY_CODE, COMMODITY_CODE, PLAN_CODE, PRACTICE_CODE, TYPE_CODE, ACTUAL_SHARE)
SELECT 'SH' || s.ST || c.CM || LPAD(r.X, 4, '0'), 2027, s.ST, LPAD(MOD(r.X, 5) * 2 + 1, 3, '0'), c.CM, '02', '003', '997',
       CASE WHEN MOD(r.X, 20) = 0 THEN 0 ELSE 50 END
FROM SYSTEM_RANGE(1, 120) r
CROSS JOIN (VALUES ('19'), ('17'), ('31'), ('20'), ('27')) s(ST)
CROSS JOIN (VALUES ('0041'), ('0081')) c(CM);

-- Rule 223302 (added county on plan 77): 5 states x 80 policies = 5 groups.
INSERT INTO GOV_POLICY (POLICY_NUMBER, CROP_YEAR, STATE_CODE, COUNTY_CODE, COMMODITY_CODE, PLAN_CODE, PRACTICE_CODE, TYPE_CODE, ACTUAL_SHARE)
SELECT 'AC' || s.ST || LPAD(r.X, 4, '0'), 2027, s.ST, '045', '0041', '77', '003', '016', 1
FROM SYSTEM_RANGE(1, 80) r
CROSS JOIN (VALUES ('19'), ('17'), ('31'), ('20'), ('27')) s(ST);

-- Rule 3507, Iowa Corn RP-HPE (the G-17 example), 150 policies:
--   140 use practice 053, which the offer does not have in their counties  -> pattern P-001
--     8 are in county 197, whose offer was added on 2027-03-15            -> outliers that fit P-002
--     2 are in county 021 and look fine on paper                          -> outliers nothing explains
INSERT INTO GOV_POLICY (POLICY_NUMBER, CROP_YEAR, STATE_CODE, COUNTY_CODE, COMMODITY_CODE, PLAN_CODE, PRACTICE_CODE, TYPE_CODE, ACTUAL_SHARE)
SELECT 'IA' || LPAD(r.X, 5, '0'), 2027, '19',
       CASE MOD(r.X, 3) WHEN 0 THEN '015' WHEN 1 THEN '017' ELSE '019' END, '0041', '03', '053', '016', 1
FROM SYSTEM_RANGE(1, 140) r;
INSERT INTO GOV_POLICY (POLICY_NUMBER, CROP_YEAR, STATE_CODE, COUNTY_CODE, COMMODITY_CODE, PLAN_CODE, PRACTICE_CODE, TYPE_CODE, ACTUAL_SHARE)
SELECT 'IA' || LPAD(140 + r.X, 5, '0'), 2027, '19', '197', '0041', '03', '002', '016', 1
FROM SYSTEM_RANGE(1, 8) r;
INSERT INTO GOV_POLICY (POLICY_NUMBER, CROP_YEAR, STATE_CODE, COUNTY_CODE, COMMODITY_CODE, PLAN_CODE, PRACTICE_CODE, TYPE_CODE, ACTUAL_SHARE)
SELECT 'IA' || LPAD(148 + r.X, 5, '0'), 2027, '19', '021', '0041', '03', '002', '016', 1
FROM SYSTEM_RANGE(1, 2) r;

-- Rule 3507, Illinois Soybeans RP, 40 policies, all in county 031 whose offer was added 2027-02-01 -> P-002.
INSERT INTO GOV_POLICY (POLICY_NUMBER, CROP_YEAR, STATE_CODE, COUNTY_CODE, COMMODITY_CODE, PLAN_CODE, PRACTICE_CODE, TYPE_CODE, ACTUAL_SHARE)
SELECT 'IL' || LPAD(r.X, 5, '0'), 2027, '17', '031', '0081', '02', '002', '997', 1
FROM SYSTEM_RANGE(1, 40) r;

-- Rule 3509 (duplicate record in batch), Kansas Wheat, 30 policies with 2 errors each. No pattern -> INVESTIGATE.
INSERT INTO GOV_POLICY (POLICY_NUMBER, CROP_YEAR, STATE_CODE, COUNTY_CODE, COMMODITY_CODE, PLAN_CODE, PRACTICE_CODE, TYPE_CODE, ACTUAL_SHARE)
SELECT 'KS' || LPAD(r.X, 5, '0'), 2027, '20', '055', '0011', '01', '002', '011', 1
FROM SYSTEM_RANGE(1, 30) r;

-- Rule 101228 (associated county), Nebraska Wheat, 60 policies. Only a RETIRED pattern -> INVESTIGATE.
INSERT INTO GOV_POLICY (POLICY_NUMBER, CROP_YEAR, STATE_CODE, COUNTY_CODE, COMMODITY_CODE, PLAN_CODE, PRACTICE_CODE, TYPE_CODE, ACTUAL_SHARE)
SELECT 'NE' || LPAD(r.X, 5, '0'), 2027, '31', '077', '0011', '02', '002', '011', 1
FROM SYSTEM_RANGE(1, 60) r;

-- ---------------------------------------------------------------------------
-- Insurance offer (A00030 stand-in)
-- ---------------------------------------------------------------------------

-- Every policy's own offer row, except practice 053, which is never offered.
INSERT INTO ACTUARIAL_OFFERING (CROP_YEAR, STATE_CODE, COUNTY_CODE, COMMODITY_CODE, PLAN_CODE, PRACTICE_CODE, TYPE_CODE, ADDED_DATE)
SELECT DISTINCT CROP_YEAR, STATE_CODE, COUNTY_CODE, COMMODITY_CODE, PLAN_CODE, PRACTICE_CODE, TYPE_CODE,
       CASE WHEN STATE_CODE = '19' AND COUNTY_CODE = '197' THEN DATE '2027-03-15'
            WHEN STATE_CODE = '17' AND COUNTY_CODE = '031' THEN DATE '2027-02-01'
            ELSE DATE '2026-08-31' END
FROM GOV_POLICY
WHERE PRACTICE_CODE <> '053';

-- The Iowa counties do offer Corn RP-HPE, just under practice 002 (since before Jan 1).
INSERT INTO ACTUARIAL_OFFERING (CROP_YEAR, STATE_CODE, COUNTY_CODE, COMMODITY_CODE, PLAN_CODE, PRACTICE_CODE, TYPE_CODE, ADDED_DATE) VALUES
(2027, '19', '015', '0041', '03', '002', '016', DATE '2026-08-31'),
(2027, '19', '017', '0041', '03', '002', '016', DATE '2026-08-31'),
(2027, '19', '019', '0041', '03', '002', '016', DATE '2026-08-31');

-- ---------------------------------------------------------------------------
-- Tonight's errors (what the existing loader would have written)
-- ---------------------------------------------------------------------------

INSERT INTO GOV_VALIDATION_ERROR (BATCH_ID, POLICY_ID, ERROR_CODE)
SELECT 'B20261208', POLICY_ID,
       CASE SUBSTRING(POLICY_NUMBER, 1, 2)
            WHEN 'SH' THEN '119243'
            WHEN 'AC' THEN '223302'
            WHEN 'IA' THEN '3507'
            WHEN 'IL' THEN '3507'
            WHEN 'KS' THEN '3509'
            WHEN 'NE' THEN '101228' END
FROM GOV_POLICY;

-- Duplicate records produce a second error per Kansas policy.
INSERT INTO GOV_VALIDATION_ERROR (BATCH_ID, POLICY_ID, ERROR_CODE)
SELECT 'B20261208', POLICY_ID, '3509' FROM GOV_POLICY WHERE POLICY_NUMBER LIKE 'KS%';

-- ---------------------------------------------------------------------------
-- AI configuration
-- ---------------------------------------------------------------------------

INSERT INTO AI_GROUPING_CONFIG (ERROR_CODE, GROUP_COLUMNS) VALUES
('*',    'ERROR_CODE,CROP_YEAR,STATE,COMMODITY,PLAN'),
('3509', 'ERROR_CODE,CROP_YEAR,STATE,COUNTY');

INSERT INTO AI_ENRICHMENT_CHECK (CHECK_NAME, DESCRIPTION, ERROR_CODES, CHECK_SQL) VALUES
('PRACTICE_NOT_IN_OFFERING',
 'The policy''s practice/type has no matching row in the insurance offer for its county.',
 '3505,3506,3507',
 'SELECT p.POLICY_ID,
         CASE WHEN EXISTS (SELECT 1 FROM ACTUARIAL_OFFERING o
                            WHERE o.CROP_YEAR = p.CROP_YEAR AND o.STATE_CODE = p.STATE_CODE
                              AND o.COUNTY_CODE = p.COUNTY_CODE AND o.COMMODITY_CODE = p.COMMODITY_CODE
                              AND o.PLAN_CODE = p.PLAN_CODE AND o.PRACTICE_CODE = p.PRACTICE_CODE
                              AND o.TYPE_CODE = p.TYPE_CODE)
              THEN ''N'' ELSE ''Y'' END AS RESULT
    FROM GOV_POLICY p
   WHERE p.POLICY_ID IN (SELECT e.POLICY_ID FROM GOV_VALIDATION_ERROR e
                          WHERE e.BATCH_ID = :batchId AND e.ERROR_CODE IN (:errorCodes))'),
('COUNTY_ADDED_AFTER_JAN1',
 'The county was first added to the insurance offer after January 1 of the crop year.',
 '3507',
 'SELECT p.POLICY_ID,
         CASE WHEN (SELECT MIN(o.ADDED_DATE) FROM ACTUARIAL_OFFERING o
                     WHERE o.CROP_YEAR = p.CROP_YEAR AND o.STATE_CODE = p.STATE_CODE
                       AND o.COUNTY_CODE = p.COUNTY_CODE AND o.COMMODITY_CODE = p.COMMODITY_CODE
                       AND o.PLAN_CODE = p.PLAN_CODE)
                   > CAST(p.CROP_YEAR || ''-01-01'' AS DATE)
              THEN ''Y'' ELSE ''N'' END AS RESULT
    FROM GOV_POLICY p
   WHERE p.POLICY_ID IN (SELECT e.POLICY_ID FROM GOV_VALIDATION_ERROR e
                          WHERE e.BATCH_ID = :batchId AND e.ERROR_CODE IN (:errorCodes))'),
('SHARE_KEYED_AS_PERCENT',
 'Actual share is above 1, so it was most likely keyed as a whole percent (50) instead of a decimal (0.50).',
 '119243',
 'SELECT p.POLICY_ID, CASE WHEN p.ACTUAL_SHARE > 1 THEN ''Y'' ELSE ''N'' END AS RESULT
    FROM GOV_POLICY p
   WHERE p.POLICY_ID IN (SELECT e.POLICY_ID FROM GOV_VALIDATION_ERROR e
                          WHERE e.BATCH_ID = :batchId AND e.ERROR_CODE IN (:errorCodes))');

INSERT INTO AI_ERROR_PATTERN (PATTERN_ID, ERROR_CODE, NAME, CONDITIONS, ROOT_CAUSE, SUGGESTED_FIX, STATUS,
                              TIMES_SEEN, TIMES_CONFIRMED, TIMES_OVERRIDDEN) VALUES
('P-001', '3507', 'Practice not in insurance offer',
 '{"columns": {}, "checks": {"PRACTICE_NOT_IN_OFFERING": "Y"}, "minMatchPct": 80}',
 'The policy reports a practice that the A00030 insurance offer does not list for that county, commodity and plan.',
 'Correct the practice code to one in the offer (usually 002), or request a written agreement if the practice is intended.',
 'CONFIRMED', 12, 11, 1),
('P-002', '3507', 'County added to offer after January 1',
 '{"columns": {}, "checks": {"COUNTY_ADDED_AFTER_JAN1": "Y", "PRACTICE_NOT_IN_OFFERING": "N"}, "minMatchPct": 80}',
 'The county''s offer was added mid-year, after the policy was first validated against the old ADM.',
 'Resubmit the record now that the offer exists; no data change is needed.',
 'CONFIRMED', 5, 5, 0),
('P-003', '119243', 'Share keyed as whole percent',
 '{"columns": {}, "checks": {"SHARE_KEYED_AS_PERCENT": "Y"}, "minMatchPct": 90}',
 'Actual share was entered as a whole percent (for example 50) instead of a decimal (0.50).',
 'Divide the share by 100 and resubmit.',
 'CONFIRMED', 30, 29, 1),
('P-004', '223302', 'Plan 77 policies carrying an added county indicator',
 '{"columns": {"PLAN": "77"}}',
 'Plan 77 records may be copying the added county indicator from the prior year policy.',
 'Clear the added county indicator on plan 77 records and resubmit.',
 'DRAFT', 2, 1, 0),
('P-005', '101228', 'Old county ADM code mapping',
 '{"columns": {"STATE": "31"}}',
 'A county code mapping that was fixed in 2025.',
 'None; kept for history.',
 'RETIRED', 4, 4, 0);
