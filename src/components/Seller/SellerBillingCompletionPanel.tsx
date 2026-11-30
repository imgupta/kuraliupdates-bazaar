import React, { useCallback, useEffect, useState } from 'react';
import { API_BASE_URL } from '../../services/http/apiConfig';

const auth = () => {
  const token = localStorage.getItem('kurali_auth_token');
  if (!token) throw new Error('Your seller session has expired. Sign in again.');
  return { Authorization: 'Bearer ' + token };
};
async function read(response: Response) {
  const raw = await response.text(); let data: any = {};
  try { data = raw ? JSON.parse(raw) : {}; } catch { /* handled by status */ }
  if (!response.ok) throw new Error(data.message || data.detail || 'Request failed (' + response.status + ')');
  return data;
}
type Props = { topups: any[]; onRefresh: () => Promise<void> };

export const SellerBillingCompletionPanel: React.FC<Props> = ({ topups, onRefresh }) => {
  const [instructions, setInstructions] = useState<any[]>([]);
  const [files, setFiles] = useState<Record<string, File | null>>({});
  const [notes, setNotes] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const loadInstructions = useCallback(async () => {
    try {
      const result = await read(await fetch(API_BASE_URL + '/sellers/me/billing/payment-instructions', { headers: auth(), cache: 'no-store' }));
      setInstructions(Array.isArray(result) ? result : []);
    } catch (e: any) { setError(e.message || 'Unable to load company payment instructions.'); }
  }, []);
  useEffect(() => { void loadInstructions(); }, [loadInstructions]);

  const uploadProof = async (topupId: string) => {
    const file = files[topupId];
    if (!file) { setError('Choose a PDF, JPEG or PNG payment proof first.'); return; }
    if (file.size < 1 || file.size > 5 * 1024 * 1024) { setError('Payment proof must be 5 MiB or smaller.'); return; }
    setBusy('proof:' + topupId); setError(''); setNotice('');
    try {
      const contentBase64 = await new Promise<string>((resolve, reject) => {
        const reader = new FileReader();
        reader.onerror = () => reject(new Error('Unable to read the selected file.'));
        reader.onload = () => {
          const value = String(reader.result || '');
          const comma = value.indexOf(',');
          if (comma < 0) reject(new Error('Invalid file encoding.'));
          else resolve(value.slice(comma + 1));
        };
        reader.readAsDataURL(file);
      });
      await read(await fetch(API_BASE_URL + '/sellers/me/prepaid-topups/' + encodeURIComponent(topupId) + '/proof', {
        method: 'POST', headers: { ...auth(), 'Content-Type': 'application/json' },
        body: JSON.stringify({ fileName: file.name, contentType: file.type, contentBase64 }),
      }));
      setFiles(current => ({ ...current, [topupId]: null }));
      setNotice('Payment proof uploaded securely. This does not verify the payment or add credit; an administrator must confirm the transaction.');
      await onRefresh();
    } catch (e: any) { setError(e.message || 'Unable to upload payment proof.'); }
    finally { setBusy(''); }
  };

  const resubmit = async (topupId: string) => {
    const note = (notes[topupId] || '').trim();
    if (!note) { setError('Enter the requested information before resubmitting.'); return; }
    setBusy('resubmit:' + topupId); setError(''); setNotice('');
    try {
      await read(await fetch(API_BASE_URL + '/sellers/me/prepaid-topups/' + encodeURIComponent(topupId) + '/resubmit', {
        method: 'POST', headers: { ...auth(), 'Content-Type': 'application/json' }, body: JSON.stringify({ note }),
      }));
      setNotes(current => ({ ...current, [topupId]: '' }));
      setNotice('Your additional information has been submitted for review.'); await onRefresh();
    } catch (e: any) { setError(e.message || 'Unable to resubmit top-up information.'); }
    finally { setBusy(''); }
  };

  const input = 'mt-1 min-h-10 w-full rounded-lg border border-slate-300 bg-white px-3 text-xs';
  return <section className="space-y-3 rounded-2xl border border-slate-200 bg-white p-4" aria-labelledby="seller-billing-completion">
    <div><h3 id="seller-billing-completion" className="text-sm font-extrabold text-slate-950">Payment instructions and proof</h3><p className="mt-1 text-xs text-slate-600">Transfer only to verified company payment details shown below. Uploading a receipt does not automatically verify a payment.</p></div>
    {error && <p role="alert" className="rounded-lg bg-rose-50 p-3 text-xs text-rose-800">{error}</p>}
    {notice && <p role="status" className="rounded-lg bg-emerald-50 p-3 text-xs text-emerald-800">{notice}</p>}
    {instructions.length === 0 ? <p className="rounded-lg border border-dashed p-3 text-xs text-slate-500">Payment instructions are not available yet. Contact KuraliUpdates support; do not transfer funds to unverified accounts.</p> : <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">{instructions.map(item => <article key={item.INSTRUCTION_ID} className="rounded-xl border border-slate-200 bg-slate-50 p-3 text-xs">
      <p className="font-extrabold text-slate-900">{item.DISPLAY_LABEL}</p><p className="mt-1 text-slate-700">Payee: {item.PAYEE_NAME}</p>
      {item.PAYMENT_METHOD === 'UPI' ? <p className="mt-1 break-all font-bold">UPI ID: {item.UPI_ID}</p> : <><p className="mt-1">Bank: {item.BANK_NAME}</p><p>Account: {item.ACCOUNT_NUMBER_MASKED}</p><p>IFSC: {item.IFSC}</p></>}
      <p className="mt-2 whitespace-pre-wrap text-slate-600">{item.INSTRUCTION_TEXT}</p>
    </article>)}</div>}
    <div className="space-y-2">
      {topups.filter(row => row.STATUS === 'PENDING').map(row => <article key={row.TOPUP_ID} className="space-y-2 rounded-xl border border-slate-200 p-3">
        <div className="flex flex-wrap justify-between gap-2"><p className="text-xs font-bold">{row.TOPUP_ID} · ₹{Number(row.AMOUNT || 0).toLocaleString('en-IN')}</p><span className="text-[11px] font-bold text-amber-800">{row.REVIEW_STATE || 'PENDING'}</span></div>
        {row.INFO_REQUEST_NOTE && <div className="rounded-lg bg-amber-50 p-2 text-xs text-amber-900"><strong>Information requested:</strong> {row.INFO_REQUEST_NOTE}</div>}
        <label className="block text-xs font-semibold">Payment proof (PDF, JPEG or PNG; maximum 5 MiB)<input type="file" accept="application/pdf,image/jpeg,image/png" className={input} onChange={e => setFiles(current => ({ ...current, [row.TOPUP_ID]: e.target.files?.[0] || null }))} /></label>
        <button type="button" disabled={!!busy || !files[row.TOPUP_ID]} onClick={() => void uploadProof(row.TOPUP_ID)} className="min-h-9 rounded-lg border px-3 text-xs font-bold disabled:opacity-50">{busy === 'proof:' + row.TOPUP_ID ? 'Uploading…' : 'Upload payment proof'}</button>
        {row.REVIEW_STATE === 'INFO_REQUESTED' && <><label className="block text-xs font-semibold">Your response<textarea rows={2} maxLength={500} value={notes[row.TOPUP_ID] || ''} onChange={e => setNotes(current => ({ ...current, [row.TOPUP_ID]: e.target.value }))} className="mt-1 w-full rounded-lg border p-2 text-xs" placeholder="Provide the requested details" /></label><button type="button" disabled={!!busy || !(notes[row.TOPUP_ID] || '').trim()} onClick={() => void resubmit(row.TOPUP_ID)} className="min-h-9 rounded-lg bg-slate-900 px-3 text-xs font-bold text-white disabled:opacity-50">{busy === 'resubmit:' + row.TOPUP_ID ? 'Submitting…' : 'Resubmit information'}</button></>}
      </article>)}
    </div>
  </section>;
};
