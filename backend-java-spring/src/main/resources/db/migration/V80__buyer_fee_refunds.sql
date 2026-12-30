-- Corresponds to one confirmed full refund of a fixed buyer fee. The originating
-- immutable snapshot supplies order, amount and currency, including when a refund
-- precedes delivery. The existing V64 charge uses SNAPSHOT_ID as its source key.
CREATE TABLE BUYER_FEE_REFUNDS (
    SNAPSHOT_ID VARCHAR2(64) PRIMARY KEY REFERENCES ORDER_FINANCIAL_SNAPSHOTS(SNAPSHOT_ID),
    CREDIT_NOTE_ID VARCHAR2(64) UNIQUE REFERENCES SELLER_BILLING_CREDIT_NOTES(CREDIT_NOTE_ID),
    CONFIRMED_AT TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL
);
