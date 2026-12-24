import React, { useCallback, useEffect, useState } from 'react';
import { RefreshCw } from 'lucide-react';
import { adminApi } from '../../services/domains/adminApi';
import type { AdminOrderIssueStatusResponse } from '../../services/apiTypes';

export const AdminComplaintsTab: React.FC = () => {
  const [rows,setRows]=useState<any[]>([]);
  const [filter,setFilter]=useState('ALL');
  const [busy,setBusy]=useState<string|null>(null);
  const [error,setError]=useState('');
  const [policy,setPolicy]=useState<any|null>(null);
  const [history,setHistory]=useState<any[]>([]);
  const [thresholdDraft,setThresholdDraft]=useState('5');
  const [policyBusy,setPolicyBusy]=useState(false);
  const load=useCallback(async()=>{try{setError('');setRows(await adminApi.getOrderIssues(filter));}catch(e:any){setError(e?.message||'Unable to load complaints');}},[filter]);
  useEffect(()=>{void load();},[load]);
  const loadPolicy=useCallback(async()=>{
    try {
      const [current,changes]=await Promise.all([
        adminApi.getComplaintSuspensionPolicy(),
        adminApi.getComplaintSuspensionPolicyHistory(),
      ]);
      setPolicy(current);
      setThresholdDraft(String(current.threshold));
      setHistory(changes);
    } catch(e:any) { setError(e?.message||'Unable to load suspension policy'); }
  },[]);
  useEffect(()=>{void loadPolicy();},[loadPolicy]);
  const savePolicy=async()=>{
    const value=Number(thresholdDraft);
    if(!Number.isInteger(value)||value<1||value>50){setError('Enter a whole number between 1 and 50.');return;}
    setPolicyBusy(true);
    try {
      const updated=await adminApi.updateComplaintSuspensionPolicy(value);
      setPolicy(updated);
      await loadPolicy();
      setError('');
    } catch(e:any) { setError(e?.message||'Unable to update suspension policy'); }
    finally { setPolicyBusy(false); }
  };
  const update=async(id:string,status:AdminOrderIssueStatusResponse['status'])=>{setBusy(id);try{await adminApi.updateOrderIssue(id,status);await load();}catch(e:any){setError(e?.message||'Unable to update complaint');}finally{setBusy(null);}};
  return <section className="space-y-4">
    <div className="rounded-2xl border border-amber-200 bg-amber-50 p-4 space-y-3">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div><h2 className="text-sm font-black text-amber-950">Seller suspension policy</h2><p className="mt-1 text-xs text-amber-900">Stores stop receiving new orders when unresolved customer complaints reach this global threshold. Existing orders and complaint responses remain available.</p></div>
        <div className="flex flex-wrap gap-3 text-xs font-bold text-amber-950"><span>{policy?.suspendedSellerCount ?? '—'} suspended stores</span><span>{policy?.unresolvedComplaintCount ?? '—'} unresolved complaints</span></div>
      </div>
      <div className="flex flex-wrap items-end gap-3">
        <label className="text-xs font-bold text-slate-700">Maximum unresolved complaints
          <input type="number" min={1} max={50} step={1} value={thresholdDraft} onChange={e=>setThresholdDraft(e.target.value)} className="mt-1 block h-10 w-28 rounded-lg border border-slate-300 bg-white px-3 text-sm"/>
        </label>
        <button type="button" disabled={policyBusy} onClick={()=>void savePolicy()} className="h-10 rounded-lg bg-slate-900 px-4 text-xs font-bold text-white disabled:opacity-50">{policyBusy?'Saving…':'Save threshold'}</button>
        <button type="button" onClick={()=>void loadPolicy()} className="h-10 rounded-lg border bg-white px-3 text-xs font-bold">Refresh policy</button>
        <span className="text-[11px] text-slate-600">Allowed range: 1–50 · Default: 5</span>
      </div>
      {policy?.updatedBy && <p className="text-[11px] text-slate-600">Last updated by {policy.updatedBy}{policy.updatedAt ? ` · ${new Date(policy.updatedAt).toLocaleString()}` : ''}</p>}
      {history.length>0 && <details className="rounded-xl border border-amber-200 bg-white p-3"><summary className="cursor-pointer text-xs font-bold text-slate-700">Recent threshold changes</summary><div className="mt-2 space-y-2">{history.map(item=><div key={item.auditId} className="flex flex-wrap justify-between gap-2 border-t pt-2 text-[11px] text-slate-600"><span>{item.previousThreshold} → {item.newThreshold} unresolved complaints</span><span>{item.changedBy} · {new Date(item.changedAt).toLocaleString()}</span></div>)}</div></details>}
    </div>
    <div className="flex flex-wrap items-center justify-between gap-3"><div><h2 className="text-lg font-black">Complaints & disputes</h2><p className="text-xs text-slate-500">Review order complaints, SLA deadlines and escalations.</p></div><div className="flex gap-2"><select value={filter} onChange={e=>setFilter(e.target.value)} className="rounded-xl border px-3 py-2 text-xs"><option value="ALL">All</option><option value="OPEN">Open</option><option value="IN_REVIEW">In review</option><option value="RESOLVED">Resolved</option><option value="CLOSED">Closed</option></select><button onClick={()=>void load()} className="rounded-xl border p-2" aria-label="Refresh complaints"><RefreshCw className="h-4 w-4"/></button></div></div>
    {error&&<p role="alert" className="rounded-xl bg-rose-50 p-3 text-xs text-rose-700">{error}</p>}
    {rows.length===0?<p className="rounded-2xl border bg-white p-8 text-center text-xs text-slate-500">No complaints in this view.</p>:rows.map(r=><article key={r.issueId} className="space-y-3 rounded-2xl border bg-white p-4"><div className="flex flex-wrap justify-between gap-2"><strong className="text-sm">#{r.issueId} · Order {r.orderId}</strong><span className="rounded-full bg-amber-50 px-2 py-1 text-[10px] font-bold">{r.status} · {r.priority||'NORMAL'}</span></div><p className="text-xs text-slate-600">{r.issueType} · {r.description}</p><div className="grid gap-1 text-[11px] text-slate-500 sm:grid-cols-2"><span>Seller: {r.sellerId}</span><span>Buyer: {r.buyerEmail||'—'}</span><span>Response due: {r.firstResponseDueAt?new Date(r.firstResponseDueAt).toLocaleString():'—'}</span><span>Escalated: {r.escalatedAt?new Date(r.escalatedAt).toLocaleString():'No'}</span></div>{r.sellerResponse&&<p className="rounded-xl bg-slate-50 p-3 text-xs">{r.sellerResponse}</p>}<div className="flex flex-wrap gap-2">{r.status!=='IN_REVIEW'&&r.status!=='RESOLVED'&&r.status!=='CLOSED'&&<button disabled={busy===r.issueId} onClick={()=>void update(r.issueId,'IN_REVIEW')} className="rounded-lg border px-3 py-2 text-xs font-bold">Mark in review</button>}{!['RESOLVED','CLOSED'].includes(r.status)&&<button disabled={busy===r.issueId} onClick={()=>void update(r.issueId,'RESOLVED')} className="rounded-lg bg-emerald-700 px-3 py-2 text-xs font-bold text-white">Resolve</button>}{r.status!=='CLOSED'&&<button disabled={busy===r.issueId} onClick={()=>void update(r.issueId,'CLOSED')} className="rounded-lg border px-3 py-2 text-xs font-bold">Close</button>}</div></article>)}
  </section>;
};
