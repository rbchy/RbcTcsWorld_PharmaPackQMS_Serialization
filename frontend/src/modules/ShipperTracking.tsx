import React, { useEffect, useState } from 'react';
import { DataTable, ModuleProps, SF, TF, num } from '../ui';

type Batch = { id: number; batchNumber: string };
type Run = { id: number; batchId: number; lineCode: string | null; status: string };
type Shift = { id: number; shiftName: string };
type Period = { runId: number; lineCode: string; shift: string; workDate: string; firstNumber: number | null; lastNumber: number | null; voided: number; good: number; standard: number; efficiencyPercent: number | null };
type Log = Period & { id: number; checkpointHour: number; hoursWorked: number; recordedBy: string; remarks: string | null };
type Tracking = { batchId: number; plan: { unitsPerCarton: number; cartonsPerShipper: number; firstShipperNumber: number; standardPerHour: number } | null; nextNumber: number | null;
  plannedShippers: number; goodShippers: number; voided: number; cartonsPacked: number; unitsPacked: number; shifts: Period[]; logs: Log[] };

const today = () => new Date().toLocaleDateString('en-CA'); // yyyy-mm-dd in local time
const EMPTY_LOG = { hour: '2', hoursWorked: '', last: '', voided: '0', remarks: '' };
const percent = (v: number | null) => (v === null ? '' : `${v}%`);

