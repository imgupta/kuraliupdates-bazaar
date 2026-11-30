import React, { useState } from 'react';
import { API_BASE_URL } from '../../services/http/apiConfig';

const localDate = (d: Date) => d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0');
const money = (value: unknown) => new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' }).format(Number(value || 0));

async function read(response: Response) {
  const raw = await response.text();
  let data: any = {};
  try { data = raw ? JSON.parse(raw) : {}; } catch { /* surfaced below */ }
  if (!response.ok) throw new Error(data.message || data.detail || 'Report request failed (' + response.status + ')');
  return data;
}

export const AdminSellerFinancialReports: React.FC = () => {
  const now = new Date();
  const [from, setFrom] = useState(localDate(new Date(now.getFullYear(), now.getMonth(), 1)));
  const [to, setTo] = useState(localDate(now));
  const [report, setReport] = useState<any>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  const load = async () => {
    if (!from || !to || to < from) { setError('Choose a valid report date range.'); return; }
    const token = localStorage.getItem('kurali_auth_token');
    if (!token) { setError('Admin session expired. Sign in again.'); return; }
    setBusy(true); setError('');
    try {
      const params = new URLSearchParams({ from, to });
      const result = await read(await fetch(API_BASE_URL + '/admin/seller-financial-reports/summary?' + params.toString(), {
        headers: { Authorization: 'Bearer ' + token }, cache: 'no-store',
      }));
      setReport(result);
    } catch (e: any) { setError(e.message || 'Unable to load financial report.'); }
    finally { setBusy(false); }
  };

  const download = () => {
    if (!report) return;
    const rows: Array<[string, unknown]> = [
      ['Period start', report.periodStart], ['Period end', report.periodEnd],
      ['Product GMV (not KU revenue)', report.productGmv], ['Discounts', report.discounts],
      ['Commission accrued', report.commissionAccrued], ['Commission reversed', report.commissionReversed],
      ['Net commission revenue', report.commissionRevenueNet], ['Seller platform fee charges', report.sellerPlatformFeeCharges],
      ['KU recognized seller-charge revenue', report.kuRevenueRecognizedFromSellerCharges],
      ['Buyer delivery fees (recognition unresolved)', report.buyerDeliveryFees],
      ['Buyer platform fees (recognition unresolved)', report.buyerPlatformFees],
      ['Invoices issued', report.invoicesIssued], ['Invoice paid amount', report.invoicePaidAmount],
      ['Credit notes issued', report.creditNotesIssued], ['Invoice outstanding after credits', report.invoiceOutstandingAfterCredits],
      ['Verified prepaid receipts', report.verifiedPrepaidReceipts], ['Prepaid allocated', report.prepaidAllocated],
      ['Prepaid restored', report.prepaidRestored], ['Seller-confirmed return refunds (not independently verified)', report.sellerConfirmedReturnRefunds],
      ['Seller-reported adjustment refunds (not independently verified)', report.sellerReportedAdjustmentRefunds],
      ['Processed admin refunds', report.processedAdminRefunds],
      ['Admin refund product commission basis', report.adminRefundProductCommissionBasis],
      ['Admin refunds with unknown historical basis', report.adminRefundsWithUnknownCommissionBasis],
      ['Admin-recorded external refunds processed (not KU cash outflow)', report.processedAdminRefunds],
      ['Admin-recorded external refunds pending', report.pendingAdminRefunds], ['Admin commission refund basis', report.adminCommissionRefundBasis], ['Processed historical admin refunds with unknown basis', report.processedAdminRefundsWithUnknownBasis],
      ['Tax assessment', report.taxAssessment], ['Unassessed tax components', report.unassessedTaxComponentCount], ['Not-applicable source tax components (not legal conclusion)', report.notApplicableTaxComponentCount], ['Delivery recognition', report.deliveryRevenueRecognition],
    ];
    const cell = (v: unknown) => '"' + String(v ?? '').replace(/"/g, '""') + '"';
    const csv = [['Metric', 'Value'].map(cell).join(','), ...rows.map(row => row.map(cell).join(','))].join('\n');
    const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }));
    const a = document.createElement('a'); a.href = url; a.download = 'kuraliupdates-financial-report-' + from + '-to-' + to + '.csv';
    document.body.appendChild(a); a.click(); a.remove(); window.setTimeout(() => URL.revokeObjectURL(url), 1000);
  };

  const cards = report ? [
    ['Product GMV (not KU revenue)', money(report.productGmv)],
    ['Net commission revenue', money(report.commissionRevenueNet)],
    ['Seller platform fee charges', money(report.sellerPlatformFeeCharges)],
    ['KU revenue from seller charges', money(report.kuRevenueRecognizedFromSellerCharges)],
    ['Invoices issued', money(report.invoicesIssued)],
    ['Invoice outstanding after credits', money(report.invoiceOutstandingAfterCredits)],
    ['Verified prepaid receipts', money(report.verifiedPrepaidReceipts)],
    ['Prepaid restored', money(report.prepaidRestored)],
  ] : [];

  return <section className="space-y-3 rounded-2xl border bg-white p-4">
    <header><h2 className="text-base font-black text-slate-950">Financial reports and reconciliation</h2><p className="mt-1 text-xs text-slate-600">GMV, platform revenue, invoices, verified seller payments, prepaid allocations, refunds and tax assessment are shown separately. Buyer-to-seller direct payments are not KU cash receipts.</p></header>
    {error && <p role="alert" className="rounded-lg bg-rose-50 p-3 text-sm text-rose-800">{error}</p>}
    <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
      <label className="text-xs font-semibold">From<input type="date" className="mt-1 min-h-10 w-full rounded-lg border px-3 text-sm" value={from} onChange={e => setFrom(e.target.value)}/></label>
      <label className="text-xs font-semibold">To<input type="date" className="mt-1 min-h-10 w-full rounded-lg border px-3 text-sm" value={to} onChange={e => setTo(e.target.value)}/></label>
      <div className="flex items-end"><button type="button" disabled={busy} onClick={() => void load()} className="min-h-10 rounded-lg bg-slate-900 px-4 text-xs font-bold text-white disabled:opacity-50">{busy ? 'Loading…' : 'Generate report'}</button></div>
    </div>
    {report && <>
      <div className="flex flex-wrap items-center justify-between gap-2"><p className="text-xs text-slate-600">{report.periodStart} to {report.periodEnd} · {report.orderCount} orders · {report.snapshotOrderCount} snapshot-backed · {report.legacyOrdersWithoutSnapshot} legacy orders excluded from GMV</p><button type="button" onClick={download} className="min-h-9 rounded-lg border px-3 text-xs font-bold">Export report CSV</button></div>
      <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">{cards.map(([label,value]) => <div key={label} className="rounded-lg border bg-slate-50 p-3"><p className="text-[10px] text-slate-500">{label}</p><strong className="text-sm">{value}</strong></div>)}</div>
      <div className="overflow-x-auto rounded-lg border"><table className="w-full min-w-[560px] text-left text-xs"><tbody>
        <tr className="border-b"><th className="p-2">Discounts</th><td className="p-2 text-right">{money(report.discounts)}</td></tr>
        <tr className="border-b"><th className="p-2">Commission accrued / reversed</th><td className="p-2 text-right">{money(report.commissionAccrued)} / {money(report.commissionReversed)}</td></tr>
        <tr className="border-b"><th className="p-2">Buyer delivery fees (unresolved supplier)</th><td className="p-2 text-right">{money(report.buyerDeliveryFees)}</td></tr>
        <tr className="border-b"><th className="p-2">Buyer platform fees (recognition unresolved)</th><td className="p-2 text-right">{money(report.buyerPlatformFees)}</td></tr>
        <tr className="border-b"><th className="p-2">Invoice paid / credit notes</th><td className="p-2 text-right">{money(report.invoicePaidAmount)} / {money(report.creditNotesIssued)}</td></tr>
        <tr className="border-b"><th className="p-2">Prepaid allocated / restored</th><td className="p-2 text-right">{money(report.prepaidAllocated)} / {money(report.prepaidRestored)}</td></tr>
        <tr className="border-b"><th className="p-2">Seller-confirmed return refunds</th><td className="p-2 text-right">{money(report.sellerConfirmedReturnRefunds)}</td></tr>
        <tr><th className="p-2">Seller-reported adjustment refunds (not independently verified)</th><td className="p-2 text-right">{money(report.sellerReportedAdjustmentRefunds)}</td></tr>
        <tr className="border-t"><th className="p-2">Processed admin refunds</th><td className="p-2 text-right">{money(report.processedAdminRefunds)}</td></tr>
        <tr><th className="p-2">Admin refund product commission basis</th><td className="p-2 text-right">{money(report.adminRefundProductCommissionBasis)}</td></tr>
        <tr><th className="p-2">Admin refunds with unknown historical basis</th><td className="p-2 text-right">{report.adminRefundsWithUnknownCommissionBasis || 0}</td></tr>
        <tr className="border-b"><th className="p-2">Admin refunds processed (provider reference not independently verified)</th><td className="p-2 text-right">{money(report.processedAdminRefunds)}</td></tr>
        <tr className="border-b"><th className="p-2">Admin refunds pending</th><td className="p-2 text-right">{money(report.pendingAdminRefunds)}</td></tr>
        <tr className="border-b"><th className="p-2">Admin commission refund basis</th><td className="p-2 text-right">{money(report.adminCommissionRefundBasis)}</td></tr>
        <tr><th className="p-2">Processed historical admin refunds with unknown commission basis</th><td className="p-2 text-right">{Number(report.processedAdminRefundsWithUnknownBasis || 0)}</td></tr>
      </tbody></table></div>
      <div className="rounded-lg border p-3 text-xs"><strong>Tax assessment: {report.taxAssessment}</strong><p className="mt-1 text-slate-600">Tax components are reported only where the source component is explicitly CONFIGURED. Unassessed tax is not presented as zero-rated or exempt.</p><p className="mt-1 text-slate-600">Buyer platform-fee and delivery revenue recognition remain unresolved until the supplier model and tax classification are approved.</p></div>
      <div className="rounded-lg bg-slate-50 p-3 text-xs"><strong>Tax component breakdown</strong>{(report.taxComponents || []).length === 0 ? <p className="mt-1 text-slate-500">No configured tax component rows in this period.</p> : <ul className="mt-1 space-y-1">{report.taxComponents.map((row: any) => <li key={row.COMPONENT_TYPE}>{row.COMPONENT_TYPE}: configured tax {money(row.CONFIGURED_TAX_AMOUNT)} · unassessed {row.UNASSESSED_COMPONENTS || 0} · not applicable {row.NOT_APPLICABLE_COMPONENTS || 0}</li>)}</ul>}</div>
      <ul className="list-disc space-y-1 rounded-lg bg-slate-50 p-3 pl-7 text-[11px] text-slate-600">{(report.notes || []).map((note: string) => <li key={note}>{note}</li>)}</ul>
      <p className="text-[11px] text-slate-500">GMV/tax components use order placement date; commission and seller charges use posting date; invoices use issue date; credit notes use their own issue date; prepaid movements/refunds use ledger/completion timestamps. Recognized revenue is not the same as GMV, invoice billing or cash collection.</p>
    </>}
  </section>;
};
