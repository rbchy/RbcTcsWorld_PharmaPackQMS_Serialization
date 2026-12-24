import React, { useEffect, useState } from 'react';
import { Badge, DataTable, ModuleProps, SF, TF, num, when } from '../ui';

type Run = { id: number; batchNumber: string | null; lineCode: string | null; status: string };
type Shift = { id: number; shiftName: string };
type Handover = { id: number; runId: number; batchNumber: string; lineCode: string; fromShift: string; toShift: string; quantityProduced: number; quantityGood: number; quantityReject: number; lastShipperNumber: number | null;
  equipmentCondition: string; openIssues: string; instructions: string | null; status: string; handedOverBy: string; handedOverAt: string; acceptedBy: string | null; acceptedAt: string | null };

const EMPTY = { runId: '', fromShiftId: '', toShiftId: '', equipmentCondition: 'RUNNING', openIssues: '', instructions: '' };

export default function ShiftHandover({ api, notify, runs: known }: ModuleProps & { runs: Run[] }) {
  const [runs, setRuns] = useState<Run[]>(known);
  const [shifts, setShifts] = useState<Shift[]>([]);
  const [rows, setRows] = useState<Handover[]>([]);
  const [f, setF] = useState(EMPTY);
  const [remarks, setRemarks] = useState<Record<number, string>>({});

  const load = () => Promise.all([api('/production/runs'), api('/workforce/shifts'), api('/shift-handovers')])
    .then(([r, s, h]) => { setRuns(r); setShifts(s); setRows(h); }).catch(e => notify(e.message, 'error'));
  useEffect(() => { load(); }, []);

  const pending = rows.filter(r => r.status === 'PENDING');
  const waiting = new Set(pending.map(p => p.runId));
  const running = runs.filter(r => r.status === 'IN_PROGRESS' && !waiting.has(r.id));
  const shiftOptions = <><option value="">Select</option>{shifts.map(s => <option key={s.id} value={s.id}>{s.shiftName}</option>)}</>;

  const handOver = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!f.runId || !f.fromShiftId || !f.toShiftId || !f.openIssues.trim()) { notify('Choose the run and both shifts, and describe the open issues (write None if there are none).', 'error'); return; }
    try {
      await api('/shift-handovers', { sign: 'Hand the shift over', method: 'POST', body: JSON.stringify({ ...f, runId: num(f.runId), fromShiftId: num(f.fromShiftId), toShiftId: num(f.toShiftId), instructions: f.instructions || null }) });
      setF(EMPTY); await load(); notify('Handover signed, waiting for the next shift');
    } catch (x: any) { notify(x.message, 'error'); }
  };
  const accept = async (id: number) => {
    try {
      await api(`/shift-handovers/${id}/accept`, { sign: 'Accept the shift handover', method: 'POST', body: JSON.stringify({ remarks: remarks[id]?.trim() || null }) });
      setRemarks({}); await load(); notify('Handover accepted and signed');
    } catch (x: any) { notify(x.message, 'error'); }
  };

  return <>
    {pending.length > 0 && <>
      <h2>Waiting for the next shift</h2>
      {pending.map(p => <div className="form handover" key={p.id}>
        <strong>{p.batchNumber} on {p.lineCode}: {p.fromShift} to {p.toShift}</strong>
        <div>Produced {p.quantityProduced}, good {p.quantityGood}, reject {p.quantityReject}. Equipment <Badge value={p.equipmentCondition} /></div>
        {p.lastShipperNumber !== null && <div>Last shipper number {p.lastShipperNumber}, your shift starts at {p.lastShipperNumber + 1}</div>}
        <div>Open issues: {p.openIssues}</div>
        {p.instructions && <div>Instructions: {p.instructions}</div>}
        <div>Handed over by {p.handedOverBy} at {when(p.handedOverAt)}</div>
        <TF label="Acceptance remarks" value={remarks[p.id] ?? ''} onChange={v => setRemarks({ ...remarks, [p.id]: v })} />
        <button data-testid="sh-accept" className="primary" onClick={() => accept(p.id)}>Accept and sign</button>
      </div>)}
    </>}

    <h2>Hand over a running batch</h2>
    {!running.length ? <p className="empty">No production run can be handed over now.</p> : <form className="form" onSubmit={handOver}>
      <SF label="Running batch*"><select data-testid="sh-run" value={f.runId} onChange={e => setF({ ...f, runId: e.target.value })}>
        <option value="">Select</option>{running.map(r => <option key={r.id} value={r.id}>{r.batchNumber} on {r.lineCode}</option>)}
      </select></SF>
      <SF label="Equipment condition*"><select value={f.equipmentCondition} onChange={e => setF({ ...f, equipmentCondition: e.target.value })}>
        <option value="RUNNING">Running</option><option value="STOPPED">Stopped</option><option value="NEEDS_ATTENTION">Needs attention</option>
      </select></SF>
      <SF label="From shift*"><select data-testid="sh-from" value={f.fromShiftId} onChange={e => setF({ ...f, fromShiftId: e.target.value })}>{shiftOptions}</select></SF>
      <SF label="To shift*"><select data-testid="sh-to" value={f.toShiftId} onChange={e => setF({ ...f, toShiftId: e.target.value })}>{shiftOptions}</select></SF>
      <TF label="Open issues*" testId="sh-issues" value={f.openIssues} onChange={v => setF({ ...f, openIssues: v })} placeholder="Write None if there are none" />
      <TF label="Instructions for the next shift" value={f.instructions} onChange={v => setF({ ...f, instructions: v })} />
      <button data-testid="sh-submit" className="primary">Hand over and sign</button>
    </form>}
    <p>The quantities of your shift are added up from the production entries.</p>

    <h2>Latest handovers</h2>
    <DataTable head={['Time', 'Batch', 'Line', 'From', 'To', 'Good', 'Reject', 'Open issues', 'Accepted by', 'Status']}
      rows={rows.map(r => [when(r.handedOverAt), r.batchNumber, r.lineCode, r.fromShift, r.toShift, r.quantityGood, r.quantityReject, r.openIssues, r.acceptedBy, <Badge value={r.status} />])} />
  </>;
}
