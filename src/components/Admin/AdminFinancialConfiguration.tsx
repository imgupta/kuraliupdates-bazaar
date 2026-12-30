import React, { useCallback, useEffect, useState } from 'react';
import { API_BASE_URL } from '../../services/http/apiConfig';

type Configuration = {
  taxRules: any[];
  buyerPlatformFeeRules: any[];
  sellerPlatformFeeRules: any[];
  sellerTaxProfiles: any[];
  kuTaxProfiles: any[];
  deliveryClassifications: any[];
  audit: any[];
  buyerFixedFeeActivationEnabled: boolean;
  notice: string;
};

const initialDraft: Record<string, string> = {
  effectiveFrom: new Date().toISOString().slice(0, 10),
  effectiveTo: '',
  changeReason: '',
  evidenceReference: '',
  taxCategoryCode: '',
  chargeCode: 'PRODUCT_GST',
  supplyType: 'GOODS',
  taxApplicability: 'UNRESOLVED',
  taxRate: '',
  cgstRate: '',
  sgstRate: '',
  igstRate: '',
  cessRate: '',
  classificationCode: '',
  priceMode: 'UNCONFIGURED',
  jurisdictionMode: 'UNRESOLVED',
  feeScope: 'PLATFORM',
  scopeReference: '',
  feeModel: 'FIXED',
  feeValue: '',
  feeBasis: 'FIXED_PER_ORDER',
  feeTaxCategoryCode: '',
  sellerId: '',
  sellerTaxRegime: '',
  sellerGstin: '',
  sellerLegalName: '',
  sellerRegisteredAddress: '',
  sellerStateCode: '',
  sellerPlaceOfSupply: '',
  legalEntityName: 'Kura Ventures Private Limited',
  registrationStatus: 'PENDING',
  gstin: '',
  registeredAddress: '',
  stateCode: '',
  placeOfSupply: '',
  invoiceSeriesPrefix: '',
  commissionSacCode: '',
  buyerPlatformFeeSacCode: '',
  sellerPlatformFeeSacCode: '',
  deliverySacCode: '',
  eInvoiceAssessment: 'UNASSESSED',
  eWayBillAssessment: 'UNASSESSED',
  supplierModel: 'UNRESOLVED',
  collector: 'UNRESOLVED',
  beneficiary: 'UNRESOLVED',
  revenueRecognition: 'UNRESOLVED',
  deliveryPriceMode: 'UNCONFIGURED',
  supplierReference: '',
  serviceTaxCategoryCode: '',
  serviceClassificationCode: '',
};

const tokenHeaders = () => {
  const token = '';
  
  return {};
};

async function readJson(response: Response) {
  const raw = await response.text();
  let data: any = {};
  try { data = raw ? JSON.parse(raw) : {}; } catch { /* handled by status below */ }
  if (!response.ok) throw new Error(data.message || data.detail || 'Request failed (' + response.status + ')');
  return data;
}

const money = (value: unknown) => new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' }).format(Number(value || 0));

