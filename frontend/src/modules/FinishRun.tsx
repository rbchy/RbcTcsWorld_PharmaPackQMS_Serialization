import React, { useState } from 'react';
import { ModuleProps, SF, TF } from '../ui';

type Run = { id: number; batchNumber: string | null; lineCode: string | null; status: string };

/** Ends a running production run, which frees the line for the next clearance. */
export default function FinishRun({ api, notify, runs, onFinished }: ModuleProps & { runs: Run[]; onFinished: () => void }) {
  const [id, setId] = useState('');
  const [remarks, setRemarks] = useState('');
  const running = runs.filter(r => r.status === 'IN_PROGRESS');
  if (!running.length) return null;
  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!id) { notify('Choose the run to finish.', 'error'); return; }
    try {
      await api(`/production/runs/${id}/finish`, { method: 'POST', body: JSON.stringify({ remarks: remarks.trim() || null }) });
      setId(''); setRemarks(''); notify('Production run finished, the line is free'); onFinished();
    } catch (x: any) { notify(x.message, 'error'); }
  };
  return <>
    <h3>Finish a run</h3>
    <form className="form" onSubmit={submit}>
      <SF label="Running*"><select data-testid="run-finish" value={id} onChange={e => setId(e.target.value)}>
        <option value="">Select</option>{running.map(r => <option key={r.id} value={r.id}>#{r.id} - {r.batchNumber} on {r.lineCode}</option>)}
      </select></SF>
      <TF label="Remarks (required if nothing was produced)" value={remarks} onChange={setRemarks} />
      <button className="primary">Finish run</button>
    </form>
  </>;
}
