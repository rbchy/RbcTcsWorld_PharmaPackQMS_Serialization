import React, { useEffect, useState } from 'react';
import { Badge, DataTable, ModuleProps, SF, TF, num } from '../ui';

type Course = { id: number; courseCode: string; courseName: string; validMonths: number; minOeb: number | null; status: string };
type Cell = { courseId: number; state: string; trainedOn: string | null; expiresOn: string | null };
type Person = { employeeId: number; employeeCode: string; fullName: string; jobRole: string; upToOeb: number; cells: Cell[] };
type Past = { id: number; employeeCode: string; fullName: string; courseCode: string; trainedOn: string; expiresOn: string; result: string; trainer: string; remarks: string | null };

const neededFor = (c: Course) => c.minOeb === null ? 'Every product' : `OEB ${c.minOeb} and higher`;

/** Who may stand on a line, group training with one signature, and the courses. */
export default function Training({ api, notify, canTrain, isQa }: ModuleProps & { canTrain: boolean; isQa: boolean }) {
  const [courses, setCourses] = useState<Course[]>([]);
  const [matrix, setMatrix] = useState<{ courses: Course[]; employees: Person[] }>({ courses: [], employees: [] });
  const [past, setPast] = useState<Past[]>([]);
  const [chosen, setChosen] = useState<number[]>([]);
  const [f, setF] = useState({ courseId: '', trainedOn: '', result: 'pass', remarks: '' });
  const [cf, setCf] = useState({ courseCode: '', courseName: '', validMonths: '12', minOeb: '' });
  const [sf, setSf] = useState({ id: '', reason: '' });

  const load = () => Promise.all([api('/training/courses'), api('/training/matrix'), api('/training/records')])
    .then(([c, m, p]) => { setCourses(c); setMatrix(m); setPast(p); }).catch(e => notify(e.message, 'error'));
  useEffect(() => { load(); }, []);

  const send = async (path: string, opts: any, done: string) => {
    try { await api(path, opts); await load(); notify(done); return true; } catch (x: any) { notify(x.message, 'error'); return false; }
  };
  const train = async (e: React.FormEvent) => {
    e.preventDefault();
    const course = matrix.courses.find(c => String(c.id) === f.courseId);
    if (!course || !f.trainedOn || !chosen.length) { notify('Choose the course, the day and at least one employee.', 'error'); return; }
    if (await send('/training/sessions', { sign: `Record the training ${course.courseCode} for ${chosen.length} employee(s)`, method: 'POST',
      body: JSON.stringify({ courseId: course.id, trainedOn: f.trainedOn, passed: f.result === 'pass', employeeIds: chosen, remarks: f.remarks || null }) },
      `${course.courseCode}: training of ${chosen.length} employee(s) saved and signed`)) { setF({ ...f, courseId: '', result: 'pass', remarks: '' }); setChosen([]); }
  };
  const addCourse = async (e: React.FormEvent) => {
    e.preventDefault();
    if (await send('/training/courses', { method: 'POST', body: JSON.stringify({ ...cf, validMonths: num(cf.validMonths), minOeb: num(cf.minOeb) }) }, 'Course added; it is needed from now on')) setCf({ courseCode: '', courseName: '', validMonths: '12', minOeb: '' });
  };
  const switchCourse = async (e: React.FormEvent) => {
    e.preventDefault();
    const c = courses.find(x => String(x.id) === sf.id)!;
    const status = c.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
    if (await send(`/training/courses/${c.id}/status`, { sign: `Make course ${c.courseCode} ${status.toLowerCase()}`, method: 'PATCH', body: JSON.stringify({ status, reason: sf.reason.trim() }) }, `Course ${c.courseCode} is ${status}`)) setSf({ id: '', reason: '' });
  };
  const everyone = matrix.employees.map(p => p.employeeId);

  return <>
    <h2>Who may stand on a line</h2>
    <p>Planning places an employee only when every training that the product needs is valid on that day.</p>
    <DataTable testId="tr-matrix" empty="No employees yet; add them in Planning." head={['Employee', 'Role', 'May work with', ...matrix.courses.map(c => c.courseCode)]}
      rows={matrix.employees.map(p => [`${p.employeeCode} ${p.fullName}`, p.jobRole.replaceAll('_', ' '), p.upToOeb ? `Up to OEB ${p.upToOeb}` : <Badge value="NOT_TRAINED" />,
        ...p.cells.map(c => <><Badge value={c.state} />{c.expiresOn && <><br />until {c.expiresOn}</>}</>)])} />

    {canTrain && matrix.employees.length > 0 && <>
      <h2>Record a training</h2>
      <p>You are the trainer: you sign once for the whole group.</p>
      <form className="form" onSubmit={train}>
        <SF label="Course*"><select value={f.courseId} onChange={e => setF({ ...f, courseId: e.target.value })}>
          <option value="">Select</option>{matrix.courses.map(c => <option key={c.id} value={c.id}>{c.courseCode} - {c.courseName}</option>)}
        </select></SF>
        <TF label="Trained on*" type="date" value={f.trainedOn} onChange={v => setF({ ...f, trainedOn: v })} />
        <SF label="Result*"><select value={f.result} onChange={e => setF({ ...f, result: e.target.value })}>
          <option value="pass">Passed</option><option value="fail">Not passed</option>
        </select></SF>
        <TF label="Remarks" value={f.remarks} onChange={v => setF({ ...f, remarks: v })} />
        <fieldset className="roles"><legend>Employees* ({chosen.length} of {everyone.length})</legend>
          <button type="button" className="chip-btn" data-testid="tr-all" onClick={() => setChosen(chosen.length === everyone.length ? [] : everyone)}>{chosen.length === everyone.length ? 'Choose nobody' : 'Choose everybody'}</button>
          {matrix.employees.map(p => <label key={p.employeeId}><input type="checkbox" checked={chosen.includes(p.employeeId)}
            onChange={e => setChosen(e.target.checked ? [...chosen, p.employeeId] : chosen.filter(x => x !== p.employeeId))} /> {p.employeeCode} {p.fullName}</label>)}
        </fieldset>
        <button className="primary">Save training and sign</button>
      </form>
    </>}

    <h2>Courses</h2>
    <DataTable head={['Code', 'Course', 'Valid for', 'Needed for', 'Status']} rows={courses.map(c => [c.courseCode, c.courseName, `${c.validMonths} months`, neededFor(c), <Badge value={c.status} />])} />
    {isQa && <>
      <h3>Add a course</h3>
      <form className="form" onSubmit={addCourse}>
        <TF label="Course Code*" value={cf.courseCode} onChange={v => setCf({ ...cf, courseCode: v.toUpperCase() })} />
        <TF label="Course Name*" value={cf.courseName} onChange={v => setCf({ ...cf, courseName: v })} />
        <TF label="Valid for (months)*" type="number" min="1" value={cf.validMonths} onChange={v => setCf({ ...cf, validMonths: v })} />
        <SF label="Needed for"><select value={cf.minOeb} onChange={e => setCf({ ...cf, minOeb: e.target.value })}>
          <option value="">Every product</option>{[1, 2, 3, 4, 5].map(n => <option key={n} value={n}>OEB {n} and higher</option>)}
        </select></SF>
        <button className="primary" disabled={!cf.courseCode.trim() || !cf.courseName.trim()}>Add course</button>
      </form>
      <h3>Switch a course on or off</h3>
      <form className="form" onSubmit={switchCourse}>
        <SF label="Course*"><select value={sf.id} onChange={e => setSf({ ...sf, id: e.target.value })}>
          <option value="">Select</option>{courses.map(c => <option key={c.id} value={c.id}>{c.courseCode} ({c.status})</option>)}
        </select></SF>
        <TF label="Reason*" value={sf.reason} onChange={v => setSf({ ...sf, reason: v })} />
        <button className="primary" disabled={!sf.id || !sf.reason.trim()}>Switch course and sign</button>
      </form>
    </>}

    <h2>Training records</h2>
    <DataTable testId="tr-records" head={['Day', 'Course', 'Employee', 'Result', 'Valid until', 'Trainer', 'Remarks']}
      rows={past.map(p => [p.trainedOn, p.courseCode, `${p.employeeCode} ${p.fullName}`, <Badge value={p.result} />, p.expiresOn, p.trainer, p.remarks])} />
  </>;
}