export const AdminFinancialConfiguration: React.FC = () => {
  const [config, setConfig] = useState<Configuration | null>(null);
  const [kind, setKind] = useState('tax');
  const [draft, setDraft] = useState(initialDraft);
  const [busy, setBusy] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const refresh = useCallback(async () => {
    setBusy('load'); setError('');
    try {
      const data = await readJson(await fetch(API_BASE_URL + '/admin/financial-configuration', {
        headers: tokenHeaders(), cache: 'no-store',
      }));
      setConfig(data);
    } catch (cause: any) {
      setError(cause.message || 'Unable to load financial configuration.');
    } finally { setBusy(''); }
  }, []);

  useEffect(() => { void refresh(); }, [refresh]);

  const set = (key: string, value: string) => setDraft(current => ({ ...current, [key]: value }));

  const saveDraft = async (event: React.FormEvent) => {
    event.preventDefault(); setBusy('save'); setError(''); setNotice('');
    const common = {
      effectiveFrom: draft.effectiveFrom,
      effectiveTo: draft.effectiveTo || null,
      changeReason: draft.changeReason.trim(),
      evidenceReference: draft.evidenceReference.trim(),
    };
    let path = '';
    let body: any = common;
    if (kind === 'tax') {
      path = '/tax-rules';
      body = {
        ...common, taxCategoryCode: draft.taxCategoryCode, chargeCode: draft.chargeCode,
        supplyType: draft.supplyType, taxApplicability: draft.taxApplicability,
        taxRate: Number(draft.taxRate), priceMode: draft.priceMode,
        jurisdictionMode: draft.jurisdictionMode,
        taxComponentSplit: [draft.cgstRate,draft.sgstRate,draft.igstRate,draft.cessRate].some(value => value !== '')
          ? { cgstRate: draft.cgstRate === '' ? null : Number(draft.cgstRate),
              sgstRate: draft.sgstRate === '' ? null : Number(draft.sgstRate),
              igstRate: draft.igstRate === '' ? null : Number(draft.igstRate),
              cessRate: draft.cessRate === '' ? null : Number(draft.cessRate) } : null,
        classificationCode: draft.classificationCode || null,
      };
    } else if (kind === 'buyer-fee') {
      path = '/buyer-platform-fee-rules';
      body = {
        ...common, scope: draft.feeScope, scopeReference: draft.scopeReference || null,
        feeModel: draft.feeModel, feeValue: Number(draft.feeValue),
        basis: draft.feeBasis, taxCategoryCode: draft.feeTaxCategoryCode || null,
      };
    } else if (kind === 'seller-tax-profile') {
      path = '/seller-tax-profiles';
      body = {
        ...common, sellerId: draft.sellerId.trim(), taxRegime: draft.sellerTaxRegime,
        gstin: draft.sellerGstin || null, legalName: draft.sellerLegalName || null,
        registeredAddress: draft.sellerRegisteredAddress || null,
        stateCode: draft.sellerStateCode || null, placeOfSupply: draft.sellerPlaceOfSupply || null,
      };
    } else if (kind === 'ku-profile') {
      path = '/ku-tax-profiles';
      body = {
        ...common, legalEntityName: draft.legalEntityName,
        registrationStatus: draft.registrationStatus, gstin: draft.gstin || null,
        registeredAddress: draft.registeredAddress || null, stateCode: draft.stateCode || null,
        placeOfSupply: draft.placeOfSupply || null, invoiceSeriesPrefix: draft.invoiceSeriesPrefix || null,
        commissionSacCode: draft.commissionSacCode || null,
        buyerPlatformFeeSacCode: draft.buyerPlatformFeeSacCode || null,
        sellerPlatformFeeSacCode: draft.sellerPlatformFeeSacCode || null,
        deliverySacCode: draft.deliverySacCode || null,
        eInvoiceAssessment: draft.eInvoiceAssessment, eWayBillAssessment: draft.eWayBillAssessment,
      };
    } else {
      path = '/delivery-classifications';
      body = {
        ...common, supplierModel: draft.supplierModel, collector: draft.collector,
        beneficiary: draft.beneficiary, revenueRecognition: draft.revenueRecognition,
        deliveryPriceMode: draft.deliveryPriceMode, supplierReference: draft.supplierReference || null,
        serviceTaxCategoryCode: draft.serviceTaxCategoryCode || null,
        serviceClassificationCode: draft.serviceClassificationCode || null,
      };
    }
    try {
      const result = await readJson(await fetch(API_BASE_URL + '/admin/financial-configuration' + path, {
        method: 'POST', headers: { ...tokenHeaders(), 'Content-Type': 'application/json' },
        body: JSON.stringify(body),
      }));
      setNotice('Draft saved: ' + (result.configurationId || result.profileVersionId) + '. It is unapproved and inactive.');
      setDraft(current => ({ ...initialDraft, effectiveFrom: current.effectiveFrom }));
      await refresh();
    } catch (cause: any) {
      setError(cause.message || 'Unable to save configuration draft.');
    } finally { setBusy(''); }
  };

  const toggleBuyerFee = async (id: string, active: boolean) => {
    if (busy) return;
    const reason = window.prompt('Change reason (required):');
    const evidenceReference = window.prompt('Evidence reference (required):');
    if (!reason?.trim() || !evidenceReference?.trim()) return;
    try {
      setBusy(id); setError(''); setNotice('');
      await readJson(await fetch(API_BASE_URL + '/admin/financial-configuration/buyer-platform-fee-rules/' + encodeURIComponent(id) + '/activation', {
        method: 'PUT', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({active,reason:reason.trim(),evidenceReference:evidenceReference.trim()}),
      }));
      setNotice(active ? 'Buyer platform fee activated.' : 'Buyer platform fee deactivated.');
      await refresh();
    } catch (cause: any) { setError(cause.message || 'Unable to change fee activation.'); }
    finally { setBusy(''); }
  };

  const decide = async (type: string, id: string, decision: 'APPROVE' | 'REJECT') => {
    const reason = window.prompt((decision === 'APPROVE' ? 'Approval' : 'Rejection') + ' reason and evidence summary (required):');
    if (!reason?.trim()) return;
    const evidenceReference = window.prompt('Evidence reference (CA/legal review reference or internal record):');
    if (!evidenceReference?.trim()) return;
    setBusy(id); setError(''); setNotice('');
    try {
      await readJson(await fetch(API_BASE_URL + '/admin/financial-configuration/' + encodeURIComponent(type) + '/' + encodeURIComponent(id) + '/decision', {
        method: 'POST', headers: { ...tokenHeaders(), 'Content-Type': 'application/json' },
        body: JSON.stringify({ decision, reason: reason.trim(), evidenceReference: evidenceReference.trim() }),
      }));
      setNotice(decision === 'APPROVE'
        ? 'Configuration approved for governance review. It remains inactive and does not affect checkout or invoices.'
        : 'Configuration rejected. It remains inactive.');
      await refresh();
    } catch (cause: any) {
      setError(cause.message || 'Unable to record the configuration decision.');
    } finally { setBusy(''); }
  };

  const field = (key: string, label: string, required = false, type = 'text', maxLength = 180) => (
    <label key={key} className="block min-w-0 text-xs font-semibold text-slate-700">
      {label}
      <input required={required} type={type} step={type === 'number' ? 'any' : undefined} maxLength={maxLength} value={draft[key] || ''}
        onChange={event => set(key, event.target.value)}
        className="mt-1 box-border min-h-10 w-full rounded-lg border border-slate-300 bg-white px-3 text-sm" />
    </label>
  );

  const select = (key: string, label: string, options: string[]) => (
    <label key={key} className="block min-w-0 text-xs font-semibold text-slate-700">
      {label}
      <select required value={draft[key] || options[0]} onChange={event => set(key, event.target.value)}
        className="mt-1 box-border min-h-10 w-full rounded-lg border border-slate-300 bg-white px-3 text-sm">
        {options.map(option => <option key={option} value={option}>{option ? option.replace(/_/g, ' ') : 'Choose…'}</option>)}
      </select>
    </label>
  );

  const groups = [
    { type: 'TAX_RULE', title: 'GST tax rules', rows: config?.taxRules || [], id: 'TAX_RULE_ID' },
    { type: 'BUYER_PLATFORM_FEE', title: 'Buyer platform fee rules', rows: config?.buyerPlatformFeeRules || [], id: 'RULE_ID' },
    { type: 'SELLER_PLATFORM_FEE', title: 'Seller platform fee rules', rows: config?.sellerPlatformFeeRules || [], id: 'RULE_ID' },
    { type: 'SELLER_TAX_PROFILE', title: 'Seller tax-profile versions', rows: config?.sellerTaxProfiles || [], id: 'PROFILE_VERSION_ID' },
    { type: 'KU_TAX_PROFILE', title: 'KU legal / tax profiles', rows: config?.kuTaxProfiles || [], id: 'PROFILE_ID' },
    { type: 'DELIVERY_CLASSIFICATION', title: 'Delivery classifications', rows: config?.deliveryClassifications || [], id: 'CLASSIFICATION_ID' },
  ];

  return <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-4">
    <header>
      <h2 className="text-base font-black text-slate-950">Financial tax and fee configuration</h2>
      <p className="mt-1 text-xs text-slate-600">Create auditable drafts and record review decisions. Approval is not activation. Only approved fixed buyer fees can be activated separately.</p>
    </header>
    {error && <p role="alert" className="rounded-lg bg-rose-50 p-3 text-sm text-rose-800">{error}</p>}
    {notice && <p role="status" className="rounded-lg bg-emerald-50 p-3 text-sm text-emerald-800">{notice}</p>}
    <div className="rounded-xl border border-amber-200 bg-amber-50 p-3 text-xs text-amber-900">
      <strong>CA / legal approval gate:</strong> rates, tax treatment, supplier classification and invoice identity must be confirmed by qualified reviewers. Approved records remain inactive until a separate activation. A fixed fee applies to each seller order, including pickup. Statutory tax invoice and financial feature flags remain OFF.
    </div>
    <div className="flex flex-wrap gap-2">
      <button type="button" onClick={() => setKind('tax')} className={'min-h-9 rounded-lg px-3 text-xs font-bold ' + (kind === 'tax' ? 'bg-slate-900 text-white' : 'border')}>GST tax rule</button>
      <button type="button" onClick={() => setKind('buyer-fee')} className={'min-h-9 rounded-lg px-3 text-xs font-bold ' + (kind === 'buyer-fee' ? 'bg-slate-900 text-white' : 'border')}>Buyer platform fee</button>
      <button type="button" onClick={() => setKind('seller-tax-profile')} className={'min-h-9 rounded-lg px-3 text-xs font-bold ' + (kind === 'seller-tax-profile' ? 'bg-slate-900 text-white' : 'border')}>Seller tax profile</button>
      <button type="button" onClick={() => setKind('ku-profile')} className={'min-h-9 rounded-lg px-3 text-xs font-bold ' + (kind === 'ku-profile' ? 'bg-slate-900 text-white' : 'border')}>KU legal / tax profile</button>
      <button type="button" onClick={() => setKind('delivery')} className={'min-h-9 rounded-lg px-3 text-xs font-bold ' + (kind === 'delivery' ? 'bg-slate-900 text-white' : 'border')}>Delivery classification</button>
    </div>
    <form onSubmit={saveDraft} className="grid grid-cols-1 gap-3 rounded-xl border bg-slate-50 p-3 sm:grid-cols-2">
      {kind === 'tax' && <>
        {field('taxCategoryCode', 'Tax category code', true, 'text', 40)}
        {select('chargeCode', 'Charge code', ['PRODUCT_GST','COMMISSION_GST','BUYER_SERVICE_GST','SELLER_PLATFORM_FEE_GST','BUYER_DELIVERY_FEE'])}
        {select('supplyType', 'Supply type', ['GOODS','SERVICE'])}
        {select('taxApplicability', 'Tax applicability', ['UNRESOLVED','TAXABLE','EXEMPT','NIL_RATED','ZERO_RATED','OUT_OF_SCOPE','UNASSESSED'])}
        {field('taxRate', 'Proposed rate (%)', true, 'number')}
        {field('cgstRate', 'CGST split (%) · optional', false, 'number')}
        {field('sgstRate', 'SGST split (%) · optional', false, 'number')}
        {field('igstRate', 'IGST split (%) · optional', false, 'number')}
        {field('cessRate', 'CESS split (%) · optional', false, 'number')}
        {field('classificationCode', 'Classification code · optional', false, 'text', 40)}
        {select('priceMode', 'Price mode', ['UNCONFIGURED','INCLUSIVE','EXCLUSIVE'])}
        {select('jurisdictionMode', 'Jurisdiction', ['UNRESOLVED','INTRA_STATE','INTER_STATE'])}
      </>}
      {kind === 'buyer-fee' && <>
        {select('feeScope', 'Fee scope', ['PLATFORM','SELLER_PLAN','SELLER','ORDER'])}
        {field('scopeReference', 'Scope reference (optional)')}
        {select('feeModel', 'Fee model', ['FIXED','PERCENTAGE'])}
        {field('feeValue', 'Proposed fee value', true, 'number')}
        {select('feeBasis', 'Fee basis', ['CONTRACT_DEFINED','PRODUCT_TAXABLE_VALUE','PRODUCT_GROSS_VALUE','ORDER_PAYABLE','FIXED_PER_ORDER'])}
        {field('feeTaxCategoryCode', 'Tax category code (optional)', false, 'text', 40)}
      </>}
      {kind === 'seller-tax-profile' && <>
        {field('sellerId', 'Seller ID', true, 'text', 64)}
        {select('sellerTaxRegime', 'Seller tax regime', ['', 'GST_REGISTERED','NON_GST'])}
        {field('sellerGstin', 'Seller GSTIN (required when GST registered)', false, 'text', 15)}
        {field('sellerLegalName', 'Seller legal name', false, 'text', 180)}
        {field('sellerRegisteredAddress', 'Seller registered address', false, 'text', 500)}
        {field('sellerStateCode', 'Seller state code', false, 'text', 2)}
        {field('sellerPlaceOfSupply', 'Seller place of supply', false, 'text', 80)}
      </>}
      {kind === 'ku-profile' && <>
        {field('legalEntityName', 'Legal entity name', true)}
        {select('registrationStatus', 'GST registration status', ['PENDING','REGISTERED','NOT_REGISTERED'])}
        {field('gstin', 'GSTIN (only if registered)', false, 'text', 15)}
        {field('registeredAddress', 'Registered address', false, 'text', 500)}
        {field('stateCode', 'State code', false, 'text', 2)}
        {field('placeOfSupply', 'Place of supply', false, 'text', 80)}
        {field('invoiceSeriesPrefix', 'Invoice series prefix', false, 'text', 24)}
        {field('commissionSacCode', 'Commission SAC code', false, 'text', 20)}
        {field('buyerPlatformFeeSacCode', 'Buyer platform fee SAC code', false, 'text', 20)}
        {field('sellerPlatformFeeSacCode', 'Seller platform fee SAC code', false, 'text', 20)}
        {field('deliverySacCode', 'Delivery SAC code', false, 'text', 20)}
        {select('eInvoiceAssessment', 'E-invoice assessment', ['UNASSESSED','APPLICABLE','NOT_APPLICABLE'])}
        {select('eWayBillAssessment', 'E-way bill assessment', ['UNASSESSED','APPLICABLE','NOT_APPLICABLE'])}
      </>}
      {kind === 'delivery' && <>
        {select('supplierModel', 'Supplier model', ['UNRESOLVED','KU_SUPPLIED','INDEPENDENT_PROVIDER','PASS_THROUGH'])}
        {select('collector', 'Who collects', ['UNRESOLVED','SELLER','KURALI_UPDATES','DELIVERY_PROVIDER'])}
        {select('beneficiary', 'Who benefits', ['UNRESOLVED','SELLER','KURALI_UPDATES','DELIVERY_PROVIDER','GOVERNMENT'])}
        {select('revenueRecognition', 'Revenue recognition', ['UNRESOLVED','KU_REVENUE','PROVIDER_PAYABLE','PASS_THROUGH','NOT_KU_REVENUE'])}
        {select('deliveryPriceMode', 'Delivery price mode', ['UNCONFIGURED','INCLUSIVE','EXCLUSIVE'])}
        {field('supplierReference', 'Supplier reference')}
        {field('serviceTaxCategoryCode', 'Service tax category')}
        {field('serviceClassificationCode', 'Service classification code')}
      </>}
      {field('effectiveFrom', 'Effective from', true, 'date')}
      {field('effectiveTo', 'Effective to · optional', false, 'date')}
      {field('changeReason', 'Change reason', true, 'text', 500)}
      {field('evidenceReference', 'Evidence reference', true, 'text', 500)}
      <div className="flex flex-wrap items-center gap-2 sm:col-span-2">
        <button type="submit" disabled={busy === 'save'} className="min-h-10 rounded-lg bg-slate-900 px-4 text-xs font-bold text-white disabled:opacity-50">{busy === 'save' ? 'Saving…' : 'Save inactive draft'}</button>
        <span className="text-[11px] text-slate-500">Drafts are versioned as new records; existing snapshots and invoices are not recalculated.</span>
      </div>
    </form>

    <div className="space-y-3">
      <div className="flex items-center justify-between gap-2"><h3 className="text-sm font-extrabold">Configuration review queue</h3><button type="button" onClick={() => void refresh()} disabled={busy === 'load'} className="min-h-9 rounded-lg border px-3 text-xs font-bold">Refresh</button></div>
      {groups.map(group => <section key={group.type} className="space-y-2 rounded-xl border p-3">
        <h4 className="text-xs font-extrabold">{group.title}</h4>
        {group.rows.length === 0 ? <p className="text-xs text-slate-500">No records.</p> : group.rows.map((row: any) => {
          const id = String(row[group.id]);
          const status = String(row.REVIEW_STATUS || (Number(row.APPROVED) === 1 ? 'APPROVED' : 'DRAFT'));
          const description = row.TAX_CATEGORY_CODE || row.SCOPE || row.LEGAL_ENTITY_NAME || row.SUPPLIER_MODEL
              || (row.SELLER_ID ? (row.STORE_NAME || row.LEGAL_NAME || row.SELLER_ID) + ' · ' + (row.TAX_REGIME || row.FEE_MODEL || '') + (row.FEE_VALUE ? ' ' + row.FEE_VALUE : '') : row.TAX_REGIME || id);
          return <article key={id} className="flex flex-wrap items-center justify-between gap-2 rounded-lg bg-slate-50 p-3">
            <div className="min-w-0"><p className="break-all text-xs font-bold">{description} · {id}</p><p className="mt-1 text-[11px] text-slate-600">{status} · {row.EFFECTIVE_FROM || '—'} · {Number(row.ACTIVE) === 1 ? 'ACTIVE' : 'INACTIVE'}</p><p className="mt-1 text-[11px] text-slate-500">{row.CHANGE_REASON || 'No reason recorded'} {row.EVIDENCE_REFERENCE ? '· ' + row.EVIDENCE_REFERENCE : ''}</p></div>
            {(status === 'DRAFT' || status === 'PENDING_APPROVAL') && <div className="flex gap-2"><button type="button" disabled={!!busy} onClick={() => void decide(group.type, id, 'APPROVE')} className="min-h-9 rounded-lg bg-emerald-700 px-3 text-[11px] font-bold text-white disabled:opacity-50">Approve</button><button type="button" disabled={!!busy} onClick={() => void decide(group.type, id, 'REJECT')} className="min-h-9 rounded-lg border border-rose-300 px-3 text-[11px] font-bold text-rose-700 disabled:opacity-50">Reject</button></div>}
            {group.type === 'BUYER_PLATFORM_FEE' && <p className="text-xs">{row.FEE_MODEL === 'FIXED' ? '₹' : ''}{row.FEE_VALUE}{row.FEE_MODEL === 'PERCENTAGE' ? '%' : ''} · {row.FEE_BASIS}</p>}
            {(config?.buyerFixedFeeActivationEnabled || Number(row.ACTIVE) === 1) && group.type === 'BUYER_PLATFORM_FEE' && status === 'APPROVED' && row.SCOPE === 'PLATFORM' && (Number(row.ACTIVE) === 1 || (row.FEE_MODEL === 'FIXED' && row.FEE_BASIS === 'FIXED_PER_ORDER')) && <button type="button" disabled={!!busy} onClick={() => void toggleBuyerFee(id, Number(row.ACTIVE) !== 1)} className="rounded-lg border px-3 py-2 text-xs font-bold">{Number(row.ACTIVE) === 1 ? 'Deactivate' : 'Activate'}</button>}
          </article>;
        })}
      </section>)}
    </div>

    <section className="space-y-2 rounded-xl border p-3">
      <h3 className="text-sm font-extrabold">Configuration audit trail</h3>
      {(config?.audit || []).length === 0 ? <p className="text-xs text-slate-500">No configuration decisions recorded.</p> : <div className="max-h-64 space-y-2 overflow-auto">{config?.audit.map((row: any) => <article key={row.AUDIT_ID} className="rounded-lg bg-slate-50 p-2 text-xs"><p className="font-bold">{row.CONFIGURATION_TYPE} · {row.ACTION}</p><p className="mt-1 text-slate-600">{row.CONFIGURATION_ID} · {row.ACTOR} · {row.CREATED_AT}</p><p className="mt-1">{row.REASON}</p>{row.EVIDENCE_REFERENCE && <p className="text-slate-500">Evidence: {row.EVIDENCE_REFERENCE}</p>}</article>)}</div>}
    </section>
  </section>;
};
