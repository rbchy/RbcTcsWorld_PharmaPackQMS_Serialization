import React, { useEffect, useState } from 'react';
import { Badge, DataTable, ModuleProps, SF, TF, num, when } from '../ui';

type Product = { id: number; productCode: string; productName: string; oeb: number | null };
type Line = { id: number; lineCode: string; lineName: string; maxOeb: number };
type Machine = { id: number; equipmentCode: string; equipmentName: string };
type Cleaning = { id: number; lineCode: string; equipmentCode: string | null; type: string; status: string; previousBatch: string | null; previousProduct: string | null; previousOeb: number | null;
  method: string; remarks: string | null; cleanedBy: string; cleanedAt: string; validUntil: string; verifiedBy: string | null; verificationReason: string | null };

/** What the class asks for, in one line; the site decides the details. The full table is in docs/gmp/README.md. */
const OEB_NOTE: Record<string, string> = {
  1: 'Low hazard: standard gowning, gloves and eye protection.',
  2: 'Low to moderate hazard: standard gowning; remove dust with a vacuum.',
  3: 'Moderate hazard: local exhaust at dust points, HEPA vacuum, no dry sweeping.',
  4: 'High hazard: closed transfer, separate room, respirator as EHS decides, wet cleaning.',
  5: 'Very high hazard: isolator or closed system, highest PPE, contained waste.',
};
const BLANK = { lineId: '', equipmentId: '', type: '', method: '', remarks: '' };

