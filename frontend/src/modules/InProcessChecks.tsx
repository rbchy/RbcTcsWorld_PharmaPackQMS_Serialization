import React, { useEffect, useState } from 'react';
import { Badge, DataTable, ModuleProps, SF, TF, num, when } from '../ui';

type Due = { runId: number; batchNumber: string; lineCode: string; dueAt: string; overdue: boolean; lastResult: string | null };
type Row = { id: number; runId: number; batchNumber: string; lineCode: string; sealOk: boolean; printOk: boolean; expectedCount: number; actualCount: number; result: string; minutesLate: number;
  remarks: string | null; checkedBy: string; checkedAt: string };

const BLANK = { seal: '', print: '', counted: '', remarks: '' };

/** Seal, print and count of a running line, every hour. */
export default function InProcessChecks({ api, notify, canRecord }: ModuleProps & { canRecord: boolean }) {
  const [due, setDue] = useState<Due[]>([]);
  const [rows, setRows] = useState<Row[]>([]);
  const [runId, setRunId] = useState('');
  const [expected, setExpected] = useState('');
  const [f, setF] = useState(BLANK);

  const load = () => Promise.all([api('/in-process-checks/due'), api('/in-process-checks')])
    .then(([d, r]) => { setDue(d); setRows(r); }).catch(e => notify(e.message, 'error'));
  // An open screen on the line keeps showing when the next check is due.
  useEffect(() => { load(); const t = setInterval(load, 60000); return () => clearInterval(t); }, []);

  const save = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!runId || !f.seal || !f.print || !expected || !f.counted) { notify('Choose the running line and answer seal, print and count.', 'error'); return; }
    try {
      const c = await api('/in-process-checks', { method: 'POST', body: JSON.stringify({ runId: num(runId), sealOk: f.seal === 'ok', printOk: f.print === 'ok', expectedCount: num(expected), actualCount: num(f.counted), remarks: f.remarks || null }) });
      setF(BLANK); await load();
      if (c.result === 'PASS') notify('Check passed and saved');
      else notify('Check failed: stop the line, hold the packs since the last good check and call QA. Entries wait for a passed check.', 'error');
    } catch (x: any) { notify(x.message, 'error'); }
  };
  const answer = (key: 'seal' | 'print') => <select value={f[key]} onChange={e => setF({ ...f, [key]: e.target.value })}>
    <option value="">Select</option><option value="ok">Good</option><option value="bad">Not good</option>
  </select>;

  return <>
    <h2>Running lines</h2>
    <DataTable testId="ipc-due" empty="No line is running." head={['Line', 'Batch', 'Next check due', 'Last result', 'State']}
      rows={due.map(d => [d.lineCode, d.batchNumber, when(d.dueAt), d.lastResult ? <Badge value={d.lastResult} /> : 'Not checked yet', <Badge value={d.overdue ? 'OVERDUE' : 'IN_TIME'} />])} />

    <h2>Hourly check</h2>
    {!canRecord ? <p className="empty">Your role can read the checks, not record them.</p> : <form className="form" onSubmit={save}>
      <SF label="Running line*"><select value={runId} onChange={e => setRunId(e.target.value)}>
        <option value="">Select</option>{due.map(d => <option key={d.runId} value={d.runId}>{d.lineCode}, batch {d.batchNumber}</option>)}
      </select></SF>
      <SF label="Seal*">{answer('seal')}</SF>
      <SF label="Print*">{answer('print')}</SF>
      <TF label="Expected count*" type="number" min="1" value={expected} onChange={setExpected} placeholder="e.g. cartons per shipper" />
      <TF label="Counted*" type="number" min="0" value={f.counted} onChange={v => setF({ ...f, counted: v })} />
      <TF label="Remarks (needed when failed or late)" value={f.remarks} onChange={v => setF({ ...f, remarks: v })} />
      <button className="primary">Save check</button>
    </form>}

    <h2>Latest checks</h2>
    <DataTable testId="ipc-table" head={['Time', 'Line', 'Batch', 'Seal', 'Print', 'Count', 'Result', 'Late', 'Remarks', 'Checked by']}
      rows={rows.map(r => [when(r.checkedAt), r.lineCode, r.batchNumber, r.sealOk ? 'Good' : 'Not good', r.printOk ? 'Good' : 'Not good', `${r.actualCount} of ${r.expectedCount}`, <Badge value={r.result} />,
        r.minutesLate ? `${r.minutesLate} min` : '', r.remarks, r.checkedBy])} />
  </>;
}
