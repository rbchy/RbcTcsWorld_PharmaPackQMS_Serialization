import React, { useEffect, useState } from 'react';
import { Badge, DataTable, ModuleProps, SF, TF, num, when } from '../ui';

type Lot = { id: number; lotNumber: string; materialCode: string; materialName: string; uom: string; supplierName: string | null; receivedQuantity: number; availableQuantity: number; expiryDate: string | null; status: string };
type Movement = { id: number; lotNumber: string; materialCode: string; batchNumber: string | null; type: string; quantity: number; uom: string; performedAt: string };
type Material = { id: number; materialCode: string; materialName: string };
type Supplier = { id: number; supplierCode: string; supplierName: string; qualificationStatus: string };
type Batch = { id: number; batchNumber: string; batchStatus: string };

const RECEIVE = { materialId: '', supplierId: '', lotNumber: '', quantity: '', expiryDate: '' };
const INSPECT = { sampleSize: '20', defectsFound: '0', coaVerified: false, result: 'PASS', remarks: '' };
const CLOSED_BATCH = ['PACKAGING_COMPLETED', 'QA_REVIEW', 'RELEASED', 'REJECTED', 'HOLD'];

export default function MaterialsPmc({ api, notify, batches }: ModuleProps & { batches: Batch[] }) {
  const [lots, setLots] = useState<Lot[]>([]);
  const [moves, setMoves] = useState<Movement[]>([]);
  const [materials, setMaterials] = useState<Material[]>([]);
  const [suppliers, setSuppliers] = useState<Supplier[]>([]);
  const [rf, setRf] = useState(RECEIVE);
  const [lotId, setLotId] = useState('');
  const [insp, setInsp] = useState(INSPECT);
  const [reason, setReason] = useState('');
  const [mv, setMv] = useState({ batchId: '', quantity: '', used: '', rejected: '' });
  const [sf, setSf] = useState({ supplierCode: '', supplierName: '', contactEmail: '' });

  const load = () => Promise.all([api('/pmc/lots'), api('/pmc/transactions'), api('/master/materials'), api('/suppliers')])
    .then(([l, m, mat, s]) => { setLots(l); setMoves(m); setMaterials(mat); setSuppliers(s); })
    .catch(e => notify(e.message, 'error'));
  useEffect(() => { load(); }, []);

  const lot = lots.find(l => String(l.id) === lotId);
  const openBatches = batches.filter(b => !CLOSED_BATCH.includes(b.batchStatus));

  /** Sends one action, then refreshes; returns whether it worked so the form can be cleared. */
  const send = async (path: string, body: unknown, done: string, method = 'POST', sign?: string) => {
    try { await api(path, { sign, method, body: JSON.stringify(body) }); await load(); notify(done); return true; }
    catch (x: any) { notify(x.message, 'error'); return false; }
  };

  const receive = async (e: React.FormEvent) => {
    e.preventDefault();
    if (await send('/pmc/lots', { ...rf, materialId: num(rf.materialId), supplierId: num(rf.supplierId), quantity: num(rf.quantity), expiryDate: rf.expiryDate || null },
      'Lot received into QUARANTINE')) setRf(RECEIVE);
  };
  const inspect = async (e: React.FormEvent) => {
    e.preventDefault();
    if (await send(`/pmc/lots/${lotId}/inspections`, { ...insp, sampleSize: num(insp.sampleSize), defectsFound: num(insp.defectsFound) }, 'Inspection recorded')) setInsp(INSPECT);
  };
  const dispose = async (decision: 'RELEASE' | 'REJECT') => {
    if (await send(`/pmc/lots/${lotId}/disposition`, { decision, reason }, decision === 'RELEASE' ? 'Lot released and signed' : 'Lot rejected and signed', 'POST', `${decision === 'RELEASE' ? 'Release' : 'Reject'} lot ${lot?.lotNumber}`)) setReason('');
  };
  const move = async (kind: 'issue' | 'return') => {
    if (await send(`/pmc/lots/${lotId}/${kind}`, { batchId: num(mv.batchId), quantity: num(mv.quantity) }, kind === 'issue' ? 'Material issued to the batch' : 'Material returned to the store')) setMv({ ...mv, quantity: '' });
  };
  const reconcile = async () => {
    try {
      const r = await api(`/pmc/lots/${lotId}/reconcile`, { method: 'POST', body: JSON.stringify({ batchId: num(mv.batchId), usedQuantity: num(mv.used), rejectedQuantity: num(mv.rejected) }) });
      const ok = r.status === 'RECONCILED';
      notify(ok ? 'Material reconciled' : `Investigation required: variance ${r.variance}`, ok ? 'ok' : 'error');
    } catch (x: any) { notify(x.message, 'error'); }
  };
  const addSupplier = async (e: React.FormEvent) => {
    e.preventDefault();
    if (await send('/suppliers', sf, 'Supplier added as CONDITIONAL')) setSf({ supplierCode: '', supplierName: '', contactEmail: '' });
  };

  return <>
    <h2>Receive a material lot</h2>
    <form className="form" onSubmit={receive}>
      <SF label="Material*"><select data-testid="pmc-material" value={rf.materialId} onChange={e => setRf({ ...rf, materialId: e.target.value })}>
        <option value="">Select</option>{materials.map(m => <option key={m.id} value={m.id}>{m.materialCode} - {m.materialName}</option>)}
      </select></SF>
      <SF label="Supplier*"><select data-testid="pmc-supplier" value={rf.supplierId} onChange={e => setRf({ ...rf, supplierId: e.target.value })}>
        <option value="">Select</option>{suppliers.map(s => <option key={s.id} value={s.id} disabled={s.qualificationStatus === 'SUSPENDED'}>{s.supplierCode} - {s.supplierName}</option>)}
      </select></SF>
      <TF label="Lot Number*" testId="pmc-lot-number" value={rf.lotNumber} onChange={v => setRf({ ...rf, lotNumber: v.toUpperCase() })} />
      <TF label="Quantity*" testId="pmc-quantity" type="number" step="0.001" min="0.001" value={rf.quantity} onChange={v => setRf({ ...rf, quantity: v })} />
      <TF label="Expiry Date" type="date" value={rf.expiryDate} onChange={v => setRf({ ...rf, expiryDate: v })} />
      <button data-testid="pmc-receive" className="primary">Receive into quarantine</button>
    </form>

    <h2>Work on a lot</h2>
    <div className="form">
      <SF label="Material lot"><select data-testid="pmc-lot" value={lotId} onChange={e => setLotId(e.target.value)}>
        <option value="">Select</option>{lots.map(l => <option key={l.id} value={l.id}>{l.lotNumber}</option>)}
      </select></SF>
      {lot && <div>{lot.materialName}<br /><Badge value={lot.status} /> {lot.availableQuantity} {lot.uom} available</div>}
    </div>

    {lot?.status === 'QUARANTINE' && <>
      <h3>Inspection</h3>
      <form className="form" onSubmit={inspect}>
        <TF label="Sample Size*" type="number" min="1" value={insp.sampleSize} onChange={v => setInsp({ ...insp, sampleSize: v })} />
        <TF label="Defects Found*" type="number" min="0" value={insp.defectsFound} onChange={v => setInsp({ ...insp, defectsFound: v })} />
        <SF label="Result*"><select value={insp.result} onChange={e => setInsp({ ...insp, result: e.target.value })}><option>PASS</option><option>FAIL</option></select></SF>
        <label>Certificate verified<input data-testid="pmc-coa" type="checkbox" checked={insp.coaVerified} onChange={e => setInsp({ ...insp, coaVerified: e.target.checked })} /></label>
        <button data-testid="pmc-inspect" className="primary">Record inspection</button>
      </form>
      <h3>QA disposition</h3>
      <div className="form">
        <TF label="Reason*" testId="pmc-reason" value={reason} onChange={setReason} />
        <div className="toolbar">
          <button data-testid="pmc-release" className="chip-btn" onClick={() => dispose('RELEASE')}>Release and sign</button>
          <button className="chip-btn" onClick={() => dispose('REJECT')}>Reject and sign</button>
        </div>
      </div>
    </>}

    {lot?.status === 'RELEASED' && <>
      <h3>Issue, return and reconcile</h3>
      <div className="form">
        <SF label="Batch*"><select data-testid="pmc-batch" value={mv.batchId} onChange={e => setMv({ ...mv, batchId: e.target.value })}>
          <option value="">Select</option>{openBatches.map(b => <option key={b.id} value={b.id}>{b.batchNumber}</option>)}
        </select></SF>
        <TF label={`Quantity (${lot.uom})`} testId="pmc-move-quantity" type="number" step="0.001" min="0" value={mv.quantity} onChange={v => setMv({ ...mv, quantity: v })} />
        <div className="toolbar">
          <button data-testid="pmc-issue" className="chip-btn" onClick={() => move('issue')}>Issue to batch</button>
          <button className="chip-btn" onClick={() => move('return')}>Return to store</button>
        </div>
        <span />
        <TF label="Used" type="number" step="0.001" min="0" value={mv.used} onChange={v => setMv({ ...mv, used: v })} />
        <TF label="Rejected" type="number" step="0.001" min="0" value={mv.rejected} onChange={v => setMv({ ...mv, rejected: v })} />
        <button className="primary" onClick={reconcile}>Reconcile (Issued = Returned + Used + Rejected)</button>
      </div>
    </>}

    <h2>Material lots</h2>
    <DataTable testId="pmc-lots" head={['Lot', 'Material', 'Supplier', 'Received', 'Available', 'Expiry', 'Status']}
      rows={lots.map(l => [l.lotNumber, `${l.materialCode} ${l.materialName}`, l.supplierName, l.receivedQuantity, l.availableQuantity, l.expiryDate, <Badge value={l.status} />])} />

    <h2>Latest movements</h2>
    <DataTable head={['Time', 'Type', 'Lot', 'Material', 'Batch', 'Quantity']}
      rows={moves.map(m => [when(m.performedAt), m.type, m.lotNumber, m.materialCode, m.batchNumber, `${m.quantity} ${m.uom}`])} />

    <h2>Suppliers</h2>
    <form className="form" onSubmit={addSupplier}>
      <TF label="Supplier Code*" value={sf.supplierCode} onChange={v => setSf({ ...sf, supplierCode: v.toUpperCase() })} />
      <TF label="Supplier Name*" value={sf.supplierName} onChange={v => setSf({ ...sf, supplierName: v })} />
      <TF label="Contact Email" type="email" value={sf.contactEmail} onChange={v => setSf({ ...sf, contactEmail: v })} />
      <button className="primary">Add supplier</button>
    </form>
    <DataTable head={['Code', 'Name', 'Qualification', 'Change (QA)']}
      rows={suppliers.map(s => [s.supplierCode, s.supplierName, <Badge value={s.qualificationStatus} />,
        <select aria-label={`Qualification of ${s.supplierCode}`} value={s.qualificationStatus}
          onChange={e => send(`/suppliers/${s.id}/qualification`, { status: e.target.value }, 'Supplier qualification updated', 'PATCH')}>
          <option>APPROVED</option><option>CONDITIONAL</option><option>SUSPENDED</option>
        </select>])} />
  </>;
}
