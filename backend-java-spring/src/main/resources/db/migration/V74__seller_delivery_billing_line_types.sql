-- Extend commercial seller billing statements to accept seller delivery-charge sources.
-- The original SOURCE_TYPE check was inline/unnamed in V65; locate it by its
-- check expression rather than relying on an environment-specific generated name.
DECLARE
    source_type_constraint VARCHAR2(128);
BEGIN
    SELECT CONSTRAINT_NAME
      INTO source_type_constraint
      FROM USER_CONSTRAINTS
     WHERE TABLE_NAME = 'SELLER_BILLING_INVOICE_LINES'
       AND CONSTRAINT_TYPE = 'C'
       AND UPPER(SEARCH_CONDITION_VC) LIKE '%SOURCE_TYPE%'
       AND ROWNUM = 1;

    EXECUTE IMMEDIATE 'ALTER TABLE SELLER_BILLING_INVOICE_LINES DROP CONSTRAINT '
        || DBMS_ASSERT.SIMPLE_SQL_NAME(source_type_constraint);
EXCEPTION
    WHEN NO_DATA_FOUND THEN
        NULL;
END;
/

ALTER TABLE SELLER_BILLING_INVOICE_LINES ADD CONSTRAINT CK_SELLER_BILLING_SOURCE_TYPE
    CHECK (SOURCE_TYPE IN (
        'COMMISSION',
        'COMMISSION_REVERSAL',
        'PLATFORM_FEE',
        'DELIVERY_CHARGE',
        'DELIVERY_REVERSAL'
    ));
