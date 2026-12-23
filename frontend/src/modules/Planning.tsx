import React, { useEffect, useState } from 'react';
import { DataTable, ModuleProps, SF, TF, num, when } from '../ui';

type Batch = { id: number; batchNumber: string; lotSize: number };
type Line = { id: number; lineCode: string; lineName: string };
type Employee = { id: number; employeeCode: string; fullName: string; jobRole: string; status: string };
type Shift = { id: number; shiftCode: string; shiftName: string; startTime: string; endTime: string };
type Order = { id: number; orderNumber: string | null; batchNumber: string; lineCode: string; plannedQuantity: number; scheduledStart: string | null; scheduledEnd: string | null; status: string };
type Crew = { id: number; batchNumber: string; lineCode: string; shiftName: string; employeeCode: string; employeeName: string; workDate: string; duty: string; overtimeMinutes: number };

export default function Planning({ api, notify, batches, lines }: ModuleProps & { batches: Batch[]; lines: Line[] }) {
  const [orders, setOrders] = useState<Order[]>([]);
  const [crew, setCrew] = useState<Crew[]>([]);
  const [employees, setEmployees] = useState<Employee[]>([]);
  const [shifts, setShifts] = useState<Shift[]>([]);
  const [of, setOf] = useState({ orderNumber: '', batchId: '', lineId: '', plannedQuantity: '', scheduledStart: '', scheduledEnd: '' });
  const [cf, setCf] = useState({ batchId: '', lineId: '', shiftId: '', employeeId: '', workDate: '', duty: '', overtimeMinutes: '0' });
  const [ef, setEf] = useState({ employeeCode: '', fullName: '', jobRole: 'OPERATOR' });

  const load = () => Promise.all([api('/packaging-orders'), api('/workforce/assignments'), api('/workforce/employees'), api('/workforce/shifts')])
    .then(([o, c, e, s]) => { setOrders(o); setCrew(c); setEmployees(e); setShifts(s); })
    .catch(e => notify(e.message, 'error'));
  useEffect(() => { load(); }, []);

  const save = async (path: string, body: unknown, done: string) => {
    try { await api(path, { method: 'POST', body: JSON.stringify(body) }); await load(); notify(done); return true; }
    catch (x: any) { notify(x.message, 'error'); return false; }
  };
  const saveOrder = async (e: React.FormEvent) => {
    e.preventDefault();
    if (await save('/packaging-orders', { orderNumber: of.orderNumber, batchId: num(of.batchId), lineId: num(of.lineId), plannedQuantity: num(of.plannedQuantity), scheduledStart: of.scheduledStart || null, scheduledEnd: of.scheduledEnd || null }, 'Packaging order created')) setOf({ ...of, orderNumber: '', plannedQuantity: '' });
  };
  const saveCrew = async (e: React.FormEvent) => {
    e.preventDefault();
    if (await save('/workforce/assignments', { batchId: num(cf.batchId), lineId: num(cf.lineId), shiftId: num(cf.shiftId), employeeId: num(cf.employeeId), workDate: cf.workDate || null, duty: cf.duty, overtimeMinutes: num(cf.overtimeMinutes) }, 'Employee placed')) setCf({ ...cf, employeeId: '', duty: '', overtimeMinutes: '0' });
  };
  const saveEmployee = async (e: React.FormEvent) => {
    e.preventDefault();
    if (await save('/workforce/employees', ef, 'Employee added')) setEf({ ...ef, employeeCode: '', fullName: '' });
  };

  const batchOptions = <><option value="">Select</option>{batches.map(b => <option key={b.id} value={b.id}>{b.batchNumber}</option>)}</>;
  const lineOptions = <><option value="">Select</option>{lines.map(l => <option key={l.id} value={l.id}>{l.lineCode} - {l.lineName}</option>)}</>;

  return <>
    <h2>Packaging orders</h2>
    <form className="form" onSubmit={saveOrder}>
      <TF label="Order Number*" value={of.orderNumber} onChange={v => setOf({ ...of, orderNumber: v.toUpperCase() })} placeholder="e.g. PO-2026-001" />
      <SF label="Batch*"><select value={of.batchId} onChange={e => setOf({ ...of, batchId: e.target.value })}>{batchOptions}</select></SF>
      <SF label="Line*"><select value={of.lineId} onChange={e => setOf({ ...of, lineId: e.target.value })}>{lineOptions}</select></SF>
      <TF label="Planned Quantity*" type="number" step="0.001" min="0.001" value={of.plannedQuantity} onChange={v => setOf({ ...of, plannedQuantity: v })} />
      <TF label="Scheduled Start" type="datetime-local" value={of.scheduledStart} onChange={v => setOf({ ...of, scheduledStart: v })} />
      <TF label="Scheduled End" type="datetime-local" value={of.scheduledEnd} onChange={v => setOf({ ...of, scheduledEnd: v })} />
      <button className="primary">Create order</button>
    </form>
    <DataTable head={['Order', 'Batch', 'Line', 'Planned', 'Start', 'End', 'Status']}
      rows={orders.map(o => [o.orderNumber, o.batchNumber, o.lineCode, o.plannedQuantity, when(o.scheduledStart), when(o.scheduledEnd), o.status])} />

    <h2>Crew, shift and overtime</h2>
    <form className="form" onSubmit={saveCrew}>
      <SF label="Batch*"><select value={cf.batchId} onChange={e => setCf({ ...cf, batchId: e.target.value })}>{batchOptions}</select></SF>
      <SF label="Line*"><select value={cf.lineId} onChange={e => setCf({ ...cf, lineId: e.target.value })}>{lineOptions}</select></SF>
      <SF label="Shift*"><select value={cf.shiftId} onChange={e => setCf({ ...cf, shiftId: e.target.value })}>
        <option value="">Select</option>{shifts.map(s => <option key={s.id} value={s.id}>{s.shiftName} ({s.startTime}-{s.endTime})</option>)}
      </select></SF>
      <SF label="Employee*"><select value={cf.employeeId} onChange={e => setCf({ ...cf, employeeId: e.target.value })}>
        <option value="">Select</option>{employees.filter(e => e.status === 'ACTIVE').map(e => <option key={e.id} value={e.id}>{e.employeeCode} - {e.fullName}</option>)}
      </select></SF>
      <TF label="Work Date*" type="date" value={cf.workDate} onChange={v => setCf({ ...cf, workDate: v })} />
      <TF label="Duty*" value={cf.duty} onChange={v => setCf({ ...cf, duty: v })} placeholder="e.g. Blister machine" />
      <TF label="Overtime (minutes)" type="number" min="0" value={cf.overtimeMinutes} onChange={v => setCf({ ...cf, overtimeMinutes: v })} />
      <button className="primary">Place employee</button>
    </form>
    <DataTable head={['Date', 'Shift', 'Line', 'Employee', 'Duty', 'Overtime', 'Batch']}
      rows={crew.map(c => [c.workDate, c.shiftName, c.lineCode, `${c.employeeCode} ${c.employeeName}`, c.duty, `${c.overtimeMinutes} min`, c.batchNumber])} />

    <h2>Employees</h2>
    <form className="form" onSubmit={saveEmployee}>
      <TF label="Employee Code*" value={ef.employeeCode} onChange={v => setEf({ ...ef, employeeCode: v.toUpperCase() })} />
      <TF label="Full Name*" value={ef.fullName} onChange={v => setEf({ ...ef, fullName: v })} />
      <SF label="Job Role*"><select value={ef.jobRole} onChange={e => setEf({ ...ef, jobRole: e.target.value })}>
        <option value="LINE_LEAD">Line lead</option><option value="OPERATOR">Operator</option><option value="PACKER">Packer</option><option value="QA_INSPECTOR">QA inspector</option>
      </select></SF>
      <button className="primary">Add employee</button>
    </form>
    <DataTable head={['Code', 'Name', 'Role', 'Status']} rows={employees.map(e => [e.employeeCode, e.fullName, e.jobRole.replaceAll('_', ' '), e.status])} />
  </>;
}
