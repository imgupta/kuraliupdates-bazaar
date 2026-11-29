import React, { useCallback, useEffect, useState } from 'react';
import { RefreshCw, MessageSquareText } from 'lucide-react';
import { sellerPaymentsApi } from '../../services/domains/sellerPaymentsApi';
import { SellerActionButton } from './SellerActionButton';

export const SellerComplaintsWorkspace: React.FC = () => {
  const [rows,setRows]=useState<any[]>([]);
  const [summary,setSummary]=useState<any|null>(null);
  const [responses,setResponses]=useState<Record<string,string>>({});
  const [busy,setBusy]=useState<string|null>(null);
  const [loading,setLoading]=useState(true);
  const [error,setError]=useState('');
  const load=useCallback(async()=>{
    setLoading(true);
    try {
      setError('');
      const [issues,policy] = await Promise.all([sellerPaymentsApi.getComplaints(), sellerPaymentsApi.getComplaintSummary()]);
      setRows(issues);
      setSummary(policy);
    } catch(e:any) { setError(e?.message||'Unable to load customer issues'); }
    finally { setLoading(false); }
  },[]);
  useEffect(()=>{void load();},[load]);
  const respond=async(id:string)=>{setBusy(id);try{await sellerPaymentsApi.respondToComplaint(id,responses[id]||'');setResponses(v=>({...v,[id]:''}));await load();}catch(e:any){await load();setError((e?.message||'Unable to send response')+' The complaint was refreshed to check its current server status. Your response draft was kept; verify the latest status before retrying.');}finally{setBusy(null);}};
  return <section className="space-y-4">
    <div className="flex items-center justify-between gap-3"><div><h2 className="text-lg font-black text-slate-900">Customer issues</h2><p className="text-xs text-slate-500">Resolve customer complaints to keep your store eligible for new orders.</p></div><SellerActionButton type="button" onClick={() => void load()} pending={loading} pendingLabel="Refreshing…" className="rounded-xl border p-2" aria-label="Refresh complaints"><RefreshCw className="h-4 w-4"/></SellerActionButton></div>
    {summary && <div role="status" aria-live="polite" className={summary.complaintSuspended ? "rounded-2xl border border-rose-300 bg-rose-50 p-4" : summary.unresolvedComplaintCount > 0 && summary.unresolvedComplaintCount >= summary.suspensionThreshold - 1 ? "rounded-2xl border border-amber-300 bg-amber-50 p-4" : "rounded-2xl border border-slate-200 bg-white p-4"}>
      <div className="flex flex-wrap items-center justify-between gap-2"><p className="text-sm font-extrabold text-slate-900">{summary.complaintSuspended ? "New orders are suspended" : "Store complaint status"}</p><span className="text-xs font-bold">{summary.unresolvedComplaintCount} / {summary.suspensionThreshold} unresolved</span></div>
      <p className="mt-1 text-xs text-slate-700">{summary.complaintSuspended ? "Your store cannot receive new orders until unresolved complaints fall below the configured limit. Existing orders remain available." : summary.unresolvedComplaintCount >= summary.suspensionThreshold - 1 ? "You are close to the suspension limit. Respond to customers and ask Admin to resolve cases where appropriate." : `${summary.remainingBeforeSuspension} more unresolved complaint(s) before new-order suspension.`}</p>
    </div>}
    {error&&<p role="alert" className="rounded-xl bg-rose-50 p-3 text-xs text-rose-700">{error}</p>}
    {loading?<p role="status" aria-live="polite" className="rounded-2xl border bg-white p-6 text-center text-sm text-slate-500">Loading customer complaints…</p>:rows.length===0?<div className="rounded-2xl border bg-white p-8 text-center text-sm text-slate-500">No customer complaints.</div>:rows.map(r=><article key={r.issueId} className="space-y-3 rounded-2xl border bg-white p-4">
      <div className="flex flex-wrap items-center justify-between gap-2"><div className="font-bold text-sm">Order #{r.orderId} · {String(r.issueType||'').replaceAll('_',' ')}</div><span className="rounded-full bg-amber-50 px-2 py-1 text-[10px] font-bold text-amber-800">{r.status}</span></div>
      <p className="text-xs text-slate-700 whitespace-pre-wrap">{r.description}</p>
      <div className="grid gap-1 text-[11px] text-slate-500 sm:grid-cols-2"><span>First response due: {r.firstResponseDueAt ? new Date(r.firstResponseDueAt).toLocaleString() : '—'}</span><span>Escalation due: {r.escalationDueAt ? new Date(r.escalationDueAt).toLocaleString() : '—'}</span></div>
      <div className="rounded-xl bg-slate-50 p-3"><p className="text-[11px] font-bold text-slate-600">Your latest response</p><p className="mt-1 text-xs text-slate-700">{r.sellerResponse||'No response yet'}</p></div>
      {!['RESOLVED','CLOSED'].includes(String(r.status).toUpperCase())&&<div className="space-y-2"><label className="block text-xs font-semibold text-slate-700">Your response to the customer<textarea value={responses[r.issueId]||''} onChange={e=>setResponses(v=>({...v,[r.issueId]:e.target.value}))} maxLength={1000} rows={2} className="mt-1 w-full rounded-xl border p-3 text-xs"/></label><SellerActionButton type="button" disabled={!(responses[r.issueId]||'').trim()} pending={busy===r.issueId} pendingLabel="Sending response…" onClick={() => void respond(r.issueId)} className="inline-flex items-center gap-2 rounded-xl bg-slate-900 px-4 py-2 text-xs font-bold text-white"><MessageSquareText className="h-3 w-3"/>Send response</SellerActionButton></div>}
    </article>)}
  </section>;
};
