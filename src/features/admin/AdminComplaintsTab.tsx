import React, { useCallback, useEffect, useState } from 'react';
import { RefreshCw } from 'lucide-react';
import { adminApi } from '../../services/domains/adminApi';

export const AdminComplaintsTab: React.FC = () => {
  const [rows,setRows]=useState<any[]>([]);
  const [filter,setFilter]=useState('ALL');
  const [busy,setBusy]=useState<string|null>(null);
  const [error,setError]=useState('');
  const load=useCallback(async()=>{try{setError('');setRows(await adminApi.getOrderIssues(filter));}catch(e:any){setError(e?.message||'Unable to load complaints');}},[filter]);
  useEffect(()=>{void load();},[load]);
  const update=async(id:string,status:string)=>{setBusy(id);try{await adminApi.updateOrderIssue(id,status);await load();}catch(e:any){setError(e?.message||'Unable to update complaint');}finally{setBusy(null);}};
  return <section className="space-y-4">
    <div className="flex flex-wrap items-center justify-between gap-3"><div><h2 className="text-lg font-black">Complaints & disputes</h2><p className="text-xs text-slate-500">Review order complaints, SLA deadlines and escalations.</p></div><div className="flex gap-2"><select value={filter} onChange={e=>setFilter(e.target.value)} className="rounded-xl border px-3 py-2 text-xs"><option value="ALL">All</option><option value="OPEN">Open</option><option value="IN_REVIEW">In review</option><option value="RESOLVED">Resolved</option><option value="CLOSED">Closed</option></select><button onClick={()=>void load()} className="rounded-xl border p-2" aria-label="Refresh complaints"><RefreshCw className="h-4 w-4"/></button></div></div>
    {error&&<p role="alert" className="rounded-xl bg-rose-50 p-3 text-xs text-rose-700">{error}</p>}
    {rows.length===0?<p className="rounded-2xl border bg-white p-8 text-center text-xs text-slate-500">No complaints in this view.</p>:rows.map(r=><article key={r.issueId} className="space-y-3 rounded-2xl border bg-white p-4"><div className="flex flex-wrap justify-between gap-2"><strong className="text-sm">#{r.issueId} · Order {r.orderId}</strong><span className="rounded-full bg-amber-50 px-2 py-1 text-[10px] font-bold">{r.status} · {r.priority||'NORMAL'}</span></div><p className="text-xs text-slate-600">{r.issueType} · {r.description}</p><div className="grid gap-1 text-[11px] text-slate-500 sm:grid-cols-2"><span>Seller: {r.sellerId}</span><span>Buyer: {r.buyerEmail||'—'}</span><span>Response due: {r.firstResponseDueAt?new Date(r.firstResponseDueAt).toLocaleString():'—'}</span><span>Escalated: {r.escalatedAt?new Date(r.escalatedAt).toLocaleString():'No'}</span></div>{r.sellerResponse&&<p className="rounded-xl bg-slate-50 p-3 text-xs">{r.sellerResponse}</p>}<div className="flex flex-wrap gap-2">{r.status!=='IN_REVIEW'&&r.status!=='RESOLVED'&&r.status!=='CLOSED'&&<button disabled={busy===r.issueId} onClick={()=>void update(r.issueId,'IN_REVIEW')} className="rounded-lg border px-3 py-2 text-xs font-bold">Mark in review</button>}{!['RESOLVED','CLOSED'].includes(r.status)&&<button disabled={busy===r.issueId} onClick={()=>void update(r.issueId,'RESOLVED')} className="rounded-lg bg-emerald-700 px-3 py-2 text-xs font-bold text-white">Resolve</button>}{r.status!=='CLOSED'&&<button disabled={busy===r.issueId} onClick={()=>void update(r.issueId,'CLOSED')} className="rounded-lg border px-3 py-2 text-xs font-bold">Close</button>}</div></article>)}
  </section>;
};
