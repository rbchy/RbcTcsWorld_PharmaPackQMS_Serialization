import React, { useEffect, useState } from 'react';
import { Badge, DataTable, ModuleProps, SF, TF, when } from '../ui';

type Batch = { id: number; batchNumber: string };
type Check = { code: string; label: string; status: 'PASS' | 'FAIL' | 'NOT_APPLICABLE'; detail: string };

/** One page with everything recorded against a batch, and the QA release at the top. */
export default function BatchRecordScreen({ api, notify, batches, onReleased, initialBatchId }: ModuleProps & { batches: Batch[]; onReleased: () => void; initialBatchId: number | null }) {
  const [batchId, setBatchId] = useState('');
  const [r, setR] = useState<any>(null);
  const [reason, setReason] = useState('');

  const open = async (id: string) => {
    setBatchId(id); setR(null); setReason('');
    if (!id) return;
    try { setR(await api(`/batch-records/${id}`)); } catch (x: any) { notify(x.message, 'error'); }
  };
  useEffect(() => { if (initialBatchId !== null) open(String(initialBatchId)); }, []);
  const release = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      setR(await api(`/batch-records/${batchId}/release`, { sign: 'Release the batch', method: 'POST', body: JSON.stringify({ reason }) }));
      notify('Batch released and signed'); onReleased();
    } catch (x: any) { notify(x.message, 'error'); }
  };

  return <>
    <h2>Digital Batch Record</h2>
    <div className="form no-print">
      <SF label="Batch"><select data-testid="dbr-batch" value={batchId} onChange={e => open(e.target.value)}>
        <option value="">Select</option>{batches.map(b => <option key={b.id} value={b.id}>{b.batchNumber}</option>)}
      </select></SF>
    </div>
    {r && <Record r={r} reason={reason} setReason={setReason} release={release} />}
  </>;
}

