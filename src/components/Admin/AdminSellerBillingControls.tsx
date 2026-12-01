import React, { useCallback, useEffect, useState } from 'react';
import { API_BASE_URL } from '../../services/http/apiConfig';

const headers = () => {
  const token = localStorage.getItem('kurali_auth_token');
  if (!token) throw new Error('Admin session expired. Sign in again.');
  return { Authorization: 'Bearer ' + token };
};
async function json(response: Response) {
  const raw = await response.text();
  let data: any = {};
  try { data = raw ? JSON.parse(raw) : {}; } catch { /* handled below */ }
  if (!response.ok) throw new Error(data.message || data.detail || 'Request failed (' + response.status + ')');
  return data;
}
const money = (value: unknown) => new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' }).format(Number(value || 0));

export const AdminSellerBillingControls: React.FC = () => {
  const [topups, setTopups] = useState<any[]>([]);
  const [proofs, setProofs] = useState<Record<string, any[]>>({});
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [busy, setBusy] = useState('');
  const [method, setMethod] = useState('UPI');
  const [label, setLabel] = useState('');
  const [payee, setPayee] = useState('Kura Ventures Private Limited');
  const [upi, setUpi] = useState('');
  const [bank, setBank] = useState('');
  const [maskedAccount, setMaskedAccount] = useState('');
  const [ifsc, setIfsc] = useState('');
  const [instructionText, setInstructionText] = useState('');
  const [activate, setActivate] = useState(false);
  const [sellerId, setSellerId] = useState('');
  const [adjustmentDirection, setAdjustmentDirection] = useState('CREDIT');
  const [adjustmentAmount, setAdjustmentAmount] = useState('');
  const [adjustmentReason, setAdjustmentReason] = useState('');
  const [invoiceId, setInvoiceId] = useState('');
  const [creditAmount, setCreditAmount] = useState('');
  const [creditReason, setCreditReason] = useState('');
  const [creditNoteKey, setCreditNoteKey] = useState('');
  const [debitInvoiceId, setDebitInvoiceId] = useState('');
  const [debitAmount, setDebitAmount] = useState('');
  const [debitReason, setDebitReason] = useState('');
  const [debitNoteKey, setDebitNoteKey] = useState('');
  const [infoNotes, setInfoNotes] = useState<Record<string, string>>({});

  const refresh = useCallback(async () => {
    setError('');
    try {
      const rows = await json(await fetch(API_BASE_URL + '/admin/seller-billing/topups', { headers: headers(), cache: 'no-store' }));
      setTopups(Array.isArray(rows) ? rows : []);
      const pendingProofs = await Promise.all((Array.isArray(rows) ? rows : []).map(async (row: any) => {
        try {
          const items = await json(await fetch(API_BASE_URL + '/admin/seller-billing/topups/' + encodeURIComponent(row.TOPUP_ID) + '/proofs', { headers: headers(), cache: 'no-store' }));
          return [row.TOPUP_ID, Array.isArray(items) ? items : []] as const;
        } catch { return [row.TOPUP_ID, []] as const; }
      }));
      setProofs(Object.fromEntries(pendingProofs));
    } catch (e: any) { setError(e.message || 'Unable to load seller billing review data.'); }
  }, []);
  useEffect(() => { void refresh(); }, [refresh]);

  const saveInstructions = async (event: React.FormEvent) => {
    event.preventDefault(); setBusy('instructions'); setError(''); setNotice('');
    try {
      await json(await fetch(API_BASE_URL + '/admin/seller-billing/payment-instructions', {
        method: 'PUT', headers: { ...headers(), 'Content-Type': 'application/json' },
        body: JSON.stringify({ method, label, payeeName: payee, upiId: upi, bankName: bank, maskedAccount, ifsc, text: instructionText, active: activate }),
      }));
      setNotice('Payment instructions saved. Confirm the company-owned details before enabling them for sellers.');
      await refresh();
    } catch (e: any) { setError(e.message || 'Unable to save payment instructions.'); }
    finally { setBusy(''); }
  };

  const requestInfo = async (topupId: string) => {
    const note = (infoNotes[topupId] || '').trim();
    if (!note) { setError('Enter the exact information required from the seller.'); return; }
    setBusy(topupId); setError(''); setNotice('');
    try {
      await json(await fetch(API_BASE_URL + '/admin/seller-billing/topups/' + encodeURIComponent(topupId) + '/request-info', {
        method: 'POST', headers: { ...headers(), 'Content-Type': 'application/json' }, body: JSON.stringify({ note }),
      }));
      setNotice('Information request sent to the seller account.'); await refresh();
    } catch (e: any) { setError(e.message || 'Unable to request information.'); }
    finally { setBusy(''); }
  };

  const downloadProof = async (topupId: string, proof: any) => {
    setBusy(proof.PROOF_ID); setError('');
    try {
      const response = await fetch(API_BASE_URL + '/admin/seller-billing/topups/' + encodeURIComponent(topupId) + '/proofs/' + encodeURIComponent(proof.PROOF_ID), { headers: headers(), cache: 'no-store' });
      if (!response.ok) await json(response);
      const blob = await response.blob();
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a'); a.href = url; a.download = proof.FILE_NAME || 'payment-proof'; document.body.appendChild(a); a.click(); a.remove();
      window.setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (e: any) { setError(e.message || 'Unable to download payment proof.'); }
    finally { setBusy(''); }
  };

  const submitAdjustment = async (event: React.FormEvent) => {
    event.preventDefault(); setBusy('adjustment'); setError(''); setNotice('');
    try {
      await json(await fetch(API_BASE_URL + '/admin/seller-billing/sellers/' + encodeURIComponent(sellerId.trim()) + '/adjustments', {
        method: 'POST', headers: { ...headers(), 'Content-Type': 'application/json' },
        body: JSON.stringify({ direction: adjustmentDirection, amount: Number(adjustmentAmount), reason: adjustmentReason }),
      }));
      setNotice('Prepaid ledger adjustment recorded with administrator attribution.');
      setAdjustmentAmount(''); setAdjustmentReason('');
    } catch (e: any) { setError(e.message || 'Unable to record adjustment.'); }
    finally { setBusy(''); }
  };

  const submitCreditNote = async (event: React.FormEvent) => {
    event.preventDefault(); setBusy('credit-note'); setError(''); setNotice('');
    const key = creditNoteKey || crypto.randomUUID();
    setCreditNoteKey(key);
    try {
      const result = await json(await fetch(API_BASE_URL + '/admin/seller-billing/invoices/' + encodeURIComponent(invoiceId.trim()) + '/credit-notes', {
        method: 'POST', headers: { ...headers(), 'Content-Type': 'application/json' },
        body: JSON.stringify({ amount: Number(creditAmount), reason: creditReason, idempotencyKey: key }),
      }));
      setNotice('Credit note recorded. Prepaid restored: ' + money(result.prepaidRestored) + '. Net invoice outstanding: ' + money(result.outstandingAmount) + '.');
      setCreditAmount(''); setCreditReason(''); setCreditNoteKey('');
    } catch (e: any) { setError(e.message || 'Unable to issue credit note.'); }
    finally { setBusy(''); }
  };

  const submitDebitNote = async (event: React.FormEvent) => {
    event.preventDefault(); setBusy('debit-note'); setError(''); setNotice('');
    const storageKey = 'ku-admin-debit-note:' + debitInvoiceId.trim();
    const key = debitNoteKey || localStorage.getItem(storageKey) || crypto.randomUUID();
    localStorage.setItem(storageKey, key);
    setDebitNoteKey(key);
    try {
      const result = await json(await fetch(API_BASE_URL + '/admin/seller-billing/invoices/' + encodeURIComponent(debitInvoiceId.trim()) + '/debit-notes', {
        method: 'POST', headers: { ...headers(), 'Content-Type': 'application/json' },
        body: JSON.stringify({ amount: Number(debitAmount), reason: debitReason, idempotencyKey: key }),
      }));
      setNotice('Commercial debit note ' + result.debitNoteId + ' recorded. Updated outstanding: ' + money(result.outstandingAmount) + '. Original statement remains unchanged.');
      localStorage.removeItem(storageKey);
      setDebitAmount(''); setDebitReason(''); setDebitNoteKey('');
    } catch (e: any) { setError(e.message || 'Unable to issue debit note.'); }
    finally { setBusy(''); }
  };

  const input = 'mt-1 min-h-10 w-full rounded-lg border border-slate-300 bg-white px-3 text-sm';
  const button = 'min-h-10 rounded-lg bg-slate-900 px-4 text-xs font-bold text-white disabled:opacity-50';
  return <div className="space-y-4">
    <header><h3 className="text-base font-black text-slate-950">Seller billing completion controls</h3><p className="mt-1 text-xs text-slate-600">Review proof and manage seller billing records. Uploaded proof is not proof of verified payment; independently confirm the bank/UPI transaction.</p></header>
    {error && <p role="alert" className="rounded-lg border border-rose-200 bg-rose-50 p-3 text-sm text-rose-800">{error}</p>}
    {notice && <p role="status" className="rounded-lg border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-800">{notice}</p>}
    <div className="flex justify-end"><button type="button" className="min-h-10 rounded-lg border px-3 text-xs font-bold" onClick={() => void refresh()}>Refresh review data</button></div>
    <section className="space-y-3 rounded-2xl border bg-white p-4">
      <h4 className="text-sm font-extrabold">Top-up proof review and information requests</h4>
      {topups.length === 0 ? <p className="text-xs text-slate-500">No top-ups found.</p> : topups.map(row => <article key={row.TOPUP_ID} className="space-y-2 rounded-xl border p-3">
        <div className="flex flex-wrap justify-between gap-2"><div><p className="text-sm font-bold">{row.STORE_NAME || row.SELLER_ID}</p><p className="text-xs text-slate-600">{row.TOPUP_ID} · {row.PAYMENT_METHOD} · {row.PAYMENT_REFERENCE}</p></div><strong className="text-sm">{money(row.AMOUNT)} · {row.STATUS}</strong></div>
        {(proofs[row.TOPUP_ID] || []).length === 0 ? <p className="text-xs text-slate-500">No payment proof uploaded.</p> : (proofs[row.TOPUP_ID] || []).map((proof: any) => <div key={proof.PROOF_ID} className="flex flex-wrap items-center justify-between gap-2 rounded-lg bg-slate-50 p-2 text-xs"><span className="min-w-0 break-all">{proof.FILE_NAME} · {Math.ceil(Number(proof.FILE_SIZE || 0) / 1024)} KB · SHA-256 {proof.FILE_SHA256}</span><button type="button" className="min-h-9 rounded-lg border px-3 font-bold" disabled={busy === proof.PROOF_ID} onClick={() => void downloadProof(row.TOPUP_ID, proof)}>{busy === proof.PROOF_ID ? 'Preparing…' : 'Download proof'}</button></div>)}
        {row.SELLER_NOTE && <p className="text-xs text-slate-600">Seller note: {row.SELLER_NOTE}</p>}
        {row.STATUS === 'PENDING' && <><label className="block text-xs font-semibold">Request additional information<textarea rows={2} maxLength={500} value={infoNotes[row.TOPUP_ID] || ''} onChange={e => setInfoNotes(v => ({ ...v, [row.TOPUP_ID]: e.target.value }))} className="mt-1 w-full rounded-lg border p-2" placeholder="Explain exactly what the seller must provide" /></label><button type="button" className={button} disabled={!!busy || !(infoNotes[row.TOPUP_ID] || '').trim()} onClick={() => void requestInfo(row.TOPUP_ID)}>{busy === row.TOPUP_ID ? 'Sending…' : 'Request information'}</button></>}
        {row.REVIEW_NOTE && <p className="text-xs text-slate-600">Admin review note: {row.REVIEW_NOTE}</p>}
      </article>)}
    </section>
    <section className="rounded-2xl border bg-white p-4"><h4 className="text-sm font-extrabold">Company payment instructions</h4><p className="mt-1 text-xs text-slate-600">Records are inactive by default. Only activate verified Kura Ventures company-owned payment details.</p>
      <form onSubmit={saveInstructions} className="mt-3 grid grid-cols-1 gap-3 sm:grid-cols-2">
        <label className="text-xs font-semibold">Method<select className={input} value={method} onChange={e => setMethod(e.target.value)}><option value="UPI">UPI</option><option value="BANK_TRANSFER">Bank transfer</option></select></label>
        <label className="text-xs font-semibold">Display label<input required maxLength={120} className={input} value={label} onChange={e => setLabel(e.target.value)} /></label>
        <label className="text-xs font-semibold">Payee name<input required maxLength={120} className={input} value={payee} onChange={e => setPayee(e.target.value)} /></label>
        {method === 'UPI' ? <label className="text-xs font-semibold">Verified UPI ID<input required maxLength={120} className={input} value={upi} onChange={e => setUpi(e.target.value)} /></label> : <>
          <label className="text-xs font-semibold">Bank name<input required className={input} value={bank} onChange={e => setBank(e.target.value)} /></label>
          <label className="text-xs font-semibold">Masked account number<input required className={input} value={maskedAccount} onChange={e => setMaskedAccount(e.target.value)} placeholder="XXXXXX1234" /></label>
          <label className="text-xs font-semibold">IFSC<input required className={input} value={ifsc} onChange={e => setIfsc(e.target.value.toUpperCase())} /></label>
        </>}
        <label className="text-xs font-semibold sm:col-span-2">Seller-facing instructions<textarea required maxLength={1000} rows={3} className={input} value={instructionText} onChange={e => setInstructionText(e.target.value)} /></label>
        <label className="flex items-center gap-2 text-xs font-semibold sm:col-span-2"><input type="checkbox" checked={activate} onChange={e => setActivate(e.target.checked)} /> Activate after verifying the details</label>
        <button disabled={busy === 'instructions'} className={button}>{busy === 'instructions' ? 'Saving…' : 'Save payment instructions'}</button>
      </form>
    </section>
    <section className="grid grid-cols-1 gap-4 lg:grid-cols-3">
      <form onSubmit={submitAdjustment} className="space-y-3 rounded-2xl border bg-white p-4"><h4 className="text-sm font-extrabold">Audited prepaid adjustment</h4>
        <label className="block text-xs font-semibold">Seller ID<input required className={input} value={sellerId} onChange={e => setSellerId(e.target.value)} /></label>
        <label className="block text-xs font-semibold">Direction<select className={input} value={adjustmentDirection} onChange={e => setAdjustmentDirection(e.target.value)}><option value="CREDIT">Credit</option><option value="DEBIT">Debit</option></select></label>
        <label className="block text-xs font-semibold">Amount (₹)<input required type="number" min="0.01" max="1000000" step="0.01" className={input} value={adjustmentAmount} onChange={e => setAdjustmentAmount(e.target.value)} /></label>
        <label className="block text-xs font-semibold">Mandatory reason<textarea required minLength={3} maxLength={500} rows={2} className={input} value={adjustmentReason} onChange={e => setAdjustmentReason(e.target.value)} /></label>
        <button className={button} disabled={busy === 'adjustment'}>{busy === 'adjustment' ? 'Recording…' : 'Record adjustment'}</button>
      </form>
      <form onSubmit={submitCreditNote} className="space-y-3 rounded-2xl border bg-white p-4"><h4 className="text-sm font-extrabold">Issue invoice credit note</h4><p className="text-xs text-slate-600">A retry reuses the same idempotency key. Any prepaid amount already allocated to this invoice is restored through a linked ledger credit.</p>
        <label className="block text-xs font-semibold">Invoice ID<input required className={input} value={invoiceId} onChange={e => { setInvoiceId(e.target.value); setCreditNoteKey(''); }} /></label>
        <label className="block text-xs font-semibold">Amount (₹)<input required type="number" min="0.01" step="0.01" className={input} value={creditAmount} onChange={e => { setCreditAmount(e.target.value); setCreditNoteKey(''); }} /></label>
        <label className="block text-xs font-semibold">Mandatory reason<textarea required minLength={3} maxLength={500} rows={2} className={input} value={creditReason} onChange={e => { setCreditReason(e.target.value); setCreditNoteKey(''); }} /></label>
        <button className={button} disabled={busy === 'credit-note'}>{busy === 'credit-note' ? 'Issuing…' : 'Issue separate credit note'}</button>
      </form>
      <form onSubmit={submitDebitNote} className="space-y-3 rounded-2xl border bg-white p-4"><h4 className="text-sm font-extrabold">Issue commercial debit note</h4><p className="text-xs text-slate-600">Creates an append-only adjustment linked to the original statement. It does not rewrite the invoice or assess GST.</p>
        <label className="block text-xs font-semibold">Invoice ID<input required className={input} value={debitInvoiceId} onChange={e => { localStorage.removeItem('ku-admin-debit-note:' + debitInvoiceId.trim()); setDebitInvoiceId(e.target.value); setDebitNoteKey(''); }} /></label>
        <label className="block text-xs font-semibold">Amount (₹)<input required type="number" min="0.01" max="1000000" step="0.01" className={input} value={debitAmount} onChange={e => { localStorage.removeItem('ku-admin-debit-note:' + debitInvoiceId.trim()); setDebitAmount(e.target.value); setDebitNoteKey(''); }} /></label>
        <label className="block text-xs font-semibold">Mandatory reason<textarea required minLength={3} maxLength={500} rows={2} className={input} value={debitReason} onChange={e => { localStorage.removeItem('ku-admin-debit-note:' + debitInvoiceId.trim()); setDebitReason(e.target.value); setDebitNoteKey(''); }} /></label>
        <button className={button} disabled={busy === 'debit-note'}>{busy === 'debit-note' ? 'Issuing…' : 'Issue separate debit note'}</button>
      </form>
    </section>
  </div>;
};
