-- Earlier adjustment batches predate buyer fee activation. Keep their recorded amounts intact.
ALTER TABLE SELLER_ORDER_ADJUSTMENT_BATCHES ADD (
    BUYER_PLATFORM_FEE_REFUND NUMBER(12,2) DEFAULT 0 NOT NULL
        CONSTRAINT CK_ADJ_BUYER_FEE_NONNEG CHECK (BUYER_PLATFORM_FEE_REFUND >= 0)
);
