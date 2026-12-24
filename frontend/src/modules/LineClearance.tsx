import React, { useEffect, useState } from 'react';
import { Badge, DataTable, ModuleProps, SF, TF, num, when } from '../ui';

type Batch = { id: number; batchNumber: string; batchStatus: string };
type Line = { id: number; lineCode: string; lineName: string };
type Item = { code: string; description: string };
type Result = 'PASS' | 'FAIL' | 'NA';
type Answer = { result?: Result; evidence: string; remarks: string };
type Clearance = { id: number; batchNumber: string; lineCode: string; status: string; performedBy: string | null; performedAt: string; decidedBy: string | null; decidedAt: string | null;
  comments: string | null; checks: { code: string; description: string; result: Result; evidence: string | null; remarks: string | null }[] };

const BLANK: Answer = { evidence: '', remarks: '' };
const CLOSED_BATCH = ['PACKAGING_COMPLETED', 'QA_REVIEW', 'RELEASED', 'REJECTED', 'HOLD'];
const LABEL: Record<Result, string> = { PASS: 'Pass', FAIL: 'Fail', NA: 'N/A' };

export default function LineClearance({ api, notify, batches, lines }: ModuleProps & { batches: Batch[]; lines: Line[] }) {
  const [items, setItems] = useState<Item[]>([]);
  const [rows, setRows] = useState<Clearance[]>([]);
  const [batchId, setBatchId] = useState('');
  const [lineId, setLineId] = useState('');
  const [comments, setComments] = useState('');
  const [answers, setAnswers] = useState<Record<string, Answer>>({});
  const [reason, setReason] = useState('');
  const [pendingId, setPendingId] = useState('');

  const load = () => Promise.all([api('/line-clearances/checklist'), api('/line-clearances')])
    .then(([i, r]) => { setItems(i); setRows(r); }).catch(e => notify(e.message, 'error'));
  useEffect(() => { load(); }, []);

  const answer = (code: string) => answers[code] ?? BLANK;
  const change = (code: string, part: Partial<Answer>) => setAnswers({ ...answers, [code]: { ...answer(code), ...part } });
  const open = items.filter(i => !answer(i.code).result).length;

  const submit = async () => {
    if (!batchId || !lineId) { notify('Choose the batch and the line first.', 'error'); return; }
    if (open) { notify(`${open} checklist item(s) are not answered yet.`, 'error'); return; }
    try {
      const saved = await api('/line-clearances', { method: 'POST', body: JSON.stringify({
        batchId: num(batchId), lineId: num(lineId), comments: comments || null,
        checks: items.map(i => ({ code: i.code, result: answer(i.code).result, evidence: answer(i.code).evidence || null, remarks: answer(i.code).remarks || null })),
      }) });
      setAnswers({}); setComments(''); setPendingId(''); await load();
      if (saved.status === 'FAILED') notify('Line clearance failed: correct the line and clear it again.', 'error');
      else notify('Line clearance recorded, waiting for QA');
    } catch (x: any) { notify(x.message, 'error'); }
  };

  const pending = rows.filter(r => r.status === 'PENDING');
  const current = pending.find(p => String(p.id) === pendingId) ?? pending[0];
  const decide = async (decision: 'APPROVE' | 'REJECT') => {
    try {
      await api(`/line-clearances/${current.id}/decision`, { sign: decision === 'APPROVE' ? 'Approve the line clearance' : 'Reject the line clearance', method: 'POST', body: JSON.stringify({ decision, reason: reason.trim() }) });
      setReason(''); setPendingId(''); await load();
      notify(decision === 'APPROVE' ? 'Line clearance approved and signed' : 'Line clearance rejected and signed');
    } catch (x: any) { notify(x.message, 'error'); }
  };

  return <>
    <h2>Clear a line</h2>
    <div className="form">
      <SF label="Batch*"><select data-testid="lc-batch" value={batchId} onChange={e => setBatchId(e.target.value)}>
        <option value="">Select</option>{batches.filter(b => !CLOSED_BATCH.includes(b.batchStatus)).map(b => <option key={b.id} value={b.id}>{b.batchNumber}</option>)}
      </select></SF>
      <SF label="Line*"><select data-testid="lc-line" value={lineId} onChange={e => setLineId(e.target.value)}>
        <option value="">Select</option>{lines.map(l => <option key={l.id} value={l.id}>{l.lineCode} - {l.lineName}</option>)}
      </select></SF>
    </div>
    <ul className="lc-items" data-testid="lc-checklist" style={{ marginTop: 14 }}>{items.map(i => {
      const a = answer(i.code);
      return <li key={i.code}>
        <strong>{i.description}</strong>
        <div className="lc-answers" role="group" aria-label={i.description}>
          {(['PASS', 'FAIL', 'NA'] as Result[]).map(r => <button key={r} type="button" data-answer={r} data-testid={`lc-${r.toLowerCase()}-${i.code}`}
            aria-pressed={a.result === r} onClick={() => change(i.code, { result: r })}>{LABEL[r]}</button>)}
        </div>
        {a.result && a.result !== 'PASS' && <div className="form lc-notes">
          <TF label="Remarks*" value={a.remarks} onChange={v => change(i.code, { remarks: v })} />
          <TF label="Evidence reference" value={a.evidence} onChange={v => change(i.code, { evidence: v })} placeholder="e.g. photo or logbook number" />
        </div>}
      </li>;
    })}</ul>
    <div className="form">
      <TF label="Comments" value={comments} onChange={setComments} />
      <button data-testid="lc-submit" className="primary" onClick={submit}>{open ? `Submit (${items.length - open} of ${items.length} answered)` : 'Submit for QA approval'}</button>
    </div>

    <h2>QA approval</h2>
    {!current ? <p className="empty">Nothing is waiting for approval.</p> : <div className="form">
      <SF label="Waiting for approval"><select data-testid="lc-pending" value={current.id} onChange={e => setPendingId(e.target.value)}>
        {pending.map(p => <option key={p.id} value={p.id}>#{p.id} {p.lineCode}, {p.batchNumber}</option>)}
      </select></SF>
      <div>
        Performed by {current.performedBy} at {when(current.performedAt)}
        {current.comments && <><br />{current.comments}</>}
        {current.checks.filter(c => c.result !== 'PASS').map(c => <div key={c.code}><Badge value={c.result} /> {c.description}: {c.remarks}{c.evidence ? ` (${c.evidence})` : ''}</div>)}
      </div>
      <TF label="Reason*" testId="lc-reason" value={reason} onChange={setReason} />
      <div className="toolbar">
        <button data-testid="lc-approve" className="chip-btn" onClick={() => decide('APPROVE')}>Approve and sign</button>
        <button className="chip-btn" onClick={() => decide('REJECT')}>Reject and sign</button>
      </div>
    </div>}

    <h2>Latest line clearances</h2>
    <DataTable head={['Performed', 'Line', 'Batch', 'Performed by', 'Decided by', 'Status']}
      rows={rows.map(r => [when(r.performedAt), r.lineCode, r.batchNumber, r.performedBy, r.decidedBy, <Badge value={r.status} />])} />
  </>;
}