export default function ShipperTracking({ api, notify, batches }: ModuleProps & { batches: Batch[] }) {
  const [runs, setRuns] = useState<Run[]>([]);
  const [shifts, setShifts] = useState<Shift[]>([]);
  const [batchId, setBatchId] = useState('');
  const [t, setT] = useState<Tracking | null>(null);
  const [plan, setPlan] = useState({ unitsPerCarton: '', cartonsPerShipper: '', firstShipperNumber: '1', standardPerHour: '' });
  const [runId, setRunId] = useState('');
  const [shiftId, setShiftId] = useState('');
  const [workDate, setWorkDate] = useState(today());
  const [f, setF] = useState(EMPTY_LOG);
  const [fix, setFix] = useState({ last: '', voided: '0', reason: '' });

  useEffect(() => {
    Promise.all([api('/production/runs'), api('/workforce/shifts')]).then(([r, s]) => { setRuns(r); setShifts(s); }).catch(e => notify(e.message, 'error'));
  }, []);

  const running = runs.filter(r => String(r.batchId) === batchId && r.status === 'IN_PROGRESS');
  const run = running.find(r => String(r.id) === runId) ?? running[0];

  const choose = async (id: string) => {
    setBatchId(id); setT(null); setRunId(''); setF(EMPTY_LOG);
    if (!id) return;
    try { setT(await api(`/shipper-tracking/${id}`)); } catch (x: any) { notify(x.message, 'error'); }
  };
  const send = async (path: string, method: string, body: unknown, done: (r: Tracking) => string) => {
    try { const r: Tracking = await api(path, { method, body: JSON.stringify(body) }); setT(r); notify(done(r)); return true; }
    catch (x: any) { notify(x.message, 'error'); return false; }
  };

  const savePlan = (e: React.FormEvent) => {
    e.preventDefault();
    send(`/shipper-tracking/${batchId}/plan`, 'PUT', { unitsPerCarton: num(plan.unitsPerCarton), cartonsPerShipper: num(plan.cartonsPerShipper),
      firstShipperNumber: num(plan.firstShipperNumber), standardPerHour: num(plan.standardPerHour) }, r => `Packing plan saved: ${r.plannedShippers} shippers for this lot`);
  };
  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!shiftId || f.last === '') { notify('Choose the shift and enter the last shipper number.', 'error'); return; }
    const ok = await send('/shipper-tracking/logs', 'POST', { runId: run.id, shiftId: num(shiftId), workDate, checkpointHour: num(f.hour), hoursWorked: num(f.hoursWorked),
      lastNumber: num(f.last), voided: num(f.voided), remarks: f.remarks.trim() || null }, r => `Logged. The next shipper is number ${r.nextNumber}`);
    if (ok) setF({ ...EMPTY_LOG, hour: String(Math.min(Number(f.hour) + 2, 12)) });
  };
  const newest = t?.logs[t.logs.length - 1];
  const correct = async (e: React.FormEvent) => {
    e.preventDefault();
    if (await send(`/shipper-tracking/logs/${newest!.id}/correction`, 'POST', { lastNumber: num(fix.last), voided: num(fix.voided), reason: fix.reason.trim() },
      r => `Corrected. The next shipper is number ${r.nextNumber}`)) setFix({ last: '', voided: '0', reason: '' });
  };

  const count = t?.nextNumber != null && f.last !== '' ? Number(f.last) - t.nextNumber + 1 : null;

  return <>
    <h2>Shipper tracking</h2>
    <div className="form">
      <SF label="Batch"><select data-testid="sp-batch" value={batchId} onChange={e => choose(e.target.value)}>
        <option value="">Select</option>{batches.map(b => <option key={b.id} value={b.id}>{b.batchNumber}</option>)}
      </select></SF>
    </div>

    {t && t.logs.length === 0 && <>
      <h3>{t.plan ? 'Change the packing plan' : 'Packing plan'}</h3>
      {t.plan && <p>{t.plan.unitsPerCarton} units per carton, {t.plan.cartonsPerShipper} cartons per shipper, {t.plan.standardPerHour} shippers per hour. It can change until the first shipper is logged.</p>}
      <form className="form" onSubmit={savePlan}>
        <TF label="Units per carton*" type="number" min="1" value={plan.unitsPerCarton} onChange={v => setPlan({ ...plan, unitsPerCarton: v })} />
        <TF label="Cartons per shipper* (all bundles)" type="number" min="1" value={plan.cartonsPerShipper} onChange={v => setPlan({ ...plan, cartonsPerShipper: v })} />
        <TF label="First shipper number*" type="number" min="1" value={plan.firstShipperNumber} onChange={v => setPlan({ ...plan, firstShipperNumber: v })} />
        <TF label="Standard (shippers per hour)*" type="number" min="0.01" step="0.01" value={plan.standardPerHour} onChange={v => setPlan({ ...plan, standardPerHour: v })} />
        <button className="primary">Save packing plan</button>
      </form>
    </>}

    {t?.plan && <>
      <h3>{t.goodShippers} of {t.plannedShippers} shippers packed</h3>
      <div className="progress"><div style={{ width: `${Math.min(100, (t.goodShippers / t.plannedShippers) * 100)}%` }} /></div>
      <p>{t.cartonsPacked} cartons, {t.unitsPacked} units. {t.voided} voided.</p>

      <h3>Log a checkpoint</h3>
      {!run ? <p className="empty">Start a production run for this batch to log shippers.</p> : <form className="form" onSubmit={submit}>
        {running.length > 1 && <SF label="Run*"><select value={run.id} onChange={e => setRunId(e.target.value)}>{running.map(r => <option key={r.id} value={r.id}>#{r.id} on {r.lineCode}</option>)}</select></SF>}
        <SF label="Shift*"><select data-testid="sp-shift" value={shiftId} onChange={e => setShiftId(e.target.value)}>
          <option value="">Select</option>{shifts.map(s => <option key={s.id} value={s.id}>{s.shiftName}</option>)}
        </select></SF>
        <TF label="Shift date* (day it started)" type="date" value={workDate} onChange={setWorkDate} />
        <SF label="Checkpoint*"><select data-testid="sp-hour" value={f.hour} onChange={e => setF({ ...f, hour: e.target.value })}>
          {[2, 4, 6, 8, 10, 12].map(h => <option key={h} value={h}>{`Hour ${h}${h > 8 ? ' (overtime)' : ''}`}</option>)}
        </select></SF>
        <TF label="Hours run (if shorter)" type="number" min="0.25" step="0.25" value={f.hoursWorked} onChange={v => setF({ ...f, hoursWorked: v })} />
        <div className="number-given">First shipper number<strong data-testid="sp-first">{t.nextNumber}</strong></div>
        <TF label="Last shipper number*" testId="sp-last" type="number" min="0" value={f.last} onChange={v => setF({ ...f, last: v })} />
        <TF label="Voided" type="number" min="0" value={f.voided} onChange={v => setF({ ...f, voided: v })} />
        <TF label="Remarks" value={f.remarks} onChange={v => setF({ ...f, remarks: v })} />
        <button data-testid="sp-submit" className="primary">{count !== null && count >= 0 ? `Log ${count} shippers (${count * t.plan.cartonsPerShipper} cartons)` : 'Log shippers'}</button>
      </form>}

      <h3>By shift</h3>
      <DataTable head={['Date', 'Shift', 'Line', 'First no.', 'Last no.', 'Voided', 'Good', 'Standard', '%']} empty="No shippers logged yet."
        rows={t.shifts.map(s => [s.workDate, s.shift, s.lineCode, s.firstNumber, s.lastNumber, s.voided, s.good, s.standard, percent(s.efficiencyPercent)])} />

      {newest && <>
        <h3>By checkpoint</h3>
        <DataTable head={['Date', 'Shift', 'Hour', 'First no.', 'Last no.', 'Voided', 'Good', 'Standard', '%', 'Recorded by', 'Remarks']}
          rows={t.logs.map(l => [l.workDate, l.shift, l.checkpointHour, l.firstNumber, l.lastNumber, l.voided, l.good, l.standard, percent(l.efficiencyPercent), l.recordedBy, l.remarks])} />
        {run && <details><summary>Correct the newest entry</summary>
          <form className="form" onSubmit={correct}>
            <TF label="Last shipper number*" type="number" min="0" value={fix.last} onChange={v => setFix({ ...fix, last: v })} />
            <TF label="Voided" type="number" min="0" value={fix.voided} onChange={v => setFix({ ...fix, voided: v })} />
            <TF label="Reason*" value={fix.reason} onChange={v => setFix({ ...fix, reason: v })} />
            <button className="primary">Correct entry</button>
          </form>
        </details>}
      </>}
    </>}
  </>;
}
