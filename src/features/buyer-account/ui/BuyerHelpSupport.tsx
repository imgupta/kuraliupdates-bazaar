import React, { useCallback, useEffect, useState } from 'react';
import { Headset, RefreshCw, Send } from 'lucide-react';
import { buyerPaymentsApi } from '../../../services/domains/buyerPaymentsApi';

export const BuyerHelpSupport: React.FC<{ orderIds: string[] }> = ({ orderIds }) => {
  const [issues,setIssues]=useState<any[]>([]);
  const [orderId,setOrderId]=useState(orderIds[0]||'');
  const [issueType,setIssueType]=useState('MISSING_ITEM');
  const [description,setDescription]=useState('');
  const [busy,setBusy]=useState(false);
  const [error,setError]=useState('');
  const [notice,setNotice]=useState('');
  const load=useCallback(async()=>{try{setError('');setIssues(await buyerPaymentsApi.getIssues());}catch(e:any){setError(e?.message||'Unable to load support history');}},[]);
  useEffect(()=>{void load();},[load]);
  const submit=async(e:React.FormEvent)=>{e.preventDefault();setBusy(true);setError('');setNotice('');try{const result=await buyerPaymentsApi.reportIssue(orderId,issueType,description);setNotice(`Complaint ${result.issueId} submitted. You can follow its status below.`);setDescription('');await load();}catch(e:any){setError(e?.message||'Unable to submit complaint');}finally{setBusy(false);}};
  return <section className="space-y-5">
    <div><div className="flex items-center gap-2"><Headset className="h-5 w-5"/><h2 className="text-lg font-black">Help & Support</h2></div><p className="mt-1 text-xs text-slate-500">Report an order problem and follow updates from the store and support team.</p></div>
    <form onSubmit={submit} className="space-y-3 rounded-2xl border bg-white p-4">
      <h3 className="text-sm font-extrabold">Raise a complaint</h3>
      <label className="block text-xs font-semibold">Order<select required value={orderId} onChange={e=>setOrderId(e.target.value)} className="mt-1 w-full rounded-xl border p-3">{orderIds.map(id=><option key={id} value={id}>Order #{id}</option>)}</select></label>
      <label className="block text-xs font-semibold">What went wrong?<select value={issueType} onChange={e=>setIssueType(e.target.value)} className="mt-1 w-full rounded-xl border p-3"><option value="MISSING_ITEM">Missing item</option><option value="WRONG_ITEM">Wrong item</option><option value="DAMAGED">Damaged item</option><option value="POOR_QUALITY">Poor quality</option><option value="NOT_DELIVERED">Not delivered</option><option value="PAYMENT">Payment issue</option><option value="REFUND">Refund issue</option><option value="OTHER">Other</option></select></label>
      <label className="block text-xs font-semibold">Description<textarea required maxLength={1000} rows={4} value={description} onChange={e=>setDescription(e.target.value)} placeholder="Tell us what happened" className="mt-1 w-full rounded-xl border p-3 text-xs"/></label>
      <button disabled={busy||!orderId||!description.trim()} className="inline-flex items-center gap-2 rounded-xl bg-slate-900 px-4 py-3 text-xs font-bold text-white disabled:opacity-40"><Send className="h-3 w-3"/>{busy?'Submitting…':'Submit complaint'}</button>
      {notice&&<p role="status" className="text-xs text-emerald-700">{notice}</p>}
    </form>
    <div className="space-y-3"><div className="flex items-center justify-between"><h3 className="text-sm font-extrabold">Your complaint history</h3><button onClick={()=>void load()} className="rounded-lg border p-2" aria-label="Refresh complaints"><RefreshCw className="h-4 w-4"/></button></div>
      {error&&<p role="alert" className="rounded-xl bg-rose-50 p-3 text-xs text-rose-700">{error}</p>}
      {issues.length===0?<p className="rounded-2xl bg-slate-50 p-6 text-center text-xs text-slate-500">No complaints submitted yet.</p>:issues.map(r=><article key={r.issueId} className="space-y-2 rounded-2xl border bg-white p-4"><div className="flex flex-wrap justify-between gap-2"><strong className="text-xs">Order #{r.orderId} · {String(r.issueType).replaceAll('_',' ')}</strong><span className="rounded-full bg-slate-100 px-2 py-1 text-[10px] font-bold">{r.status}</span></div><p className="text-xs text-slate-600">{r.description}</p>{r.sellerResponse&&<div className="rounded-xl bg-blue-50 p-3"><p className="text-[10px] font-bold text-blue-800">Store response</p><p className="mt-1 text-xs text-blue-900">{r.sellerResponse}</p></div>}{r.escalatedAt&&<p className="text-[11px] font-semibold text-amber-700">Escalated to support</p>}<p className="text-[10px] text-slate-400">Submitted {r.createdAt?new Date(r.createdAt).toLocaleString():'—'}</p></article>)}
    </div>
  </section>;
};