export default function CleaningScreen({ api, notify, products, lines, machines, canVerify, isQa, onChanged }: ModuleProps & {
  products: Product[]; lines: Line[]; machines: Machine[]; canVerify: boolean; isQa: boolean; onChanged: () => void;
}) {
  const [rows, setRows] = useState<Cleaning[]>([]);
  const [f, setF] = useState(BLANK);
  const [pendingId, setPendingId] = useState('');
  const [reason, setReason] = useState('');
  const [pf, setPf] = useState({ id: '', oeb: '', reason: '' });
  const [lf, setLf] = useState({ id: '', oeb: '', reason: '' });

  const load = () => api('/cleanings').then(setRows).catch(e => notify(e.message, 'error'));
  useEffect(() => { load(); }, []);

  const run = async (work: () => Promise<any>, done: string) => {
    try { await work(); notify(done); return true; } catch (x: any) { notify(x.message, 'error'); return false; }
  };
  const save = async (e: React.FormEvent) => {
    e.preventDefault();
    const body = { lineId: num(f.lineId), equipmentId: num(f.equipmentId), type: f.type || null, method: f.method, remarks: f.remarks || null };
    if (await run(() => api('/cleanings', { method: 'POST', body: JSON.stringify(body) }), 'Cleaning recorded, waiting for a second person')) { setF(BLANK); setPendingId(''); load(); }
  };

  const pending = rows.filter(r => r.status === 'CLEANED');
  const current = pending.find(p => String(p.id) === pendingId) ?? pending[0];
  const decide = async (decision: 'VERIFY' | 'REJECT') => {
    const ok = decision === 'VERIFY';
    if (await run(() => api(`/cleanings/${current.id}/verification`, { sign: ok ? 'Verify the cleaning' : 'Reject the cleaning', method: 'POST', body: JSON.stringify({ decision, reason: reason.trim() }) }),
      ok ? 'Cleaning verified and signed' : 'Cleaning rejected and signed')) { setReason(''); setPendingId(''); load(); }
  };
  const classify = async (e: React.FormEvent, path: string, form: typeof pf, sign: string, reset: () => void) => {
    e.preventDefault();
    if (await run(() => api(path, { sign, method: 'PUT', body: JSON.stringify({ oeb: num(form.oeb), reason: form.reason.trim() }) }), 'OEB class saved and signed')) { reset(); onChanged(); }
  };
  const classes = <><option value="">Select</option>{[1, 2, 3, 4, 5].map(n => <option key={n} value={n}>OEB {n}</option>)}</>;

  return <>
    <h2>Record a cleaning</h2>
    <p>A line is cleared for a batch only after a verified cleaning since its last run. A change of product needs a MAJOR cleaning.</p>
    <form className="form" onSubmit={save}>
      <SF label="Line*"><select value={f.lineId} onChange={e => setF({ ...f, lineId: e.target.value })}>
        <option value="">Select</option>{lines.map(l => <option key={l.id} value={l.id}>{l.lineCode} - {l.lineName}</option>)}
      </select></SF>
      <SF label="What was cleaned"><select value={f.equipmentId} onChange={e => setF({ ...f, equipmentId: e.target.value })}>
        <option value="">The whole line</option>{machines.map(m => <option key={m.id} value={m.id}>Only {m.equipmentCode} - {m.equipmentName}</option>)}
      </select></SF>
      <SF label="Type*"><select value={f.type} onChange={e => setF({ ...f, type: e.target.value })}>
        <option value="">Select</option><option value="MINOR">MINOR: same product follows</option><option value="MAJOR">MAJOR: full procedure</option>
      </select></SF>
      <TF label="Method*" value={f.method} onChange={v => setF({ ...f, method: v })} placeholder="e.g. SOP-CLN-004, HEPA vacuum and wipe" />
      <TF label="Remarks" value={f.remarks} onChange={v => setF({ ...f, remarks: v })} />
      <button className="primary">Record cleaning</button>
    </form>

    <h2>Check by a second person</h2>
    {!current ? <p className="empty">No cleaning is waiting for a check.</p> : !canVerify ? <p className="empty">{pending.length} cleaning(s) wait for a supervisor or QA.</p> :
      <form className="form" onSubmit={e => { e.preventDefault(); decide('VERIFY'); }}>
        <SF label="Waiting for a check"><select value={current.id} onChange={e => setPendingId(e.target.value)}>
          {pending.map(p => <option key={p.id} value={p.id}>#{p.id} {p.lineCode}{p.equipmentCode ? `, ${p.equipmentCode}` : ''}, {p.type}</option>)}
        </select></SF>
        <div>
          Cleaned by {current.cleanedBy} at {when(current.cleanedAt)}<br />{current.method}{current.remarks ? `. ${current.remarks}` : ''}
          {current.previousBatch && <><br />Before: {current.previousProduct}, batch {current.previousBatch}{current.previousOeb ? `, OEB ${current.previousOeb}` : ''}</>}
        </div>
        <TF label="Reason*" value={reason} onChange={setReason} placeholder="e.g. Visually clean" />
        <div className="toolbar">
          <button className="chip-btn">Verify and sign</button>
          <button type="button" className="chip-btn" onClick={() => decide('REJECT')}>Reject and sign</button>
        </div>
      </form>}

    <h2>Cleaning log</h2>
    <DataTable testId="cleaning-table" head={['Cleaned', 'Line', 'Machine', 'Type', 'Previous product', 'Method', 'Cleaned by', 'Checked by', 'Valid until', 'Status']}
      rows={rows.map(r => [when(r.cleanedAt), r.lineCode, r.equipmentCode ?? 'Whole line', r.type, r.previousProduct, r.method, r.cleanedBy, r.verifiedBy, when(r.validUntil), <Badge value={r.status} />])} />

    <h2>OEB classes</h2>
    <p>The occupational exposure band says how much protection the people on the line need. Each company defines its own bands.</p>
    <DataTable testId="oeb-products" head={['Product', 'Name', 'OEB', 'What it asks for']}
      rows={products.map(p => [p.productCode, p.productName, p.oeb ?? <Badge value="NOT_SET" />, p.oeb ? OEB_NOTE[p.oeb] : 'Cannot go on a line until QA sets a class'])} />
    <DataTable head={['Line', 'Name', 'Approved up to']} rows={lines.map(l => [l.lineCode, l.lineName, `OEB ${l.maxOeb}`])} />
    {isQa && <>
      <h3>Set the class of a product</h3>
      <form className="form" onSubmit={e => classify(e, `/products/${pf.id}/oeb`, pf, 'Set the OEB class of the product', () => setPf({ id: '', oeb: '', reason: '' }))}>
        <SF label="Product*"><select value={pf.id} onChange={e => setPf({ ...pf, id: e.target.value })}>
          <option value="">Select</option>{products.map(p => <option key={p.id} value={p.id}>{p.productCode} - {p.productName}</option>)}
        </select></SF>
        <SF label="OEB class*"><select value={pf.oeb} onChange={e => setPf({ ...pf, oeb: e.target.value })}>{classes}</select></SF>
        <TF label="Reason*" value={pf.reason} onChange={v => setPf({ ...pf, reason: v })} placeholder="e.g. EHS assessment number" />
        <button className="primary" disabled={!pf.id || !pf.oeb || !pf.reason.trim()}>Save class and sign</button>
      </form>
      <h3>Highest class of a line</h3>
      <form className="form" onSubmit={e => classify(e, `/master/lines/${lf.id}/max-oeb`, lf, 'Set the highest OEB class of the line', () => setLf({ id: '', oeb: '', reason: '' }))}>
        <SF label="Line*"><select value={lf.id} onChange={e => setLf({ ...lf, id: e.target.value })}>
          <option value="">Select</option>{lines.map(l => <option key={l.id} value={l.id}>{l.lineCode} - {l.lineName}</option>)}
        </select></SF>
        <SF label="Approved up to*"><select value={lf.oeb} onChange={e => setLf({ ...lf, oeb: e.target.value })}>{classes}</select></SF>
        <TF label="Reason*" value={lf.reason} onChange={v => setLf({ ...lf, reason: v })} placeholder="e.g. containment test report" />
        <button className="primary" disabled={!lf.id || !lf.oeb || !lf.reason.trim()}>Save line and sign</button>
      </form>
    </>}
  </>;
}
