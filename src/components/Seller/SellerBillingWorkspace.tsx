import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { API_BASE_URL } from '../../services/http/apiConfig';
import { SellerBillingCompletionPanel } from './SellerBillingCompletionPanel';
import { SellerCreditNoticesPanel } from './SellerCreditNoticesPanel';
import {
  createSellerBillingActions,
  formatSellerBillingMoney,
  sellerBillingStatusTone,
  type SellerBillingData,
  type SellerBillingInvoice,
  type SellerTopupPayload,
} from '../../features/seller/sellerBillingActions';

const authHeaders = (): Record<string, string> => {
  const token = localStorage.getItem('kurali_auth_token');
  if (!token) throw new Error('Your seller session has expired. Sign in again.');
  return { Authorization: 'Bearer ' + token };
};

const dateLabel = (value?: string | null): string => {
  if (!value) return 'Date unavailable';
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? 'Date unavailable' : date.toLocaleDateString('en-IN');
};

const billingActions = createSellerBillingActions(
  (input, init) => fetch(input, init),
  API_BASE_URL,
  authHeaders,
);

export const SellerBillingWorkspace: React.FC = () => {
  const [data, setData] = useState<SellerBillingData | null>(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [downloading, setDownloading] = useState<string | null>(null);
  const [downloadRetryInvoiceId, setDownloadRetryInvoiceId] = useState<string | null>(null);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [amount, setAmount] = useState('');
  const [method, setMethod] = useState('UPI');
  const [reference, setReference] = useState('');
  const [note, setNote] = useState('');

  const refresh = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      setData(await billingActions.loadBilling());
    } catch (loadError: unknown) {
      setError(loadError instanceof Error ? loadError.message : 'Unable to load seller billing.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { void refresh(); }, [refresh]);

  const downloadInvoice = async (invoice: SellerBillingInvoice) => {
    setDownloading(invoice.INVOICE_ID);
    setError('');
    try {
      const blob = await billingActions.downloadInvoice(invoice.INVOICE_ID);
      setDownloadRetryInvoiceId(null);
      const url = URL.createObjectURL(blob);
      const anchor = document.createElement('a');
      anchor.href = url;
      anchor.download = 'kuraliupdates-' + invoice.INVOICE_ID + '.pdf';
      document.body.appendChild(anchor);
      anchor.click();
      anchor.remove();
      URL.revokeObjectURL(url);
    } catch (downloadError: unknown) {
      setDownloadRetryInvoiceId(invoice.INVOICE_ID);
      setError(downloadError instanceof Error ? downloadError.message : 'Unable to download invoice PDF.');
    } finally {
      setDownloading(null);
    }
  };

  const submit = async (event: React.FormEvent) => {
    event.preventDefault();
    setBusy(true);
    setError('');
    setSuccess('');
    const payload: SellerTopupPayload = { amount: Number(amount), method, reference, note };
    try {
      const result = await billingActions.submitTopup(payload);
      setSuccess(result.message || 'Top-up submitted for verification.');
      setAmount('');
      setReference('');
      setNote('');
      await refresh();
    } catch (submitError: unknown) {
      setError(submitError instanceof Error ? submitError.message : 'Unable to submit top-up.');
    } finally {
      setBusy(false);
    }
  };

  const summaryMetrics = useMemo(() => data ? [
    ['Prepaid received', data.prepaidReceived],
    ['Prepaid consumed', data.prepaidConsumed],
    ['Prepaid balance', data.prepaidBalance],
    ['Total current dues', data.grossDue],
    ['Net commission ledger', data.commissionNet],
    ['Subscription outstanding', data.subscriptionOutstanding],
  ] as const : [], [data]);

  if (loading && !data) {
    return <div role="status" aria-live="polite" className="rounded-2xl border bg-white p-6 text-sm text-slate-600">Loading seller billing…</div>;
  }

  return (
    <div className="space-y-5">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-base font-black text-slate-950">Billing & prepaid balance</h2>
          <p className="mt-1 text-xs text-slate-600">KuraliUpdates charges are separate from money customers pay directly to your shop.</p>
        </div>
        <button type="button" onClick={() => void refresh()} disabled={loading}
          className="min-h-11 rounded-lg border border-slate-300 bg-white px-4 text-xs font-bold text-slate-800 disabled:opacity-50">Refresh</button>
      </header>

      {error && (
        <div role="alert" aria-live="assertive" className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-rose-200 bg-rose-50 p-3 text-sm text-rose-800">
          <span>{error}</span>
          <button type="button" onClick={() => {
            const retryInvoice = downloadRetryInvoiceId ? data?.invoices.find(invoice => invoice.INVOICE_ID === downloadRetryInvoiceId) : undefined;
            if (retryInvoice) void downloadInvoice(retryInvoice);
            else void refresh();
          }} disabled={loading || downloading !== null}
            className="min-h-11 rounded-lg border border-rose-300 px-4 text-xs font-bold disabled:opacity-50">
            {downloadRetryInvoiceId ? 'Retry PDF download' : 'Refresh data'}
          </button>
        </div>
      )}
      {success && <p role="status" aria-live="polite" className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-800">{success}</p>}

      <SellerCreditNoticesPanel />

      {data && (
        <>
          <section aria-labelledby="seller-billing-position" className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <article className="rounded-2xl border border-amber-200 bg-amber-50 p-4">
              <h3 id="seller-billing-position" className="text-xs font-bold text-amber-950">Amount due to KuraliUpdates</h3>
              <p className="mt-2 text-2xl font-black tabular-nums text-slate-950">{formatSellerBillingMoney(data.outstandingAmount)}</p>
              <p className="mt-1 text-[11px] text-slate-700">Unpaid charges after verified prepaid credit is applied.</p>
            </article>
            <article className="rounded-2xl border border-emerald-200 bg-emerald-50 p-4">
              <h3 className="text-xs font-bold text-emerald-950">Available prepaid credit</h3>
              <p className="mt-2 text-2xl font-black tabular-nums text-slate-950">{formatSellerBillingMoney(data.availableCredit)}</p>
              <p className="mt-1 text-[11px] text-slate-700">Verified balance available after unbilled charges.</p>
            </article>
          </section>

          <details className="rounded-2xl border border-slate-200 bg-white">
            <summary className="flex min-h-11 cursor-pointer items-center justify-between gap-3 px-4 py-3 text-sm font-bold text-slate-800">
              Account summary <span className="text-xs font-medium text-slate-500">View all balances</span>
            </summary>
            <div className="grid grid-cols-1 gap-3 border-t border-slate-100 p-3 sm:grid-cols-2 xl:grid-cols-3">
              {summaryMetrics.map(([label, value]) => (
                <article key={label} className="rounded-xl bg-slate-50 p-3">
                  <p className="text-xs font-semibold text-slate-600">{label}</p>
                  <p className="mt-1 text-lg font-black tabular-nums text-slate-950">{formatSellerBillingMoney(value)}</p>
                </article>
              ))}
            </div>
          </details>

          <p className="rounded-xl border border-slate-200 bg-slate-50 p-3 text-xs leading-relaxed text-slate-700">
            {data.notice} A top-up stays pending until an administrator verifies the transaction reference. No automatic bank debit occurs.
          </p>

          <section className="rounded-2xl border border-slate-200 bg-white p-4" aria-labelledby="seller-topup-title">
            <h3 id="seller-topup-title" className="text-sm font-extrabold text-slate-950">Add prepaid balance</h3>
            <p className="mt-1 text-xs leading-relaxed text-slate-600">First transfer funds to KuraliUpdates using payment instructions shared by an administrator. Then submit the transaction reference here. Your balance changes only after verification.</p>
            <form onSubmit={submit} className="mt-4 grid grid-cols-1 gap-3 sm:grid-cols-2">
              <label className="text-xs font-semibold text-slate-800">Amount (₹)
                <input required type="number" min="1" max="1000000" step="0.01" value={amount}
                  onChange={event => setAmount(event.target.value)}
                  className="mt-1 min-h-11 w-full rounded-xl border border-slate-300 px-3 text-sm" />
              </label>
              <label className="text-xs font-semibold text-slate-800">Payment method
                <select value={method} onChange={event => setMethod(event.target.value)}
                  className="mt-1 min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3 text-sm">
                  <option value="UPI">UPI</option>
                  <option value="BANK_TRANSFER">Bank transfer</option>
                </select>
              </label>
              <label className="text-xs font-semibold text-slate-800 sm:col-span-2">UTR / transaction reference
                <input required minLength={6} maxLength={100} value={reference}
                  onChange={event => setReference(event.target.value)}
                  className="mt-1 min-h-11 w-full rounded-xl border border-slate-300 px-3 text-sm"
                  placeholder="Enter bank or UPI transaction reference" />
              </label>
              <label className="text-xs font-semibold text-slate-800 sm:col-span-2">Note (optional)
                <input maxLength={500} value={note} onChange={event => setNote(event.target.value)}
                  className="mt-1 min-h-11 w-full rounded-xl border border-slate-300 px-3 text-sm" />
              </label>
              <button type="submit" disabled={busy}
                className="min-h-11 rounded-xl bg-slate-900 px-4 py-2 text-sm font-bold text-white disabled:opacity-50 sm:col-span-2">
                {busy ? 'Submitting…' : 'Submit for verification'}
              </button>
            </form>
          </section>

          <SellerBillingCompletionPanel topups={data.topups} onRefresh={refresh} />

          <section className="space-y-3" aria-labelledby="seller-charge-history">
            <div>
              <h3 id="seller-charge-history" className="text-sm font-extrabold text-slate-950">Charges by order</h3>
              <p className="mt-1 text-xs text-slate-600">Commission and configured seller platform charges recorded against eligible orders.</p>
            </div>
            {data.orderCharges.length === 0 ? (
              <p className="rounded-xl border border-dashed border-slate-300 bg-white p-4 text-xs text-slate-600">No order charges have been recorded yet.</p>
            ) : data.orderCharges.map((row, index) => (
              <article key={row.LEDGER_ID || index} className="rounded-xl border border-slate-200 bg-white p-3">
                <div className="flex flex-wrap items-start justify-between gap-2">
                  <p className="text-xs font-extrabold text-slate-900">Order {row.ORDER_ID ? '#' + row.ORDER_ID : '—'} · {String(row.ENTRY_TYPE || 'CHARGE').replaceAll('_', ' ')}</p>
                  <p className="text-sm font-black tabular-nums text-slate-950">{formatSellerBillingMoney(row.AMOUNT)}</p>
                </div>
                <p className="mt-1 text-xs text-slate-700">{row.DESCRIPTION || 'Seller charge ledger entry'}</p>
                <p className="mt-1 text-[11px] text-slate-500">Basis {formatSellerBillingMoney(row.BASIS_AMOUNT)} · Rate {row.RATE ?? '—'}% · {dateLabel(row.CREATED_AT)}</p>
              </article>
            ))}
          </section>

          <section className="space-y-3" aria-labelledby="seller-prepaid-history">
            <h3 id="seller-prepaid-history" className="text-sm font-extrabold text-slate-950">Prepaid top-up history</h3>
            {data.topups.length === 0 ? (
              <p className="rounded-xl border border-dashed border-slate-300 bg-white p-4 text-xs text-slate-600">No top-ups submitted yet.</p>
            ) : data.topups.map(row => (
              <article key={row.TOPUP_ID} className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-200 bg-white p-3">
                <div className="min-w-0">
                  <p className="text-sm font-bold text-slate-900">{formatSellerBillingMoney(row.AMOUNT)} · {row.PAYMENT_METHOD}</p>
                  <p className="mt-1 break-all text-[11px] text-slate-600">Reference: {row.PAYMENT_REFERENCE} · {dateLabel(row.SUBMITTED_AT)}</p>
                  {row.REVIEW_NOTE && <p className="mt-1 text-xs text-rose-700">{row.REVIEW_NOTE}</p>}
                </div>
                <span className={'rounded-full border px-3 py-1 text-[11px] font-bold ' + sellerBillingStatusTone(row.STATUS)}>{row.STATUS}</span>
              </article>
            ))}
          </section>

          <section className="space-y-3" aria-labelledby="seller-invoice-history">
            <h3 id="seller-invoice-history" className="text-sm font-extrabold text-slate-950">Monthly KuraliUpdates commercial statements</h3>
            <p className="text-xs text-slate-600">These statements show seller charges payable to KuraliUpdates. They are not GST/tax invoices; tax treatment remains separately unassessed unless explicitly shown.</p>
            {data.invoices.length === 0 ? (
              <p className="rounded-xl border border-dashed border-slate-300 bg-white p-4 text-xs text-slate-600">No commercial billing statements have been issued yet.</p>
            ) : data.invoices.map(invoice => (
              <article key={invoice.INVOICE_ID} className="rounded-xl border border-slate-200 bg-white p-3">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div className="min-w-0">
                    <p className="break-all text-xs font-extrabold text-slate-900">{invoice.INVOICE_ID}</p>
                    <p className="mt-1 text-[11px] text-slate-600">{dateLabel(invoice.PERIOD_START)} – {dateLabel(invoice.PERIOD_END)} · Due {dateLabel(invoice.DUE_DATE)}</p>
                    <p className="mt-1 text-[11px] font-semibold text-slate-600">{invoice.DOCUMENT_TYPE === 'STATUTORY_TAX_INVOICE' && Number(invoice.STATUTORY_ENABLED) === 1 ? 'Statutory tax invoice' : 'Commercial statement · Not a GST/tax invoice'} · Tax {invoice.TAX_STATUS === 'CONFIGURED' ? 'configured' : invoice.TAX_STATUS === 'REVIEW_REQUIRED' ? 'requires review' : 'not assessed'}</p>
                  </div>
                  <div className="flex items-center gap-2">
                    <span className={'rounded-full border px-3 py-1 text-[11px] font-bold ' + sellerBillingStatusTone(invoice.STATUS)}>{invoice.STATUS}</span>
                    <button type="button" onClick={() => void downloadInvoice(invoice)} disabled={downloading === invoice.INVOICE_ID}
                      className="min-h-11 rounded-lg border border-slate-300 px-3 text-xs font-bold text-slate-800 disabled:opacity-50">
                      {downloading === invoice.INVOICE_ID ? 'Preparing…' : 'Download PDF'}
                    </button>
                  </div>
                </div>
                <div className="mt-3 grid grid-cols-2 gap-2 rounded-lg bg-slate-50 p-3 text-xs sm:grid-cols-3 lg:grid-cols-5">
                  <div><p className="text-slate-600">Total</p><strong className="mt-1 block tabular-nums">{formatSellerBillingMoney(invoice.TOTAL_AMOUNT)}</strong></div>
                  <div><p className="text-slate-600">Paid</p><strong className="mt-1 block tabular-nums">{formatSellerBillingMoney(invoice.PAID_AMOUNT)}</strong></div>
                  <div><p className="text-slate-600">Credit notes</p><strong className="mt-1 block tabular-nums">{formatSellerBillingMoney(invoice.CREDIT_NOTE_AMOUNT)}</strong></div>
                  <div><p className="text-slate-600">Debit notes</p><strong className="mt-1 block tabular-nums">{formatSellerBillingMoney(invoice.DEBIT_NOTE_AMOUNT)}</strong></div>
                  <div><p className="text-slate-600">Due</p><strong className="mt-1 block tabular-nums">{formatSellerBillingMoney(invoice.OUTSTANDING_AMOUNT)}</strong></div>
                </div>
              </article>
            ))}
          </section>

          <section className="rounded-xl border border-slate-200 bg-white p-3">
            <h3 className="text-xs font-extrabold text-slate-900">Subscription invoices</h3>
            <p className="mt-1 text-xs leading-relaxed text-slate-600">Existing subscription invoices remain under Purchase bills → Your KuraliUpdates plan. They are included in the outstanding balance above.</p>
          </section>
        </>
      )}
    </div>
  );
};
