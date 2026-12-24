import React, { useState } from 'react';
import { createPortal } from 'react-dom';
import { code128 } from '../code128';
import { Badge, DataTable, ModuleProps, SF, TF, num, when } from '../ui';

type Batch = { id: number; batchNumber: string };
type Pallet = { id: number; palletNumber: number; firstShipper: number; lastShipper: number; voided: number; shippers: number; units: number; labelled: boolean; createdBy: string; createdAt: string };
type Print = { id: number; type: string; firstNumber: number; lastNumber: number; unitsEach: number; copies: number; reprint: boolean; reason: string | null; printedBy: string; printedAt: string };
type State = { batchId: number; unitsPerShipper: number | null; nextShipperLabel: number; lastPlannedShipper: number; nextPalletFirst: number; lastPackedShipper: number; goodShippers: number; palletisedShippers: number; pallets: Pallet[]; prints: Print[] };
type Label = { type: 'SHIPPER' | 'PALLET'; code: string; number: number; of: number | null; firstShipper: number | null; lastShipper: number | null; shippers: number | null; units: number;
  batchNumber: string; productCode: string; productName: string; strength: string | null; manufacturingDate: string | null; expiryDate: string | null };
type Job = { labels: Label[]; copies: number; state: State };
type Scan = { type: string; number: number; batchNumber: string; productName: string; batchStatus: string; packed: boolean; palletNumber: number | null; timesPrinted: number; lastPrintedAt: string };

const LABELS_PER_PAGE = { roll: 1, letter: 2 };
type Paper = keyof typeof LABELS_PER_PAGE;

function Barcode({ text }: { text: string }) {
  const { bars, width } = code128(text);
  return <svg className="label__bars" viewBox={`0 0 ${width} 40`} preserveAspectRatio="none" shapeRendering="crispEdges" role="img" aria-label={`Barcode ${text}`}>
    {bars.map(([x, w]) => <rect key={x} x={x} y="0" width={w} height="40" />)}
  </svg>;
}

/** 4 x 6 inches. */
function LabelCard({ l }: { l: Label }) {
  const pallet = l.type === 'PALLET';
  return <div className="label">
    <div className="label__product"><strong>{l.productName}</strong><span>{[l.strength, l.productCode].filter(Boolean).join(' · ')}</span></div>
    <div className="label__number"><span>{pallet ? 'PALLET' : 'SHIPPER'}</span><strong>{l.number}</strong>{l.of !== null && l.number <= l.of && <span>of {l.of} planned</span>}</div>
    <dl>
      <div><dt>Batch</dt><dd>{l.batchNumber}</dd></div>
      <div><dt>Quantity</dt><dd>{l.units.toLocaleString('en-US')} units</dd></div>
      {pallet && <div><dt>Shippers</dt><dd>{l.shippers} (no. {l.firstShipper} to {l.lastShipper})</dd></div>}
      <div><dt>Manufactured</dt><dd>{l.manufacturingDate ?? 'not set'}</dd></div>
      <div><dt>Expires</dt><dd>{l.expiryDate ?? 'not set'}</dd></div>
    </dl>
    <Barcode text={l.code} />
    <div className="label__code">{l.code}</div>
  </div>;
}

/** The pages for the printer: outside the app, invisible on screen, and the only thing on paper. */
function PrintSheet({ job, paper }: { job: Job; paper: Paper }) {
  const all = job.labels.flatMap(l => Array.from({ length: job.copies }, () => l));
  const size = LABELS_PER_PAGE[paper];
  const pages = Array.from({ length: Math.ceil(all.length / size) }, (_, i) => all.slice(i * size, (i + 1) * size));
  return createPortal(<div className={`label-sheet label-sheet--${paper}`}>
    <style>{`@page { size: ${paper === 'roll' ? '4in 6in' : 'letter portrait'}; margin: 0; }`}</style>
    {pages.map((page, i) => <div className="label-page" key={i}>{page.map((l, j) => <LabelCard key={j} l={l} />)}</div>)}
  </div>, document.body);
}

