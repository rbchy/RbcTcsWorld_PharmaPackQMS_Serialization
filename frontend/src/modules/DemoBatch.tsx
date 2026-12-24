import React, { useEffect, useState } from 'react';
import { ModuleProps } from '../ui';

/** For a presentation: one click makes a batch with every step recorded, then opens its batch record. */
export default function DemoBatch({ api, notify, onMade }: ModuleProps & { onMade: (batchId: number) => void }) {
  const [enabled, setEnabled] = useState(false);
  const [busy, setBusy] = useState(false);
  useEffect(() => { api('/demo').then(r => setEnabled(r.enabled)).catch(e => notify(e.message, 'error')); }, []);
  if (!enabled) return null;

  const make = async (release: boolean) => {
    setBusy(true);
    try {
      const r = await api('/demo/batch', { method: 'POST', body: JSON.stringify({ release }) });
      onMade(r.batchId);
      notify(release ? `${r.batchNumber} made and released` : `${r.batchNumber} made: enter a reason and release it yourself`);
    } catch (x: any) { notify(x.message, 'error'); setBusy(false); }
  };

  return <section className="demo-card">
    <h3>Show the whole system</h3>
    <p>Makes a demo batch with every step recorded: material, line clearance, two shifts, shippers, labels, serials, a deviation, lot closing and QA review.
      It has its own product, line and people, all marked as demo. It stays in the records and counts in the figures above.</p>
    <div className="demo-card__buttons">
      <button data-testid="demo-released" className="primary" disabled={busy} onClick={() => make(true)}>{busy ? 'Working…' : 'Make a released demo batch'}</button>
      <button data-testid="demo-open" className="secondary" disabled={busy} onClick={() => make(false)}>Make one for me to release</button>
    </div>
  </section>;
}
