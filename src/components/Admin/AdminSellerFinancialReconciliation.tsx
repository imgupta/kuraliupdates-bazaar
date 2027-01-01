import React, { useCallback, useMemo, useState } from 'react';
import { API_BASE_URL } from '../../services/http/apiConfig';

const auth = () => {
  const token = '';
  
  return {};
};
async function read(response: Response) {
  const raw = await response.text();
  let data: any = {};
  try { data = raw ? JSON.parse(raw) : {}; } catch { /* handled below */ }
  if (!response.ok) throw new Error(data.message || data.detail || 'Request failed (' + response.status + ')');
  return data;
}
function paise(value: unknown) {
  if (typeof value !== 'number' && typeof value !== 'string') return null;
  const parts = /^(-?)(\d+)(?:\.(\d{1,2}))?$/.exec(String(value));
  if (!parts) return null;
  const amount = Number(parts[1] + parts[2] + (parts[3] || '').padEnd(2, '0'));
  return Number.isSafeInteger(amount) ? amount : null;
}
const money = (value: unknown) => paise(value) === null ? 'Unavailable' :
  new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' }).format(Number(value));

function validPreview(data: any, sellerId: string, periodStart: string) {
  const end = new Date(periodStart);
  end.setUTCMonth(end.getUTCMonth() + 1, 0);
  if (!sellerId || typeof data?.previewRevision !== 'string' || !/^[a-f0-9]{64}$/.test(data?.previewRevision ?? '') || data?.sellerId !== sellerId || data.periodStart !== periodStart
      || data.periodEnd !== end.toISOString().slice(0, 10) || data.currency !== 'INR'
      || data.taxAmount !== null || !Array.isArray(data.lines) || data.lines.length !== data.lineCount
      || typeof data.canIssue !== 'boolean') return false;
  let sum = 0;
  const sources = new Set<string>();
  for (const line of data.lines) {
    const amount = paise(line?.LINE_AMOUNT);
    if (amount === null || !line.SOURCE_TYPE || !line.SOURCE_ID) return false;
    const key = JSON.stringify([line.SOURCE_TYPE, line.SOURCE_ID]);
    if (sources.has(key)) return false;
    sources.add(key);
    sum += amount;
    if (!Number.isSafeInteger(sum)) return false;
  }
  return paise(data.subtotal) === sum && paise(data.totalAmount) === sum
    && (!data.canIssue || (sum > 0 && data.existingInvoice === null));
}
const count = (value: unknown) => typeof value === 'number' && Number.isSafeInteger(value) && value >= 0 ? value : 'Unavailable';
const dateValue = (date: Date) => date.getFullYear() + '-' + String(date.getMonth() + 1).padStart(2, '0') + '-' + String(date.getDate()).padStart(2, '0');
const priorMonth = (() => { const now = new Date(); return new Date(now.getFullYear(), now.getMonth() - 1, 1); })();