function Record({ r, reason, setReason, release }: { r: any; reason: string; setReason: (v: string) => void; release: (e: React.FormEvent) => void }) {
  const b = r.batch;
  const released = b.batchStatus === 'RELEASED';
  return <div data-testid="dbr">
    <h2>{b.batchNumber} <Badge value={b.batchStatus} /></h2>
    <p>{b.productCode} {b.productName}. Lot size {b.lotSize}. Manufactured {b.manufacturingDate ?? 'not set'}, expires {b.expiryDate ?? 'not set'}.</p>

    {!released && <>
      <h3>Release checklist</h3>
      <ul className="checklist" data-testid="dbr-checklist">{r.readiness.checks.map((c: Check) =>
        <li key={c.code} data-testid={'check-' + c.code} data-status={c.status}>
          <Badge value={c.status} /><strong>{c.label}</strong><span className="detail">{c.detail}</span>
        </li>)}</ul>
      <form className="form no-print" onSubmit={release} style={{ marginTop: 14 }}>
        <TF label="Release reason*" testId="dbr-reason" value={reason} onChange={setReason} />
        <button data-testid="dbr-release" className="primary" disabled={!r.readiness.ready || !reason.trim()}>
          {r.readiness.ready ? 'Release batch and sign (QA)' : 'Release is blocked until every check passes'}
        </button>
      </form>
    </>}
    <div className="toolbar no-print" style={{ marginTop: 14 }}><button className="chip-btn" onClick={() => window.print()}>Print or save as PDF</button></div>

    <h3>Packaging orders</h3>
    <DataTable head={['Order', 'Line', 'Planned', 'Start', 'End', 'Status']}
      rows={r.orders.map((o: any) => [o.orderNumber, o.lineCode, o.plannedQuantity, when(o.scheduledStart), when(o.scheduledEnd), o.status])} />

    <h3>Packaging materials</h3>
    <DataTable testId="dbr-materials" head={['Time', 'Type', 'Material', 'Lot', 'Supplier', 'Quantity']} empty="No material issued."
      rows={r.materials.map((m: any) => [when(m.performedAt), m.type, `${m.materialCode} ${m.materialName}`, m.lotNumber, m.supplierName, `${m.quantity} ${m.uom}`])} />
    {r.materialReconciliations.length > 0 && <DataTable head={['Lot', 'Issued', 'Returned', 'Used', 'Rejected', 'Variance', 'Status']}
      rows={r.materialReconciliations.map((m: any) => [m.lotNumber, m.issuedQuantity, m.returnedQuantity, m.usedQuantity, m.rejectedQuantity, m.variance, <Badge value={m.status} />])} />}

    <h3>Crew and shifts</h3>
    <DataTable head={['Date', 'Shift', 'Line', 'Employee', 'Duty', 'Overtime']} empty="No crew placed."
      rows={r.crew.map((c: any) => [c.workDate, c.shiftName, c.lineCode, `${c.employeeCode} ${c.employeeName}`, c.duty, `${c.overtimeMinutes} min`])} />

    <h3>Line cleaning</h3>
    <DataTable head={['Cleaned', 'Line', 'Type', 'Previous product', 'Method', 'Cleaned by', 'Checked by', 'Status']} empty="No cleaning is linked to a line clearance."
      rows={r.cleanings.map((c: any) => [when(c.cleanedAt), c.lineCode, c.type, c.previousProduct, c.method, c.cleanedBy, c.verifiedBy, <Badge value={c.status} />])} />

    <h3>Line clearance</h3>
    <DataTable head={['Time', 'Line', 'Performed by', 'Decided by', 'Not passed', 'Status']} empty="No line clearance."
      rows={r.lineClearances.map((c: any) => [when(c.performedAt), c.lineCode, c.performedBy, c.decidedBy,
        c.checks.filter((k: any) => k.result !== 'PASS').map((k: any) => `${k.description}: ${k.result} (${k.remarks})`).join('; '), <Badge value={c.status} />])} />

    <h3>Production</h3>
    <p>Produced {r.production.produced}, good {r.production.good}, reject {r.production.reject}.</p>
    <DataTable head={['Run', 'Time', 'Produced', 'Good', 'Reject', 'Remarks']} empty="No production entries."
      rows={r.production.entries.map((e: any) => ['#' + e.productionRunId, when(e.entryTime), e.quantityProduced, e.quantityGood, e.quantityReject, e.remarks])} />

    <h3>In-process checks</h3>
    <DataTable head={['Run', 'Time', 'Seal', 'Print', 'Count', 'Result', 'Late', 'Remarks', 'Checked by']} empty="No in-process checks."
      rows={r.inProcessChecks.map((c: any) => ['#' + c.runId, when(c.checkedAt), c.sealOk ? 'Good' : 'Not good', c.printOk ? 'Good' : 'Not good', `${c.actualCount} of ${c.expectedCount}`, <Badge value={c.result} />,
        c.minutesLate ? `${c.minutesLate} min` : '', c.remarks, c.checkedBy])} />

    <h3>Shippers</h3>
    {r.shippers.plan ? <>
      <p>{r.shippers.goodShippers} of {r.shippers.plannedShippers} planned shippers, {r.shippers.voided} voided. {r.shippers.cartonsPacked} cartons, {r.shippers.unitsPacked} units.</p>
      <DataTable head={['Date', 'Shift', 'Line', 'First no.', 'Last no.', 'Voided', 'Good', 'Standard', '%']} empty="No shippers logged."
        rows={r.shippers.shifts.map((s: any) => [s.workDate, s.shift, s.lineCode, s.firstNumber, s.lastNumber, s.voided, s.good, s.standard, s.efficiencyPercent])} />
    </> : <p className="empty">No packing plan for this batch.</p>}

    <h3>Pallets and labels</h3>
    <DataTable head={['Pallet', 'First shipper', 'Last shipper', 'Voided', 'Shippers', 'Units', 'Made by', 'Time']} empty="No pallets."
      rows={r.labels.pallets.map((p: any) => [p.palletNumber, p.firstShipper, p.lastShipper, p.voided, p.shippers, p.units, p.createdBy, when(p.createdAt)])} />
    <DataTable head={['Time', 'Label', 'From', 'To', 'Copies', 'Units each', 'Kind', 'Reason', 'Made by']} empty="No labels."
      rows={r.labels.prints.map((p: any) => [when(p.printedAt), p.type, p.firstNumber, p.lastNumber, p.copies, p.unitsEach, p.reprint ? 'Reprint' : 'First', p.reason, p.printedBy])} />

    <h3>Shift handovers</h3>
    <DataTable head={['Time', 'From', 'To', 'Good', 'Reject', 'Last shipper', 'Open issues', 'Handed over by', 'Accepted by']} empty="No shift handover."
      rows={r.handovers.map((h: any) => [when(h.handedOverAt), h.fromShift, h.toShift, h.quantityGood, h.quantityReject, h.lastShipperNumber, h.openIssues, h.handedOverBy, h.acceptedBy ?? 'Not accepted yet'])} />

    <h3>AQL results</h3>
    <DataTable head={['Time', 'Plan', 'Sample', 'Defects', 'Result']} empty="No AQL inspection."
      rows={r.aqlInspections.map((a: any) => [when(a.inspectionTime), a.planCode, a.sampleSize, a.defectsFound, <Badge value={a.result} />])} />

    <h3>Lot closing</h3>
    <DataTable head={['Time', 'Starting', 'Unused', 'Good', 'Reject', 'Variance', 'Yield %', 'Limits', 'Result', 'Explanation', 'Closed by', 'Status']} empty="The lot is not closed."
      rows={r.lotClosing ? [[when(r.lotClosing.closedAt), r.lotClosing.startingQuantity, r.lotClosing.unusedQuantity, r.lotClosing.goodQuantity, r.lotClosing.rejectQuantity, r.lotClosing.variance,
        r.lotClosing.yieldPercent, `${r.lotClosing.yieldMin}-${r.lotClosing.yieldMax}`, <Badge value={r.lotClosing.yieldResult} />, r.lotClosing.explanation, r.lotClosing.closedBy, <Badge value={r.lotClosing.status} />]] : []} />

    <h3>Batch reconciliation</h3>
    <DataTable head={['Starting', 'Good', 'Reject', 'Unused', 'Variance', 'Status']} empty="Not calculated."
      rows={r.reconciliation ? [[r.reconciliation.startingQuantity, r.reconciliation.goodQuantity, r.reconciliation.rejectQuantity, r.reconciliation.unusedQuantity, r.reconciliation.variance, <Badge value={r.reconciliation.status} />]] : []} />

    <h3>Serialization and vision</h3>
    <p>Vision results: {r.serialization.visionPass} pass, {r.serialization.visionFail} fail.</p>
    <DataTable head={['Level', 'Status', 'Serials']} empty="No serials for this batch."
      rows={r.serialization.counts.map((c: any) => [c.level, c.status, c.units])} />
    {r.serialization.latestEvents.length > 0 && <>
      <h4>Latest events (up to 50)</h4>
      <DataTable head={['Time', 'Serial', 'Event', 'Result', 'Reason']}
        rows={r.serialization.latestEvents.map((e: any) => [when(e.at), e.serialNumber, e.eventType, e.result, e.reasonCode])} />
    </>}

    <h3>Deviations and CAPA</h3>
    <DataTable head={['Number', 'Title', 'Severity', 'Opened', 'Status']} empty="No deviations."
      rows={r.deviations.map((d: any) => [d.deviationNumber, d.title, d.severity, when(d.openedAt), <Badge value={d.status} />])} />
    {r.capaActions.length > 0 && <DataTable head={['Deviation', 'Type', 'Action', 'Due', 'Effectiveness', 'Status']}
      rows={r.capaActions.map((c: any) => [c.deviationNumber, c.actionType, c.actionDescription, c.dueDate, c.effectivenessResult, <Badge value={c.status} />])} />}

    <h3>QA review</h3>
    <DataTable head={['Time', 'Type', 'Decision', 'Comments']} empty="No QA review."
      rows={r.qaReviews.map((q: any) => [when(q.reviewDate), q.reviewType, <Badge value={q.decision} />, q.comments])} />

    <h3>Electronic signatures</h3>
    <DataTable testId="dbr-signatures" head={['Time', 'Signed by', 'Record', 'Meaning', 'Reason']} empty="No signatures."
      rows={r.signatures.map((s: any) => [when(s.signedAt), s.fullName, `${s.entityName} ${s.entityId}`, s.actionType, s.signatureReason])} />

    <h3>Audit trail</h3>
    <DataTable head={['Time', 'User', 'Action', 'Record', 'Field', 'Old', 'New']}
      rows={r.auditTrail.map((a: any) => [when(a.createdAt), a.username, a.actionType, `${a.entityName} ${a.entityId}`, a.fieldName, a.oldValue, a.newValue])} />
  </div>;
}
