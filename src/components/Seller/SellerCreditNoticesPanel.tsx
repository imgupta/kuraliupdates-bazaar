import React, { useCallback, useEffect, useState } from 'react';
import { API_BASE_URL } from '../../services/http/apiConfig';

const money = (value: unknown) => new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' }).format(Number(value || 0));
const auth = () => {
  const token = localStorage.getItem('kurali_auth_token');
  if (!token) throw new Error('Your seller session has expired. Sign in again.');
  return { Authorization: 'Bearer ' + token };
};
async function read(response: Response) {
  const raw = await response.text(); let data: any = {};
  try { data = raw ? JSON.parse(raw) : {}; } catch { /* handled below */ }
  if (!response.ok) throw new Error(data.message || data.detail || 'Unable to load credit notices.');
  return data;
}
export const SellerCreditNoticesPanel: React.FC = () => {
  const [rows, setRows] = useState<any[]>([]);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState('');
  const refresh = useCallback(async () => {
    setError('');
    try { const result = await read(await fetch(API_BASE_URL + '/sellers/me/credit-notices', { headers: auth(), cache: 'no-store' })); setRows(Array.isArray(result) ? result : []); }
    catch (e: any) { setError(e.message || 'Unable to load credit notices.'); }
  }, []);
  useEffect(() => { void refresh(); }, [refresh]);
  const markRead = async (id: string) => {
    setBusy(id); setError('');
    try {
      await read(await fetch(API_BASE_URL + '/sellers/me/credit-notices/' + encodeURIComponent(id) + '/read', { method: 'POST', headers: auth() }));
      setRows(current => current.map(row => row.NOTICE_ID === id ? { ...row, READ_AT: row.READ_AT || new Date().toISOString() } : row));
    } catch (e: any) { setError(e.message || 'Unable to mark notice as read.'); }
    finally { setBusy(''); }
  };
  return <section className="space-y-3 rounded-2xl border border-slate-200 bg-white p-4" aria-labelledby="seller-credit-notices">
    <div className="flex flex-wrap items-center justify-between gap-2"><div><h3 id="seller-credit-notices" className="text-sm font-extrabold text-slate-950">Credit & account notices</h3><p className="mt-1 text-xs text-slate-600">Policy warnings and verified top-up updates for your seller account.</p></div><button type="button" onClick={() => void refresh()} className="min-h-10 rounded-lg border px-3 text-xs font-bold">Refresh</button></div>
    {error && <p role="alert" className="rounded-lg bg-rose-50 p-2 text-xs text-rose-800">{error}</p>}
    {rows.length === 0 && !error && <p className="rounded-lg border border-dashed p-3 text-xs text-slate-500">No credit notices.</p>}
    {rows.map(row => <article key={row.NOTICE_ID} className={'rounded-xl border p-3 ' + (row.READ_AT ? 'border-slate-200 bg-white' : 'border-amber-200 bg-amber-50')}>
      <div className="flex flex-wrap items-start justify-between gap-2"><div className="min-w-0"><p className="text-xs font-extrabold text-slate-900">{String(row.NOTICE_TYPE || 'ACCOUNT UPDATE').replaceAll('_', ' ')}</p><p className="mt-1 break-words text-xs leading-relaxed text-slate-700">{row.MESSAGE}</p><p className="mt-1 text-[10px] text-slate-500">Mode {row.BILLING_MODE} · Gate {row.ENFORCEMENT_MODE} · Exposure {money(row.EXPOSURE_AMOUNT)}</p></div>{!row.READ_AT && <button type="button" disabled={busy === row.NOTICE_ID} onClick={() => void markRead(row.NOTICE_ID)} className="min-h-9 shrink-0 rounded-lg border bg-white px-3 text-[11px] font-bold disabled:opacity-50">{busy === row.NOTICE_ID ? 'Saving…' : 'Mark read'}</button>}</div>
    </article>)}
  </section>;
};