export const AdminSellerFinancialReconciliation: React.FC = () => {
  const [query, setQuery] = useState('');
  const [sellers, setSellers] = useState<any[]>([]);
  const [sellerId, setSellerId] = useState('');
  const [from, setFrom] = useState(dateValue(priorMonth));
  const [to, setTo] = useState(dateValue(new Date(priorMonth.getFullYear(), priorMonth.getMonth() + 1, 0)));
  const [orderStatus, setOrderStatus] = useState('');
  const [paymentStatus, setPaymentStatus] = useState('');
  const [invoiceStatus, setInvoiceStatus] = useState('');
  const [orders, setOrders] = useState<any[]>([]);
  const [summary, setSummary] = useState<any>(null);
  const [issues, setIssues] = useState<any[]>([]);
  const [page, setPage] = useState(0);
  const [totalOrders, setTotalOrders] = useState(0);
  const [issuedInvoiceId, setIssuedInvoiceId] = useState('');
  const [expanded, setExpanded] = useState<Record<string, any>>({});
  const [preview, setPreview] = useState<any>(null);
  const [emailStatus, setEmailStatus] = useState<any>(null);
  const [busy, setBusy] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const clearSelection = () => {
    setSummary(null); setIssues([]); setOrders([]); setExpanded({}); setTotalOrders(0);
    setPage(0); setPreview(null); setEmailStatus(null); setIssuedInvoiceId('');
    setNotice(''); setError('');
  };

  const selectedSeller = useMemo(() => sellers.find(row => row.SELLER_ID === sellerId), [sellers, sellerId]);
  const searchSellers = useCallback(async () => {
    setBusy('search'); setError('');
    try {
      const result = await read(await fetch(API_BASE_URL + '/admin/seller-financial-reconciliation/sellers?q=' + encodeURIComponent(query), { headers: auth(), cache: 'no-store' }));
      clearSelection(); setSellerId('');
      setSellers(Array.isArray(result) ? result : []);
    } catch (e: any) { setError(e.message || 'Unable to search sellers.'); }
    finally { setBusy(''); }
  }, [query]);

  const loadOrders = useCallback(async (targetPage = page) => {
    if (!sellerId) { setOrders([]); return; }
    if (!from || !to || to < from) { setError('Select a valid reconciliation date range.'); return; }
    setBusy('orders'); setError(''); setNotice(''); setPreview(null); setExpanded({}); setSummary(null); setIssues([]);
    try {
      const params = new URLSearchParams({ from, to, page: String(targetPage), size: '50' });
      if (orderStatus) params.set('orderStatus', orderStatus);
      if (paymentStatus) params.set('paymentStatus', paymentStatus);
      if (invoiceStatus) params.set('invoiceStatus', invoiceStatus);
      const summaryParams = new URLSearchParams({ from, to });
      if (orderStatus) summaryParams.set('orderStatus', orderStatus);
      if (paymentStatus) summaryParams.set('paymentStatus', paymentStatus);
      if (invoiceStatus) summaryParams.set('invoiceStatus', invoiceStatus);
      const [result, summaryResult, issueResult] = await Promise.all([
        read(await fetch(API_BASE_URL + '/admin/seller-financial-reconciliation/sellers/' + encodeURIComponent(sellerId) + '/orders?' + params.toString(), { headers: auth(), cache: 'no-store' })),
        read(await fetch(API_BASE_URL + '/admin/seller-financial-reconciliation/sellers/' + encodeURIComponent(sellerId) + '/summary?' + summaryParams.toString(), { headers: auth(), cache: 'no-store' })),
        read(await fetch(API_BASE_URL + '/admin/seller-financial-reconciliation/sellers/' + encodeURIComponent(sellerId) + '/issues?' + summaryParams.toString(), { headers: auth(), cache: 'no-store' })),
      ]);
      setOrders(Array.isArray(result.items) ? result.items : []);
      setTotalOrders(Number(result.total || 0));
      setSummary(summaryResult);
      if (!Array.isArray(issueResult) || issueResult.some(i => !i?.ORDER_ID || !i.ISSUE_CODE || !i.ISSUE_DESCRIPTION)) {
        setSummary(null);
        throw new Error('Review issues unavailable. Reload reconciliation.');
      }
      setIssues(issueResult);
      setPage(targetPage);
    } catch (e: any) { setError(e.message || 'Unable to load seller orders.'); }
    finally { setBusy(''); }
  }, [sellerId, from, to, orderStatus, paymentStatus, invoiceStatus, page]);

  const toggleDetail = async (orderId: string) => {
    if (expanded[orderId]) { setExpanded(v => { const next = { ...v }; delete next[orderId]; return next; }); return; }
    setBusy(orderId); setError('');
    try {
      const detail = await read(await fetch(API_BASE_URL + '/admin/seller-financial-reconciliation/sellers/' + encodeURIComponent(sellerId) + '/orders/' + encodeURIComponent(orderId), { headers: auth(), cache: 'no-store' }));
      setExpanded(v => ({ ...v, [orderId]: detail }));
    } catch (e: any) { setError(e.message || 'Unable to load order details.'); }
    finally { setBusy(''); }
  };

  const exportAllCsv = async () => {
    if (!sellerId) return;
    setBusy('export'); setError('');
    try {
      const allRows: any[] = [];
      const totalPages = Math.ceil(totalOrders / 100);
      for (let current = 0; current < totalPages; current++) {
        const params = new URLSearchParams({ from, to, page: String(current), size: '100' });
        if (orderStatus) params.set('orderStatus', orderStatus);
        if (paymentStatus) params.set('paymentStatus', paymentStatus);
        if (invoiceStatus) params.set('invoiceStatus', invoiceStatus);
        const result = await read(await fetch(API_BASE_URL + '/admin/seller-financial-reconciliation/sellers/' + encodeURIComponent(sellerId) + '/orders?' + params.toString(), { headers: auth(), cache: 'no-store' }));
        allRows.push(...(Array.isArray(result.items) ? result.items : []));
        if (!result.items?.length) break;
      }
      const columns = ['ORDER_ID','PLACED_AT','ORDER_STATUS','PAYMENT_STATUS','PRODUCT_SUBTOTAL','PRODUCT_TAX_AMOUNT','BUYER_DELIVERY_FEE','BUYER_PLATFORM_FEE','BUYER_SERVICE_TAX_AMOUNT','COMMISSION_NET','SELLER_PLATFORM_CHARGES','INVOICE_ID','INVOICE_STATUS','SNAPSHOT_HASH'];
      const cell = (value: unknown) => '"' + String(value ?? '').replace(/"/g, '""') + '"';
      const csv = [columns.join(','), ...allRows.map(row => columns.map(key => cell(row[key])).join(','))].join('\n');
      const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }));
      const anchor = document.createElement('a'); anchor.href = url; anchor.download = 'seller-reconciliation-' + sellerId + '-' + from + '-to-' + to + '.csv';
      document.body.appendChild(anchor); anchor.click(); anchor.remove(); window.setTimeout(() => URL.revokeObjectURL(url), 1000);
      setNotice('Exported ' + allRows.length + ' of ' + totalOrders + ' matching rows.');
    } catch (e: any) { setError(e.message || 'Unable to export reconciliation CSV.'); }
    finally { setBusy(''); }
  };

  const loadPreview = async () => {
    if (!sellerId) return;
    const periodStart = from.slice(0, 7) + '-01';
    if (!from || !to || to < from) { setError('Select a valid reconciliation date range.'); return; }
    setPreview(null); setBusy('preview'); setError(''); setNotice('');
    try {
      const result = await read(await fetch(API_BASE_URL + '/admin/seller-billing/sellers/' + encodeURIComponent(sellerId) + '/invoices/preview?periodStart=' + encodeURIComponent(periodStart), { headers: auth(), cache: 'no-store' }));
      if (!validPreview(result, sellerId, periodStart)) throw new Error('Invalid statement preview. Reload before issuing.');
      setPreview(result);
      setEmailStatus(null);
    } catch (e: any) { setError(e.message || 'Unable to preview invoice.'); }
    finally { setBusy(''); }
  };

  const generateInvoice = async () => {
    if (busy || !preview?.canIssue || !validPreview(preview, sellerId, from.slice(0, 7) + '-01')) return;
    const periodStart = String(preview.periodStart);
    if (!window.confirm('Issue the commercial billing statement for ' + (selectedSeller?.STORE_NAME || sellerId) + ' for ' + periodStart + '? This does not issue a GST tax invoice.')) return;
    setBusy('generate'); setError(''); setNotice('');
    try {
      setPreview(null);
      const current = await read(await fetch(API_BASE_URL + '/admin/seller-billing/sellers/' + encodeURIComponent(sellerId) + '/invoices/preview?periodStart=' + encodeURIComponent(periodStart), { headers: auth(), cache: 'no-store' }));
      if (!validPreview(current, sellerId, periodStart) || !current.canIssue || current.previewRevision !== preview.previewRevision
          || JSON.stringify(current.lines) !== JSON.stringify(preview.lines)) {
        throw new Error('Statement changed. Preview again before issuing.');
      }
      const result = await read(await fetch(API_BASE_URL + '/admin/seller-billing/sellers/' + encodeURIComponent(sellerId) + '/invoices?periodStart=' + encodeURIComponent(periodStart) + '&previewRevision=' + encodeURIComponent(preview.previewRevision), { method: 'POST', headers: auth() }));
      const newInvoiceId = String(result.invoiceId || result.INVOICE_ID || '');
      if (!newInvoiceId || (result.created !== true && result.idempotentReplay !== true)
          || (result.created === true && (result.sellerId !== sellerId || result.periodStart !== periodStart))) throw new Error('Statement status unknown. Check billing before retrying.');
      setIssuedInvoiceId(newInvoiceId);
      setPreview(null);
      setOrders([]); setSummary(null); setIssues([]); setExpanded({});
      setNotice(result.idempotentReplay ? 'Statement already exists for this period.'
        : paise(result.totalAmount) === paise(current.totalAmount) ? 'Commercial statement issued ' + newInvoiceId
        : 'Issued amount differs from preview. Review the statement immediately.');
      const status = await read(await fetch(API_BASE_URL + '/admin/seller-billing/invoices/' + encodeURIComponent(newInvoiceId) + '/email-status', { headers: auth(), cache: 'no-store' }));
      setEmailStatus(status);
    } catch (e: any) { setError(e.message || 'Invoice generation failed.'); }
    finally { setBusy(''); }
  };

  const downloadPdf = async (invoiceId: string) => {
    setBusy('pdf'); setError('');
    try {
      const response = await fetch(API_BASE_URL + '/admin/seller-billing/invoices/' + encodeURIComponent(invoiceId) + '/pdf', { headers: auth(), cache: 'no-store' });
      if (!response.ok) await read(response);
      const blob = await response.blob();
      const url = URL.createObjectURL(blob);
      const anchor = document.createElement('a'); anchor.href = url; anchor.download = invoiceId + '.pdf';
      document.body.appendChild(anchor); anchor.click(); anchor.remove(); window.setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (e: any) { setError(e.message || 'Unable to download statement PDF.'); }
    finally { setBusy(''); }
  };

  const input = 'mt-1 min-h-10 w-full rounded-lg border border-slate-300 bg-white px-3 text-sm';
  return <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-4">
    <fieldset disabled={Boolean(busy)} className="min-w-0 space-y-4">
    <header><h2 className="text-base font-black text-slate-950">Seller financial reconciliation</h2><p className="mt-1 text-xs text-slate-600">Review immutable order snapshots, seller charges, invoices and source references. Product GST is seller tax and is not KuraliUpdates revenue. Customer payments remain seller-direct.</p></header>
    {error && <p role="alert" className="rounded-lg bg-rose-50 p-3 text-sm text-rose-800">{error}</p>}
    {notice && <p role="status" className="rounded-lg bg-emerald-50 p-3 text-sm text-emerald-800">{notice}</p>}
    <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
      <label className="text-xs font-semibold">Search seller by store, owner, email or seller ID<input className={input} value={query} onChange={e => setQuery(e.target.value)} onKeyDown={e => { if (e.key === 'Enter') { e.preventDefault(); void searchSellers(); } }} placeholder="Store name or seller ID"/></label>
      <div className="flex items-end"><button type="button" disabled={busy === 'search'} onClick={() => void searchSellers()} className="min-h-10 rounded-lg border px-4 text-xs font-bold disabled:opacity-50">{busy === 'search' ? 'Searching…' : 'Search sellers'}</button></div>
      <label className="text-xs font-semibold sm:col-span-2">Select seller<select className={input} value={sellerId} onChange={e => { clearSelection(); setSellerId(e.target.value); }}><option value="">Choose a seller</option>{sellers.map(row => <option key={row.SELLER_ID} value={row.SELLER_ID}>{row.STORE_NAME} · {row.SELLER_ID}</option>)}</select></label>
      {selectedSeller && <p className="text-xs text-slate-600 sm:col-span-2">{selectedSeller.OWNER_NAME} · {selectedSeller.EMAIL} · GSTIN: {selectedSeller.GST_NUMBER || 'Not supplied / unverified'}</p>}
    </div>
    <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
      <label className="text-xs font-semibold">From<input type="date" className={input} value={from} onChange={e => { clearSelection(); setFrom(e.target.value); }}/></label>
      <label className="text-xs font-semibold">To<input type="date" className={input} value={to} onChange={e => { clearSelection(); setTo(e.target.value); }}/></label>
      <label className="text-xs font-semibold">Order status<select className={input} value={orderStatus} onChange={e => { clearSelection(); setOrderStatus(e.target.value); }}><option value="">All</option><option value="PENDING">Pending</option><option value="ACCEPTED">Accepted</option><option value="DELIVERED">Delivered</option><option value="CANCELLED">Cancelled</option></select></label>
      <label className="text-xs font-semibold">Payment status<select className={input} value={paymentStatus} onChange={e => { clearSelection(); setPaymentStatus(e.target.value); }}><option value="">All</option><option value="PENDING">Pending</option><option value="PAID">Paid</option><option value="REFUNDED">Refunded</option></select></label>
      <label className="text-xs font-semibold">Invoice status<select className={input} value={invoiceStatus} onChange={e => { clearSelection(); setInvoiceStatus(e.target.value); }}><option value="">All</option><option value="NOT_INVOICED">Not invoiced</option><option value="ISSUED">Issued</option><option value="PARTIALLY_PAID">Partially paid</option><option value="PAID">Paid</option><option value="VOID">Void</option></select></label>
    </div>
    <div className="flex flex-wrap gap-2"><button type="button" disabled={!sellerId || busy === 'orders'} onClick={() => void loadOrders()} className="min-h-10 rounded-lg bg-slate-900 px-4 text-xs font-bold text-white disabled:opacity-50">{busy === 'orders' ? 'Loading…' : 'Load reconciliation'}</button><button type="button" disabled={!sellerId || busy === 'preview'} onClick={() => void loadPreview()} className="min-h-10 rounded-lg border px-4 text-xs font-bold disabled:opacity-50">{busy === 'preview' ? 'Preparing…' : 'Preview monthly statement'}</button></div>
    {orders.length > 0 && <><div className="flex flex-wrap items-center justify-between gap-2"><p className="text-xs text-slate-600">Showing {orders.length} rows on page {page + 1} of {Math.max(1, Math.ceil(totalOrders / 50))} · {totalOrders} matching orders total. Summary cards cover the full selected period.</p><div className="flex flex-wrap gap-2"><button type="button" disabled={busy === 'export'} onClick={() => void exportAllCsv()} className="min-h-9 rounded-lg border px-3 text-xs font-bold disabled:opacity-50">{busy === 'export' ? 'Preparing CSV…' : 'Export all matching CSV'}</button><button type="button" disabled={page === 0 || busy === 'orders'} onClick={() => void loadOrders(Math.max(0, page - 1))} className="min-h-9 rounded-lg border px-3 text-xs font-bold disabled:opacity-40">Previous</button><button type="button" disabled={(page + 1) * 50 >= totalOrders || busy === 'orders'} onClick={() => void loadOrders(page + 1)} className="min-h-9 rounded-lg border px-3 text-xs font-bold disabled:opacity-40">Next</button></div></div><div className="grid grid-cols-2 gap-2 sm:grid-cols-4 lg:grid-cols-7">{[{label:'Product sales',value:summary?.PRODUCT_SUBTOTAL},{label:'Product GST',value:summary?.PRODUCT_TAX_AMOUNT},{label:'Delivery',value:summary?.BUYER_DELIVERY_FEE},{label:'Buyer platform',value:summary?.BUYER_PLATFORM_FEE},{label:'Service GST',value:summary?.BUYER_SERVICE_TAX_AMOUNT},{label:'Commission net',value:summary?.COMMISSION_NET},{label:'Seller fees',value:summary?.SELLER_PLATFORM_CHARGES}].map(card => <div key={card.label} className="rounded-lg border bg-slate-50 p-2"><p className="text-[10px] text-slate-500">{card.label}</p><strong className="text-xs">{money(card.value)}</strong></div>)}</div><div className="overflow-x-auto rounded-xl border"><table className="min-w-[1100px] w-full text-left text-xs"><thead className="bg-slate-50"><tr>{['Order / date','Order / payment','Product value','Product GST','Delivery','Buyer platform','Service GST','Commission net','Seller platform charges','Invoice','Snapshot'].map(label => <th key={label} className="p-2 font-bold">{label}</th>)}<th className="p-2">Details</th></tr></thead><tbody>{orders.map(row => <React.Fragment key={row.ORDER_ID}><tr className="border-t align-top"><td className="p-2"><strong>{row.ORDER_ID}</strong><div className="text-slate-500">{row.PLACED_AT ? new Date(row.PLACED_AT).toLocaleDateString('en-IN') : '—'}</div></td><td className="p-2">{row.ORDER_STATUS}<div className="text-slate-500">{row.PAYMENT_STATUS}</div></td><td className="p-2">{money(row.PRODUCT_SUBTOTAL)}</td><td className="p-2">{money(row.PRODUCT_TAX_AMOUNT)}</td><td className="p-2">{money(row.BUYER_DELIVERY_FEE)}</td><td className="p-2">{money(row.BUYER_PLATFORM_FEE)}</td><td className="p-2">{money(row.BUYER_SERVICE_TAX_AMOUNT)}</td><td className="p-2">{money(row.COMMISSION_NET)}</td><td className="p-2">{money(row.SELLER_PLATFORM_CHARGES)}</td><td className="p-2">{row.INVOICE_ID || 'Not invoiced'}<div className="text-slate-500">{row.INVOICE_STATUS || '—'}</div></td><td className="p-2"><span title={row.SNAPSHOT_HASH || 'No snapshot'}>{row.TAX_STATUS || 'No snapshot'}</span></td><td className="p-2"><button type="button" disabled={busy === row.ORDER_ID} onClick={() => void toggleDetail(row.ORDER_ID)} className="font-bold underline">{expanded[row.ORDER_ID] ? 'Hide' : 'View'}</button></td></tr>{expanded[row.ORDER_ID] && <tr className="border-t bg-slate-50"><td colSpan={12} className="p-3"><pre className="max-h-72 overflow-auto whitespace-pre-wrap break-all text-[11px]">{JSON.stringify(expanded[row.ORDER_ID], null, 2)}</pre></td></tr>}</React.Fragment>)}</tbody></table></div></>}
    {summary && <section className="space-y-2 rounded-xl border border-amber-200 bg-amber-50/40 p-3">
      <div className="flex flex-wrap items-center justify-between gap-2"><h3 className="text-sm font-extrabold">Reconciliation issues</h3><span className="text-xs text-slate-600">{issues.length} issue row(s) · {count(summary.MISSING_SNAPSHOT_COUNT)} missing snapshots</span></div>
      <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
        {[['Missing snapshots',summary.MISSING_SNAPSHOT_COUNT],['Tax review',summary.TAX_REVIEW_COUNT],['Commission basis',summary.COMMISSION_BASIS_ISSUE_COUNT],['Order total mismatch',summary.ORDER_TOTAL_MISMATCH_COUNT]].map(([label,value]) => <div key={String(label)} className="rounded-lg border bg-white p-2"><p className="text-[10px] text-slate-500">{label}</p><strong className="text-xs">{count(value)}</strong></div>)}
      </div>
      {issues.length >= 500 && <p role="status">Showing the first 500 issues. Narrow the date range or filters to review more.</p>}
      {issues.length > 0 && <p className="text-xs font-semibold">Review posted charges and invoice links before issuing a statement. One primary issue is shown per order.</p>}
      {issues.length === 0 ? <p className="text-xs text-slate-600">No issues returned for these filters.</p> : <div className="max-h-56 space-y-2 overflow-auto">{issues.map(issue => <article key={issue.ORDER_ID + ':' + issue.ISSUE_CODE} className="rounded-lg border bg-white p-2 text-xs"><p className="font-bold">{issue.ISSUE_CODE} · {issue.ORDER_ID}</p><p className="mt-1 text-slate-600">{issue.ISSUE_DESCRIPTION}</p>
        {issue.TAX_STATUS && issue.TAX_STATUS !== 'CONFIGURED' && <p>Tax review · {issue.TAX_STATUS}</p>}
        {issue.COMMISSION_BASIS_STATUS === 'UNCONFIGURED' && <p>Commission basis requires review</p>}</article>)}</div>}
      <p className="text-[11px] text-slate-500">This panel identifies review exceptions; it does not auto-correct or backfill historical orders.</p>
    </section>}
    {orders.length === 0 && sellerId && <p className="rounded-lg bg-slate-50 p-3 text-xs text-slate-500">No reconciliation rows loaded for this selection.</p>}
    {preview && <section className="min-w-0 space-y-3 rounded-xl border border-indigo-200 bg-indigo-50/40 p-3">
      <div>
        <h3 className="text-sm font-extrabold">{preview.existingInvoice ? 'Issued month review' : 'Invoice preview · commercial statement only'}</h3>
        <p className="mt-1 text-xs text-slate-600">{preview.storeName} · {preview.periodStart} to {preview.periodEnd} · {preview.lineCount} unbilled source lines</p>
      </div>
      {preview.existingInvoice ? <div role="status" className="space-y-2 break-words rounded-lg bg-amber-50 p-3 text-sm text-amber-950">
        <strong>Issued statement {preview.existingInvoice.INVOICE_ID} · {money(preview.existingInvoice.TOTAL_AMOUNT)}</strong>
        {preview.lineCount > 0 ? <>
          <p>Review required. This preview marks the sources below as excluded from the issued statement. Their net amount does not establish a balance due or payment. Refresh the preview if the statement was just issued.</p>
          <p><span>Unbilled net</span> <strong>{money(preview.totalAmount)}</strong></p>
        </> : <p>No unbilled sources returned for this month. This does not confirm settlement.</p>}
        <p>Another statement cannot be issued for this month.</p>
      </div> : <div className="grid grid-cols-2 gap-2 text-xs sm:grid-cols-4">
        <div><p className="text-slate-500">Subtotal</p><strong>{money(preview.subtotal)}</strong></div>
        <div><p className="text-slate-500">Tax assessment</p><strong>{preview.taxAmount == null ? 'Not assessed' : money(preview.taxAmount)}</strong></div>
        <div><p className="text-slate-500">Total</p><strong>{money(preview.totalAmount)}</strong></div>
        <div><p className="text-slate-500">Document</p><strong>Not a GST invoice</strong></div>
      </div>}
      {preview.lineCount > 0 && <div className="max-h-48 overflow-auto rounded-lg border bg-white">
        <table className="w-full text-left text-xs" aria-label="Unbilled sources">
          <thead><tr><th className="p-2">Source</th><th className="p-2">Order</th><th className="p-2">Description</th><th className="p-2 text-right">Amount</th></tr></thead>
          <tbody>{preview.lines.map((line: any) => <tr key={line.SOURCE_TYPE + ':' + line.SOURCE_ID} className="border-t">
            <td className="p-2">{line.SOURCE_TYPE}{preview.existingInvoice && <span className="block break-all">{line.SOURCE_ID}</span>}</td>
            <td className="p-2">{line.ORDER_ID || '—'}</td><td className="p-2">{line.DESCRIPTION}</td>
            <td className="p-2 text-right">{money(line.LINE_AMOUNT)}</td>
          </tr>)}</tbody>
        </table>
      </div>}
      <p className="text-xs text-slate-600">Tax remains unconfigured/unapproved. This document is a commercial account statement, not a statutory tax invoice. No tax amount is inferred.</p>
      <button type="button" disabled={!preview.canIssue || busy === 'generate'} onClick={() => void generateInvoice()} className="min-h-10 rounded-lg bg-indigo-700 px-4 text-xs font-bold text-white disabled:opacity-50">{busy === 'generate' ? 'Issuing…' : 'Issue selected seller statement'}</button>
    </section>}
    {emailStatus && <div className="rounded-lg border p-3 text-xs"><strong>Email delivery: {emailStatus.STATUS || emailStatus.status}</strong><p className="mt-1 text-slate-600">Delivery is not configured. A pending outbox record is not proof of email delivery; no message is reported as sent.</p>{issuedInvoiceId && <button type="button" disabled={busy === 'pdf'} onClick={() => void downloadPdf(issuedInvoiceId)} className="mt-2 min-h-9 rounded-lg border px-3 font-bold disabled:opacity-50">{busy === 'pdf' ? 'Preparing PDF…' : 'Download commercial statement PDF'}</button>}</div>}
    </fieldset>
  </section>;
};
