-- Preserve the product-only commission basis for admin-initiated refunds.
-- This lets commission accrual exclude refunds completed before the original
-- commission row exists, while later refunds append a proportional reversal.
ALTER TABLE ADMIN_ORDER_REFUNDS
  ADD COMMISSION_REFUND_BASIS NUMBER(10,2);

ALTER TABLE ADMIN_ORDER_REFUNDS
  ADD CONSTRAINT CK_ADMIN_REFUND_COMMISSION_BASIS
  CHECK (COMMISSION_REFUND_BASIS >= 0);

ALTER TABLE ADMIN_ORDER_REFUNDS
  ADD CONSTRAINT CK_ADMIN_REFUND_COMMISSION_BASIS_LE_AMOUNT
  CHECK (COMMISSION_REFUND_BASIS IS NULL OR COMMISSION_REFUND_BASIS <= AMOUNT);

CREATE INDEX IDX_ADMIN_ORDER_REFUND_COMMISSION
  ON ADMIN_ORDER_REFUNDS(ORDER_ID, STATUS);

COMMENT ON COLUMN ADMIN_ORDER_REFUNDS.COMMISSION_REFUND_BASIS IS
  'Product-only refund basis excluding delivery and product GST; used only for seller commission reversal.';
