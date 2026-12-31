import React, { useCallback, useEffect, useState } from 'react';
import { Button } from '../../shared/ui';
import { adminApi } from '../../services/domains/adminApi';
import type { AdminOrderIssueResponse, AdminOrderIssueStatusResponse } from '../../services/apiTypes';

export const AdminComplaintsTab: React.FC = () => {
  const [rows, setRows] = useState<AdminOrderIssueResponse[] | null>(null);
  const [loadError, setLoadError] = useState('');
  const [actionError, setActionError] = useState('');
  const [revision, setRevision] = useState(0);
  const [query, setQuery] = useState('');
  const search = React.useRef<HTMLInputElement>(null);
  const [filter,setFilter]=useState('ALL');
  const [busy,setBusy]=useState<string|null>(null);
  const [error,setError]=useState('');
  const [policy,setPolicy]=useState<any|null>(null);
  const [history,setHistory]=useState<any[]>([]);
  const [thresholdDraft,setThresholdDraft]=useState('5');
  const [policyBusy,setPolicyBusy]=useState(false);
  const refresh = () => {
    setRows(null);
    setLoadError('');
    setActionError('');
    setRevision(value => value + 1);
  };

  useEffect(() => {
    let current = true;
    adminApi.getOrderIssues(filter).then(result => {
      if (current) setRows(result);
    }).catch(() => {
      if (current) setLoadError('Could not load complaints. Check your connection and refresh.');
    });
    return () => { current = false; };
  }, [filter, revision]);

  const term = query.trim().toLowerCase();
  const visible = rows?.filter(row => [row.issueId, row.orderId, row.sellerId]
    .some(id => String(id ?? '').toLowerCase().includes(term))) ?? [];
  const loading = rows === null && !loadError;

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
  const update = async (id: string, status: AdminOrderIssueStatusResponse['status']) => {
    if (busy !== null) return;
    setBusy(id);
    setActionError('');
    try {
      await adminApi.updateOrderIssue(id, status);
      refresh();
    } catch {
      setActionError('Could not confirm the complaint update. Refresh before trying again.');
    } finally {
      setBusy(null);
    }
  };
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
    {error && <p role="alert" className="rounded-xl bg-rose-50 p-3 text-sm text-rose-800">{error}</p>}
    <h2 className="text-lg font-black">Complaints &amp; disputes</h2>
    <p className="text-sm text-slate-600">Review order complaints, SLA deadlines and escalations.</p>
    <div className="grid min-w-0 grid-cols-2 items-end gap-2 sm:grid-cols-[minmax(0,1fr)_10rem_auto]">
      <label className="col-span-2 min-w-0 text-sm font-bold sm:col-span-1">
        Issue, order or seller ID
        <input ref={search} type="search" autoComplete="off" value={query} onChange={event => setQuery(event.target.value)}
          className="ku-ui-focus mt-1 min-h-11 w-full rounded-xl border border-slate-300 px-3 text-base font-normal" />
      </label>
      <label className="min-w-0 text-sm font-bold">
        Status
        <select value={filter} disabled={busy !== null} onChange={event => {
          setFilter(event.target.value);
          refresh();
        }} className="ku-ui-focus mt-1 min-h-11 w-full rounded-xl border border-slate-300 bg-white px-2 text-base font-normal">
          <option value="ALL">All</option><option value="OPEN">Open</option>
          <option value="IN_REVIEW">In review</option><option value="RESOLVED">Resolved</option>
          <option value="CLOSED">Closed</option>
        </select>
      </label>
      <Button type="button" variant="secondary" aria-label="Refresh complaints"
        disabled={loading || busy !== null} onClick={refresh}>Refresh</Button>
    </div>
    <div className="flex flex-wrap items-center justify-between gap-2">
      <span role="status" aria-atomic="true" className="text-sm font-semibold text-slate-700">
        {loading ? 'Loading complaints…' : loadError ? null : busy !== null ? 'Updating complaint…' :
          !rows?.length ? 'No complaints in this view.' : !visible.length ? 'No matching IDs.' :
          `${visible.length} of ${rows.length} complaints`}
      </span>
      {query && <Button type="button" variant="quiet" onClick={() => {
        setQuery('');
        search.current?.focus();
      }}>Clear search</Button>}
    </div>
    {(loadError || actionError) && <p role="alert" className="rounded-xl bg-rose-50 p-3 text-sm text-rose-800">
      {loadError || actionError}
    </p>}
    {visible.map(r => (
      <article key={r.issueId} aria-label={`Complaint ${r.issueId}`}
        className="min-w-0 space-y-3 rounded-2xl border bg-white p-4 [overflow-wrap:anywhere]">
        <div className="flex flex-wrap items-start justify-between gap-2">
          <strong className="text-sm">#{r.issueId} · Order {r.orderId}</strong>
          <span className="rounded-full bg-amber-50 px-2 py-1 text-xs font-bold text-amber-950">
            {r.status} · {r.priority || 'NORMAL'}
          </span>
        </div>
        <p className="text-sm text-slate-700">{r.issueType} · {r.description}</p>
        <div className="grid gap-1 text-xs text-slate-600 sm:grid-cols-2">
          <span>Seller: {r.sellerId}</span><span>Buyer: {r.buyerEmail || '—'}</span>
          <span>Response due: {r.firstResponseDueAt ? new Date(r.firstResponseDueAt).toLocaleString() : '—'}</span>
          <span>Escalated: {r.escalatedAt ? new Date(r.escalatedAt).toLocaleString() : 'No'}</span>
        </div>
        {r.sellerResponse && <p className="rounded-xl bg-slate-50 p-3 text-sm">{r.sellerResponse}</p>}
        {r.status !== 'CLOSED' && (
          <div className="flex flex-wrap gap-2">
            {r.status === 'OPEN' && <Button type="button" variant="secondary" disabled={busy !== null || !!actionError}
              onClick={() => void update(r.issueId, 'IN_REVIEW')}>Mark in review</Button>}
            {r.status !== 'RESOLVED' && <Button type="button" disabled={busy !== null || !!actionError}
              onClick={() => void update(r.issueId, 'RESOLVED')}>Resolve</Button>}
            <Button type="button" variant="secondary" disabled={busy !== null || !!actionError}
              onClick={() => void update(r.issueId, 'CLOSED')}>Close</Button>
          </div>
        )}
      </article>
    ))}
  </section>;
};
