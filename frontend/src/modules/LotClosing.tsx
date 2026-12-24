import React, { useState } from 'react';
import { Badge, DataTable, ModuleProps, SF, TF, num, when } from '../ui';

type Batch = { id: number; batchNumber: string };
type Closing = { startingQuantity: number; unusedQuantity: number; goodQuantity: number; rejectQuantity: number; variance: number; yieldPercent: number; yieldMin: number; yieldMax: number;
  yieldResult: string; explanation: string | null; status: string; closedBy: string; closedAt: string };
type Lot = { batchId: number; lotSize: number; goodQuantity: number; rejectQuantity: number; packedUnits: number | null; unitsPerShipper: number | null; yieldMin: number; yieldMax: number; blockers: string[]; closing: Closing | null };

/** Shown while typing; the server calculates again and decides. */
function preview(lot: Lot, starting: number, unused: number) {
  const used = starting - unused;
  if (!(used > 0) || unused < 0) return null;
  const percent = (lot.goodQuantity * 100) / used;
  const variance = Number((used - lot.goodQuantity - lot.rejectQuantity).toFixed(3));
  const within = percent >= lot.yieldMin && percent <= lot.yieldMax;
  const reasons: string[] = [];
  if (variance !== 0) reasons.push(`${variance} units are unaccounted for`);
  if (!within) reasons.push('the yield is outside its limits');
  if (lot.packedUnits !== null && lot.unitsPerShipper !== null) {
    const spare = lot.packedUnits - lot.goodQuantity;
    if (spare < 0 || spare >= lot.unitsPerShipper) reasons.push(`the shippers hold ${lot.packedUnits} units but production recorded ${lot.goodQuantity} good`);
  }
  return { percent, variance, within, reasons };
}

export default function LotClosing({ api, notify, batches, onChanged }: ModuleProps & { batches: Batch[]; onChanged: () => void }) {
  const [batchId, setBatchId] = useState('');
  const [lot, setLot] = useState<Lot | null>(null);
  const [f, setF] = useState({ starting: '', unused: '0', explanation: '' });
  const [reason, setReason] = useState('');

  const choose = async (id: string) => {
    setBatchId(id); setLot(null); setReason('');
    if (!id) return;
    try { const r: Lot = await api(`/lot-closings/${id}`); setLot(r); setF({ starting: String(r.lotSize), unused: '0', explanation: '' }); }
    catch (x: any) { notify(x.message, 'error'); }
  };
  const send = async (action: string, body: unknown, done: string) => {
    try { setLot(await api(`/lot-closings/${batchId}/${action}`, { sign: action === 'close' ? 'Close the lot' : 'Reopen the lot', method: 'POST', body: JSON.stringify(body) })); notify(done); setReason(''); onChanged(); }
    catch (x: any) { notify(x.message, 'error'); }
  };

  const closed = lot?.closing?.status === 'CLOSED';
  const p = lot ? preview(lot, Number(f.starting), Number(f.unused)) : null;
  const c = lot?.closing;

  return <>
    <h2>Lot closing</h2>
    <div className="form">
      <SF label="Batch"><select data-testid="lot-batch" value={batchId} onChange={e => choose(e.target.value)}>
        <option value="">Select</option>{batches.map(b => <option key={b.id} value={b.id}>{b.batchNumber}</option>)}
      </select></SF>
    </div>

    {lot && !closed && lot.blockers.length > 0 && <>
      <h3>Finish this first</h3>
      <ul className="blockers">{lot.blockers.map(b => <li key={b}>{b}</li>)}</ul>
    </>}

    {lot && !closed && lot.blockers.length === 0 && <>
      <h3>Quantities in units</h3>
      <form className="form" onSubmit={e => { e.preventDefault(); send('close', { startingQuantity: num(f.starting), unusedQuantity: num(f.unused), explanation: f.explanation.trim() || null }, 'Lot closed and signed'); }}>
        <TF label="Starting (brought to the line)*" testId="lot-starting" type="number" min="0" step="0.001" value={f.starting} onChange={v => setF({ ...f, starting: v })} />
        <TF label="Unused (taken back)*" testId="lot-unused" type="number" min="0" step="0.001" value={f.unused} onChange={v => setF({ ...f, unused: v })} />
        <div className="number-given">Good (production entries)<strong>{lot.goodQuantity}</strong></div>
        <div className="number-given">Reject (production entries)<strong>{lot.rejectQuantity}</strong></div>
        {p && <div className="number-given">Yield (limits {lot.yieldMin}-{lot.yieldMax} %)<strong data-testid="lot-yield">{p.percent.toFixed(2)} % <Badge value={p.within ? 'PASS' : 'FAIL'} /></strong></div>}
        {p && <div className="number-given">Variance<strong>{p.variance}</strong></div>}
        {p && p.reasons.length > 0 && <div style={{ gridColumn: '1 / -1' }}>
          <p>Explain why {p.reasons.join(', and ')}.</p>
          <TF label="Explanation*" testId="lot-explanation" value={f.explanation} onChange={v => setF({ ...f, explanation: v })} />
        </div>}
        <button data-testid="lot-close" className="primary" disabled={!p || (p.reasons.length > 0 && !f.explanation.trim())}>Close lot and sign</button>
      </form>
    </>}

    {c && <>
      <h3>{closed ? 'This lot is closed' : 'Last closing, before the lot was reopened'}</h3>
      <DataTable head={['Starting', 'Unused', 'Good', 'Reject', 'Variance', 'Yield %', 'Limits', 'Result', 'Status', 'Closed by', 'Time']}
        rows={[[c.startingQuantity, c.unusedQuantity, c.goodQuantity, c.rejectQuantity, c.variance, c.yieldPercent, `${c.yieldMin}-${c.yieldMax}`, <Badge value={c.yieldResult} />, <Badge value={c.status} />, c.closedBy, when(c.closedAt)]]} />
      {c.explanation && <p>Explanation: {c.explanation}</p>}
      {closed && c.yieldResult === 'FAIL' && <p>The yield is outside its limits: record a deviation for this batch before release.</p>}
      {closed && c.variance !== 0 && <p>Units are unaccounted for: the batch cannot be released until QA reopens the lot and the quantities agree.</p>}
    </>}

    {closed && <details><summary>Reopen the lot (QA)</summary>
      <form className="form" onSubmit={e => { e.preventDefault(); send('reopen', { reason: reason.trim() }, 'Lot reopened and signed'); }}>
        <TF label="Reason*" value={reason} onChange={setReason} />
        <button className="primary" disabled={!reason.trim()}>Reopen and sign</button>
      </form>
    </details>}
  </>;
}