export default function Labels({ api, notify, batches }: ModuleProps & { batches: Batch[] }) {
  const [batchId, setBatchId] = useState('');
  const [s, setS] = useState<State | null>(null);
  const [job, setJob] = useState<Job | null>(null);
  const [paper, setPaper] = useState<Paper>('roll');
  const [f, setF] = useState({ first: '', last: '', units: '', copies: '1', reason: '' });
  const [pf, setPf] = useState({ last: '', voided: '0' });
  const [fix, setFix] = useState({ last: '', voided: '0', reason: '' });
  const [reprint, setReprint] = useState<{ pallet: Pallet; reason: string } | null>(null);
  const [code, setCode] = useState('');
  const [scan, setScan] = useState<Scan | null>(null);

  const show = (next: State) => {
    setS(next); setReprint(null);
    setF({ first: String(next.nextShipperLabel ?? ''), last: '', units: '', copies: '1', reason: '' });
    setPf({ last: '', voided: '0' }); setFix({ last: '', voided: '0', reason: '' });
  };
  const choose = async (id: string) => {
    setBatchId(id); setS(null); setJob(null);
    if (!id) return;
    try { show(await api(`/labels/${id}`)); } catch (x: any) { notify(x.message, 'error'); }
  };
  const make = async (path: string, body: unknown) => {
    try {
      const j: Job = await api(path, { method: 'POST', body: JSON.stringify(body) });
      setJob(j); show(j.state); notify(`${j.labels.length * j.copies} ${j.labels.length * j.copies === 1 ? 'label' : 'labels'} ready: check the preview, then print`);
    } catch (x: any) { notify(x.message, 'error'); }
  };
  const pallet = async (path: string, body: unknown, done: string) => {
    try { show(await api(path, { method: 'POST', body: JSON.stringify(body) })); notify(done); } catch (x: any) { notify(x.message, 'error'); }
  };
  const check = async (e: React.FormEvent) => {
    e.preventDefault(); setScan(null);
    try { setScan(await api(`/labels/scan/${encodeURIComponent(code.trim())}`)); setCode(''); notify(''); } catch (x: any) { notify(x.message, 'error'); }
  };

  const first = Number(f.first), last = Number(f.last || f.first);
  const already = s?.prints.some(p => p.type === 'SHIPPER' && p.firstNumber <= last && first <= p.lastNumber) ?? false;
  const over = s !== null && last > s.lastPlannedShipper;
  const newest = s?.pallets[s.pallets.length - 1];
  const waiting = s?.unitsPerShipper ? s.lastPackedShipper - s.nextPalletFirst + 1 : 0;

  return <>
    <h2>Labels</h2>
    <div className="form">
      <SF label="Batch"><select data-testid="lb-batch" value={batchId} onChange={e => choose(e.target.value)}>
        <option value="">Select</option>{batches.map(b => <option key={b.id} value={b.id}>{b.batchNumber}</option>)}
      </select></SF>
    </div>

    {s && s.unitsPerShipper === null && <p className="empty">This batch has no packing plan. Save it in Shipper Tracking first.</p>}

    {job && <section>
      <h3>Preview: {job.labels.length === 1 ? 'label' : `first of ${job.labels.length} labels`}{job.copies > 1 && `, ${job.copies} copies each`}</h3>
      <div className="label-preview" data-testid="lb-preview"><LabelCard l={job.labels[0]} /></div>
      <div className="form">
        <SF label="Paper"><select value={paper} onChange={e => setPaper(e.target.value as Paper)}>
          <option value="roll">Label printer, 4 x 6 in</option><option value="letter">Letter paper, 2 labels per page</option>
        </select></SF>
        <button className="primary" onClick={() => window.print()}>Print</button>
        <button className="secondary" onClick={() => setJob(null)}>Close preview</button>
      </div>
      <PrintSheet job={job} paper={paper} />
    </section>}

    {s?.unitsPerShipper && <>
      <h3>Shipper labels</h3>
      <form className="form" onSubmit={e => { e.preventDefault(); make(`/labels/${batchId}/shippers`, { first, last, units: num(f.units), copies: num(f.copies), reason: f.reason.trim() || null }); }}>
        <TF label="From shipper number*" type="number" min="1" value={f.first} onChange={v => setF({ ...f, first: v })} />
        <TF label={`To shipper number* (planned: ${s.lastPlannedShipper})`} testId="lb-last" type="number" min="1" value={f.last} onChange={v => setF({ ...f, last: v })} />
        <TF label="Copies of each" type="number" min="1" value={f.copies} onChange={v => setF({ ...f, copies: v })} />
        {f.last !== '' && first === last && <TF label={`Units, if not the full ${s.unitsPerShipper}`} type="number" min="1" value={f.units} onChange={v => setF({ ...f, units: v })} />}
        {(already || over) && <TF label={already ? 'Reason* (labels with these numbers exist)' : 'Reason* (more than planned)'} value={f.reason} onChange={v => setF({ ...f, reason: v })} />}
        <button data-testid="lb-make" className="primary" disabled={!f.last || ((already || over) && !f.reason.trim())}>{last >= first && f.last ? `Make ${last - first + 1} shipper ${last === first ? 'label' : 'labels'}` : 'Make shipper labels'}</button>
      </form>

      <h3>Pallets: {s.palletisedShippers} of {s.goodShippers} good shippers</h3>
      <DataTable head={['Pallet', 'Shippers from', 'to', 'Voided', 'Shippers', 'Units', 'Made by', 'Label']} empty="No pallets yet."
        rows={s.pallets.map(p => [p.palletNumber, p.firstShipper, p.lastShipper, p.voided, p.shippers, p.units.toLocaleString('en-US'), p.createdBy,
          <button className="chip-btn" onClick={() => p.labelled ? setReprint({ pallet: p, reason: '' }) : make(`/labels/pallets/${p.id}/print`, { copies: 1 })}>{p.labelled ? 'Reprint label' : 'Make label'}</button>])} />
      {reprint && <form className="form" onSubmit={e => { e.preventDefault(); make(`/labels/pallets/${reprint.pallet.id}/print`, { copies: 1, reason: reprint.reason.trim() }); }}>
        <TF label={`Why does pallet ${reprint.pallet.palletNumber} need a new label?*`} value={reprint.reason} onChange={v => setReprint({ ...reprint, reason: v })} />
        <button className="primary" disabled={!reprint.reason.trim()}>Make a new label</button>
      </form>}

      {waiting > 0 ? <form className="form" onSubmit={e => { e.preventDefault(); pallet(`/labels/${batchId}/pallets`, { lastShipper: num(pf.last), voided: num(pf.voided) }, 'Pallet saved: make its label in the list'); }}>
        <div className="number-given">First shipper on pallet {s.pallets.length + 1}<strong>{s.nextPalletFirst}</strong></div>
        <TF label={`Last shipper on the pallet* (packed up to ${s.lastPackedShipper})`} type="number" min={String(s.nextPalletFirst)} value={pf.last} onChange={v => setPf({ ...pf, last: v })} />
        <TF label="Voided shippers in between" type="number" min="0" value={pf.voided} onChange={v => setPf({ ...pf, voided: v })} />
        <button className="primary" disabled={!pf.last}>Save pallet {s.pallets.length + 1}</button>
      </form> : <p>Every packed shipper is on a pallet. Log more in Shipper Tracking to start the next one.</p>}
      {newest && <details><summary>Correct pallet {newest.palletNumber}</summary>
        <form className="form" onSubmit={e => { e.preventDefault(); pallet(`/labels/pallets/${newest.id}/correction`, { lastShipper: num(fix.last), voided: num(fix.voided), reason: fix.reason.trim() }, newest.labelled ? 'Pallet corrected: its old label is wrong now, make a new one' : 'Pallet corrected'); }}>
          <TF label="Last shipper*" type="number" min={String(newest.firstShipper)} value={fix.last} onChange={v => setFix({ ...fix, last: v })} />
          <TF label="Voided" type="number" min="0" value={fix.voided} onChange={v => setFix({ ...fix, voided: v })} />
          <TF label="Reason*" value={fix.reason} onChange={v => setFix({ ...fix, reason: v })} />
          <button className="primary" disabled={!fix.last || !fix.reason.trim()}>Correct pallet</button>
        </form>
      </details>}
    </>}

    <h3>Check a label</h3>
    <form className="form" onSubmit={check}>
      <TF label="Scan the barcode or type the code below it" testId="lb-scan" value={code} onChange={setCode} placeholder="S12-000018" />
      <button data-testid="lb-check" className="secondary" disabled={!code.trim()}>Check</button>
    </form>
    {scan && <div className="scan-result" data-testid="lb-scan-result">
      <strong>{scan.type === 'PALLET' ? 'Pallet' : 'Shipper'} {scan.number} of batch {scan.batchNumber}</strong> <Badge value={scan.batchStatus} />
      <p>{scan.productName}. {scan.type === 'SHIPPER' && (scan.packed ? 'Packed' : 'Not logged as packed yet')}{scan.type === 'SHIPPER' && (scan.palletNumber ? `, on pallet ${scan.palletNumber}. ` : ', on no pallet. ')}
        Label made {scan.timesPrinted === 1 ? 'once' : `${scan.timesPrinted} times`}, last on {when(scan.lastPrintedAt)}.</p>
    </div>}

    {s && s.prints.length > 0 && <>
      <h3>Label record</h3>
      <DataTable head={['Time', 'Label', 'From', 'To', 'Copies', 'Units each', 'Kind', 'Reason', 'Made by']}
        rows={[...s.prints].reverse().map(p => [when(p.printedAt), p.type, p.firstNumber, p.lastNumber, p.copies, p.unitsEach, p.reprint ? 'Reprint' : 'First', p.reason, p.printedBy])} />
    </>}
  </>;
}
