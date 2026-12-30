-- Install the superset before retiring V69's unnamed check. Oracle commits DDL.
-- Fail closed on unexpected schemas and preserve the append-only trigger.
DECLARE
    previous_check USER_CONSTRAINTS.CONSTRAINT_NAME%TYPE;
BEGIN
    SELECT CONSTRAINT_NAME INTO previous_check
      FROM USER_CONSTRAINTS
     WHERE TABLE_NAME = 'FINANCIAL_CONFIGURATION_AUDIT' AND CONSTRAINT_TYPE = 'C'
       AND GENERATED = 'GENERATED NAME'
       AND REGEXP_REPLACE(UPPER(SEARCH_CONDITION_VC), '[[:space:]"]', '') =
           'ACTIONIN(''DRAFT_CREATED'',''APPROVED'',''REJECTED'',''REVOKED'',''LEGACY_CLASSIFIED'')';

    -- If a named replacement already exists, stop for inspection instead of
    -- trusting an unknown check or dropping the original on a partial retry.
    EXECUTE IMMEDIATE q'[ALTER TABLE FINANCIAL_CONFIGURATION_AUDIT
        ADD CONSTRAINT CK_FIN_CONFIG_AUDIT_ACTION CHECK (
            ACTION IN ('DRAFT_CREATED','APPROVED','REJECTED','REVOKED','LEGACY_CLASSIFIED')
            OR (CONFIGURATION_TYPE='BUYER_PLATFORM_FEE' AND ACTION IN ('ACTIVATED','DEACTIVATED'))
        )]';
    EXECUTE IMMEDIATE 'ALTER TABLE FINANCIAL_CONFIGURATION_AUDIT DROP CONSTRAINT '
        || DBMS_ASSERT.ENQUOTE_NAME(previous_check);
END;
/
