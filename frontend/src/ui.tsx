import React from 'react';

/** Calls the API with the session token; throws an Error carrying the server's message. */
export type ApiOptions = RequestInit & {
  /** Set for an action that is e-signed: what the user signs. The app then asks for the password before it sends the request. */
  sign?: string;
};
export type Api = (path: string, opts?: ApiOptions) => Promise<any>;
export type Notify = (text: string, kind?: 'ok' | 'error') => void;
export type ModuleProps = { api: Api; notify: Notify };

export function Table({ rows }: { rows: any[][] }) {
  return <table><tbody>{rows.map((r, i) => <tr key={i}>{r.map((c, j) => <td key={j}>{c ?? ''}</td>)}</tr>)}</tbody></table>;
}

// Phase 3B — one reusable text/number/date field: renders the label, the input,
// marks it invalid, and shows the inline error message under it. Every form below
// is built from this plus plain <select> blocks (selects keep their own markup
// because their options come from live data — products, batches, plans, etc.).
export function TF({ label, value, error, onChange, onBlur, type = 'text', step, min, placeholder, testId }: {
  label: string; value: string; error?: string; onChange: (v: string) => void; onBlur?: () => void;
  type?: string; step?: string; min?: string; placeholder?: string; testId?: string;
}) {
  return (
    <label>
      {label}
      <input
        type={type} step={step} min={min} placeholder={placeholder} value={value} data-testid={testId}
        className={error ? 'field-invalid' : ''}
        onChange={e => onChange(e.target.value)}
        onBlur={onBlur}
      />
      {error && <span className="field-error">{error}</span>}
    </label>
  );
}
// Wraps a <select> (passed as children) with the same invalid/error treatment as TF.
export function SF({ label, error, children }: { label: string; error?: string; children: React.ReactNode }) {
  return (
    <label>
      {label}
      {React.isValidElement(children)
        ? React.cloneElement(children as React.ReactElement<any>, { className: [((children as React.ReactElement<any>).props.className || ''), error ? 'field-invalid' : ''].filter(Boolean).join(' ') })
        : children}
      {error && <span className="field-error">{error}</span>}
    </label>
  );
}

/** Table with a header row; scrolls sideways on a phone instead of widening the page. */
export function DataTable({ head, rows, empty = 'No records yet.', testId }: { head: string[]; rows: React.ReactNode[][]; empty?: string; testId?: string }) {
  if (!rows.length) return <p className="empty">{empty}</p>;
  return (
    <div className="table-wrap"><table data-testid={testId}>
      <thead><tr>{head.map(h => <th key={h}>{h}</th>)}</tr></thead>
      <tbody>{rows.map((r, i) => <tr key={i}>{r.map((c, j) => <td key={j}>{c ?? ''}</td>)}</tr>)}</tbody>
    </table></div>
  );
}

const GOOD = ['RELEASED', 'RECONCILED', 'PASS', 'ACCEPT', 'CLOSED', 'ACTIVE', 'APPROVED', 'ACCEPTED', 'VERIFIED', 'VALID', 'IN_TIME'];
const BAD = ['REJECTED', 'FAILED', 'INVESTIGATION_REQUIRED', 'RECALCULATION_REQUIRED', 'FAIL', 'REJECT', 'INACTIVE', 'LOCKED', 'SUSPENDED', 'HOLD', 'REOPENED', 'STOPPED', 'NEEDS_ATTENTION', 'NOT_RECONCILED', 'OVERDUE', 'EXPIRED', 'MISSING', 'NOT_TRAINED', 'NOT_SET'];
export function Badge({ value }: { value: string }) {
  const tone = GOOD.includes(value) ? 'good' : BAD.includes(value) ? 'bad' : 'neutral';
  return <span className={'badge badge--' + tone}>{value.replaceAll('_', ' ')}</span>;
}

/** Server timestamps are local plant time without a zone: show them as they are, to the minute. */
export const when = (v?: string | null) => (v ? v.slice(0, 16).replace('T', ' ') : '');
export const num = (v: string) => (v === '' ? null : Number(v));
