import React, { useState } from 'react';
import { API_BASE_URL } from '../../services/http/apiConfig';

const auth = () => {
  const token = localStorage.getItem('kurali_auth_token');
  if (!token) throw new Error('Admin session expired. Sign in again.');
  return { Authorization: 'Bearer ' + token };
};
async function read(response: Response) {
  const raw = await response.text();
  let data: any = {};
  try { data = raw ? JSON.parse(raw) : {}; } catch { /* handled below */ }
  if (!response.ok) throw new Error(data.message || data.detail || 'Request failed (' + response.status + ')');
  return data;
}
const money = (value: unknown) => new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' }).format(Number(value || 0));

export const AdminSellerCreditPolicyControls: React.FC = () => {
  const [sellerId, setSellerId] = useState('');
  const [assessment, setAssessment] = useState<any>(null);
  const [mode, setMode] = useState('PREPAID');
  const [minimum, setMinimum] = useState('0');
  const [limit, setLimit] = useState('0');
  const [dueDays, setDueDays] = useState('7');
  const [graceDays, setGraceDays] = useState('3');
  const [approvePostpaid, setApprovePostpaid] = useState(false);
  const [paused, setPaused] = useState(false);
  const [pauseReason, setPauseReason] = useState('');
  const [reason, setReason] = useState('');
  const [evidence, setEvidence] = useState('');
  const [gate, setGate] = useState('WARN_ONLY');
  const [gateReason, setGateReason] = useState('');
  const [gateEvidence, setGateEvidence] = useState('');
  const [busy, setBusy] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const load = async () => {
    if (!sellerId.trim()) { setError('Enter a seller ID first.'); return; }
    setBusy('load'); setError(''); setNotice('');
    try {
      const result = await read(await fetch(API_BASE_URL + '/admin/seller-credit/sellers/' + encodeURIComponent(sellerId.trim()), { headers: auth(), cache: 'no-store' }));
      setAssessment(result);
      setMode(String(result.BILLING_MODE || 'PREPAID'));
      setMinimum(String(result.MIN_PREPAID_BALANCE ?? '0'));
      setLimit(String(result.CREDIT_LIMIT ?? '0'));
      setDueDays(String(result.DUE_DAYS ?? '7'));
      setGraceDays(String(result.GRACE_DAYS ?? '3'));
      setApprovePostpaid(Number(result.POSTPAID_APPROVED) === 1);
      setPaused(Number(result.ADMIN_PAUSED) === 1);
      setPauseReason(String(result.PAUSE_REASON || ''));
      setGate(String(result.enforcementMode || 'WARN_ONLY'));
    } catch (e: any) { setError(e.message || 'Unable to load seller credit policy.'); }
    finally { setBusy(''); }
  };

  const savePolicy = async (event: React.FormEvent) => {
    event.preventDefault();
    if (!sellerId.trim()) return;
    setBusy('policy'); setError(''); setNotice('');
    try {
      const result = await read(await fetch(API_BASE_URL + '/admin/seller-credit/sellers/' + encodeURIComponent(sellerId.trim()), {
        method: 'PUT', headers: { ...auth(), 'Content-Type': 'application/json' },
        body: JSON.stringify({
          billingMode: mode, minimumPrepaidBalance: Number(minimum), creditLimit: Number(limit),
          dueDays: Number(dueDays), graceDays: Number(graceDays),
          approvePostpaid: mode === 'POSTPAID' && approvePostpaid, adminPaused: paused,
          pauseReason: paused ? pauseReason : null, changeReason: reason, evidenceReference: evidence,
        }),
      }));
      setAssessment(result);
      setNotice('Seller policy saved. New order acceptance only is affected; existing accepted orders continue.');
      setReason(''); setEvidence('');
    } catch (e: any) { setError(e.message || 'Unable to save seller policy.'); }
    finally { setBusy(''); }
  };

  const saveGate = async (event: React.FormEvent) => {
    event.preventDefault(); setBusy('gate'); setError(''); setNotice('');
    try {
      const result = await read(await fetch(API_BASE_URL + '/admin/seller-credit/enforcement', {
        method: 'PUT', headers: { ...auth(), 'Content-Type': 'application/json' },
        body: JSON.stringify({ mode: gate, changeReason: gateReason, evidenceReference: gateEvidence }),
      }));
      setGate(result.enforcementMode); setNotice('Global seller-credit gate updated to ' + result.enforcementMode + '.');
      setGateReason(''); setGateEvidence('');
    } catch (e: any) { setError(e.message || 'Unable to update enforcement gate.'); }
    finally { setBusy(''); }
  };

  const input = 'mt-1 min-h-11 w-full min-w-0 rounded-lg border border-slate-300 bg-white px-3 text-sm';
  return <section className="min-w-0 space-y-4 rounded-2xl border border-slate-200 bg-white p-4" aria-labelledby="seller-credit-policy-title">
    <header><h3 id="seller-credit-policy-title" className="text-sm font-extrabold text-slate-950">Seller credit policy & acceptance controls</h3>
      <p className="mt-1 text-xs leading-relaxed text-slate-600">Review exposure and configure PREPAID/POSTPAID policy. Changes require a reason and evidence reference. This never cancels or interrupts an already accepted order.</p></header>
    <div className="flex flex-wrap gap-2">
      <label className="min-w-0 flex-1 text-xs font-semibold">Seller ID<input className={input} value={sellerId} onChange={e => setSellerId(e.target.value)} placeholder="Enter seller ID" /></label>
      <button type="button" onClick={() => void load()} disabled={busy !== ''} className="mt-5 min-h-11 rounded-lg border px-4 text-xs font-bold disabled:opacity-50">{busy === 'load' ? 'Loading…' : 'Load policy'}</button>
    </div>
    {error && <p role="alert" className="rounded-lg bg-rose-50 p-3 text-xs text-rose-800">{error}</p>}
    {notice && <p role="status" className="rounded-lg bg-emerald-50 p-3 text-xs text-emerald-800">{notice}</p>}
    {assessment && <><div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
      {([['Prepaid balance',assessment.prepaidBalance],['Unbilled charges',assessment.unbilledCharges],['Unpaid invoices',assessment.unpaidInvoices],['Current exposure',assessment.exposureAmount]] as const).map(([label,value]) => <article key={label} className="rounded-xl bg-slate-50 p-3"><p className="text-[10px] text-slate-500">{label}</p><p className="mt-1 text-sm font-black tabular-nums">{money(value)}</p></article>)}
    </div><p className="text-xs text-slate-600">Billing mode: <strong>{assessment.BILLING_MODE}</strong> · Overdue invoices: <strong>{assessment.overdueInvoiceCount ?? 0}</strong> · Breach: <strong>{assessment.breached ? 'Yes' : 'No'}</strong></p>
    <form onSubmit={savePolicy} className="grid min-w-0 grid-cols-1 gap-3 sm:grid-cols-2">
      <label className="text-xs font-semibold">Billing mode<select className={input} value={mode} onChange={e => setMode(e.target.value)}><option value="PREPAID">PREPAID</option><option value="POSTPAID">POSTPAID</option></select></label>
      <label className="text-xs font-semibold">Minimum prepaid balance (₹)<input className={input} type="number" min="0" step="0.01" value={minimum} onChange={e => setMinimum(e.target.value)} /></label>
      <label className="text-xs font-semibold">Postpaid credit limit (₹)<input className={input} type="number" min="0" step="0.01" value={limit} onChange={e => setLimit(e.target.value)} /></label>
      <label className="text-xs font-semibold">Invoice due days<input className={input} type="number" min="1" max="90" value={dueDays} onChange={e => setDueDays(e.target.value)} /></label>
      <label className="text-xs font-semibold">Grace days<input className={input} type="number" min="0" max="90" value={graceDays} onChange={e => setGraceDays(e.target.value)} /></label>
      {mode === 'POSTPAID' && <label className="flex items-center gap-2 text-xs font-semibold"><input type="checkbox" checked={approvePostpaid} onChange={e => setApprovePostpaid(e.target.checked)} /> Explicitly approve POSTPAID</label>}
      <label className="flex items-center gap-2 text-xs font-semibold"><input type="checkbox" checked={paused} onChange={e => setPaused(e.target.checked)} /> Manually pause new order acceptance</label>
      {paused && <label className="text-xs font-semibold sm:col-span-2">Pause reason<input className={input} required value={pauseReason} onChange={e => setPauseReason(e.target.value)} maxLength={500} /></label>}
      <label className="text-xs font-semibold sm:col-span-2">Mandatory change reason<input className={input} required minLength={3} maxLength={500} value={reason} onChange={e => setReason(e.target.value)} /></label>
      <label className="text-xs font-semibold sm:col-span-2">Mandatory evidence reference<input className={input} required minLength={2} maxLength={500} value={evidence} onChange={e => setEvidence(e.target.value)} /></label>
      <button disabled={busy !== ''} className="min-h-11 rounded-lg bg-slate-900 px-4 text-xs font-bold text-white disabled:opacity-50 sm:col-span-2">{busy === 'policy' ? 'Saving…' : 'Save seller policy'}</button>
    </form></>}
    <form onSubmit={saveGate} className="grid min-w-0 grid-cols-1 gap-3 rounded-xl border border-amber-200 bg-amber-50 p-3 sm:grid-cols-2">
      <div className="sm:col-span-2"><h4 className="text-xs font-extrabold">Global enforcement gate</h4><p className="mt-1 text-[11px] text-slate-600">OFF · WARN_ONLY · ENFORCE. ENFORCE blocks only new seller acceptance when policy is breached.</p></div>
      <label className="text-xs font-semibold">Gate mode<select className={input} disabled={!assessment} value={gate} onChange={e => setGate(e.target.value)}><option value="OFF">OFF</option><option value="WARN_ONLY">WARN_ONLY</option><option value="ENFORCE">ENFORCE</option></select></label>
      <label className="text-xs font-semibold">Change reason<input className={input} required disabled={!assessment} value={gateReason} onChange={e => setGateReason(e.target.value)} maxLength={500} /></label>
      <label className="text-xs font-semibold sm:col-span-2">Evidence reference<input className={input} required disabled={!assessment} value={gateEvidence} onChange={e => setGateEvidence(e.target.value)} maxLength={500} /></label>
      <button disabled={busy !== ''} className="min-h-11 rounded-lg border border-amber-300 bg-white px-4 text-xs font-bold disabled:opacity-50 sm:col-span-2">{busy === 'gate' ? 'Updating…' : 'Update global gate'}</button>
    </form>
  </section>;
};
