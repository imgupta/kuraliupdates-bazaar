import React, { useEffect, useRef, useState } from 'react';
import { Database, Play, ShieldCheck } from 'lucide-react';
import { adminApi } from '../../services/domains/adminApi';
import type { AdminDatabasePreset, AdminDatabaseQueryResult } from '../../services/apiTypes';

const presets: { id: AdminDatabasePreset; label: string; help: string }[] = [
  { id: 'FIXTURE_PROFILES', label: 'Staging test account', help: 'Count the existing Buyer, Seller, Rider and Daily Help test profiles. No identity details are returned.' },
  { id: 'SCHEMA_SUMMARY', label: 'Schema object counts', help: 'Count owned tables, columns, indexes, foreign keys, sequences and triggers.' },
  { id: 'TABLE_INVENTORY', label: 'Schema tables', help: 'List owned schema table names only, not record contents.' },
  { id: 'TABLE_COLUMNS', label: 'Table column metadata', help: 'See columns, data types, byte lengths and nullability. Use the exact table name shown in inventory.' },
];

export const AdminDatabaseWorkspace: React.FC = () => {
  const [preset, setPreset] = useState<AdminDatabasePreset>('FIXTURE_PROFILES');
  const [table, setTable] = useState('');
  const [result, setResult] = useState<AdminDatabaseQueryResult | null>(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const generation = useRef(0);
  useEffect(() => () => { generation.current += 1; }, []);
  const tableNeeded = preset === 'TABLE_COLUMNS';
  const validTable = !tableNeeded || /^[A-Z][A-Z0-9_$#]{0,127}$/i.test(table.trim());

  const run = async (event: React.FormEvent) => {
    event.preventDefault();
    if (loading || !validTable) return;
    const request = ++generation.current;
    setLoading(true);
    setError('');
    setResult(null);
    try {
      const response = await adminApi.runDatabasePreset(preset, tableNeeded ? table.trim() : undefined);
      if (request === generation.current) setResult(response);
    } catch (failure) {
      if (request === generation.current)
        setError(failure instanceof Error && failure.message ? failure.message : 'Database query did not complete.');
    } finally {
      if (request === generation.current) setLoading(false);
    }
  };

  return (
    <section aria-labelledby="database-workspace-title" className="rounded-2xl border border-slate-200 bg-white p-4 sm:p-5 space-y-4">
      <div className="flex items-start gap-3">
        <span className="grid size-10 shrink-0 place-items-center rounded-xl bg-purple-50 text-purple-700"><Database className="size-5" aria-hidden="true" /></span>
        <div className="min-w-0 flex-1">
          <h3 id="database-workspace-title" className="text-sm font-extrabold text-slate-900">Database workspace</h3>
          <p className="mt-1 text-xs text-slate-500">Run approved staging diagnostics without leaving Admin.</p>
        </div>
        <span className="flex items-center gap-1 rounded-full bg-emerald-50 px-2 py-1 text-[10px] font-bold text-emerald-700"><ShieldCheck className="size-3.5" aria-hidden="true" /> Read-only</span>
      </div>
      <form onSubmit={run} className="space-y-3">
        <label htmlFor="database-preset" className="block text-xs font-bold text-slate-700">Diagnostic query</label>
        <select id="database-preset" value={preset} disabled={loading}
          onChange={event => { setPreset(event.target.value as AdminDatabasePreset); setError(''); setResult(null); }}
          className="ku-ui-focus w-full min-h-11 rounded-xl border border-slate-300 bg-white px-3 text-sm">
          {presets.map(item => <option key={item.id} value={item.id}>{item.label}</option>)}
        </select>
        <p className="text-xs text-slate-500">{presets.find(item => item.id === preset)?.help}</p>
        {tableNeeded && (
          <div>
            <label htmlFor="database-table" className="block text-xs font-bold text-slate-700">Table name</label>
            <input id="database-table" value={table} disabled={loading} maxLength={128}
              onChange={event => { setTable(event.target.value); setError(''); setResult(null); }}
              placeholder="Exact name, e.g. USERS"
              autoCapitalize="characters" autoComplete="off" spellCheck={false}
              aria-invalid={table.trim() !== '' && !validTable}
              className="ku-ui-focus mt-1 w-full min-h-11 rounded-xl border border-slate-300 px-3 font-mono text-sm" />
          </div>
        )}
        <button type="submit" disabled={loading || !validTable} aria-busy={loading}
          className="ku-ui-focus flex min-h-11 w-full sm:w-auto items-center justify-center gap-2 rounded-xl bg-purple-700 px-4 text-sm font-bold text-white disabled:opacity-50">
          <Play className="size-4" aria-hidden="true" /> {loading ? 'Running query…' : 'Run query'}
        </button>
      </form>
      <p className="text-[11px] text-slate-500">Root admin + fresh MFA required. Queries use fixed server-side SQL and are limited to 100 rows; each execution is audited. No record changes or arbitrary SQL.</p>
      {loading && <p role="status" className="text-sm text-slate-600">Reading database…</p>}
      {error && <p role="alert" className="rounded-xl bg-rose-50 p-3 text-sm text-rose-800">{error}</p>}
      {result && (
        <div className="space-y-2">
          <p role="status" className="text-xs font-bold text-slate-700">{result.rows.length} results{result.truncated ? ' · limited to ' + result.limit : ''}</p>
          {!result.rows.length ? <p className="text-sm text-slate-500">No matching metadata or profiles.</p> : (
            <div className="overflow-x-auto rounded-xl border border-slate-200">
              <table className="w-full text-left text-xs">
                <thead className="bg-slate-50"><tr>{result.columns.map((column, index) => <th scope="col" key={index} className="whitespace-nowrap px-3 py-2 text-slate-600">{column}</th>)}</tr></thead>
                <tbody>{result.rows.map((row, rowIndex) => <tr className="border-t border-slate-100" key={rowIndex}>{row.map((value, index) => <td key={index} className="px-3 py-2 whitespace-nowrap text-slate-900">{value === null ? '—' : String(value)}</td>)}</tr>)}</tbody>
              </table>
            </div>
          )}
        </div>
      )}
    </section>
  );
};
