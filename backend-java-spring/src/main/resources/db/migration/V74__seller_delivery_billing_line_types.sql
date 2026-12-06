-- Extend commercial seller billing statements to accept seller delivery-charge sources.
-- The original SOURCE_TYPE check was inline/unnamed in V65; locate it by column rather
-- than relying on an environment-specific generated constraint name.
DECLARE
BEGIN
    FOR constraint_row IN (
        SELECT c.CONSTRAINT_NAME
          FROM USER_CONSTRAINTS c
          JOIN USER_CONS_COLUMNS cc
            ON cc.CONSTRAINT_NAME = c.CONSTRAINT_NAME
           AND cc.TABLE_NAME = c.TABLE_NAME
         WHERE c.TABLE_NAME = 'SELLER_BILLING_INVOICE_LINES'
           AND c.CONSTRAINT_TYPE = 'C'
           AND cc.COLUMN_NAME = 'SOURCE_TYPE'
    ) LOOP
        EXECUTE IMMEDIATE 'ALTER TABLE SELLER_BILLING_INVOICE_LINES DROP CONSTRAINT '
            || DBMS_ASSERT.SIMPLE_SQL_NAME(constraint_row.CONSTRAINT_NAME);
    END LOOP;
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
