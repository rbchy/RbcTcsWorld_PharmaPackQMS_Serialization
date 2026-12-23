import React, { useEffect, useState } from 'react';
import { Badge, DataTable, ModuleProps, SF, TF, when } from '../ui';

type Kind = 'TEXT' | 'NUMBER' | 'PERCENT' | 'DATE' | 'DATETIME';
type Report = { title: string; dateBasis: string; columns: { name: string; kind: Kind }[]; rows: (string | number | null)[][] };

const TYPES = [['batches', 'Batches'], ['yield', 'Yield'], ['shippers', 'Shippers'], ['materials', 'Materials']];
const STATUS_COLUMNS = ['Status', 'Result', 'Yield result', 'Lot', 'Reconciliation'];
/** Enough to check a report; the file always holds every row. */
const SHOWN = 100;

function cell(value: string | number | null, column: { name: string; kind: Kind }, title: string): React.ReactNode {
  if (value === null) return '';
  if (column.kind === 'DATETIME') return when(String(value));
  if (column.kind === 'PERCENT') return Number(value).toFixed(2);
  if (column.kind === 'NUMBER') return Number(value).toLocaleString('en-US', { maximumFractionDigits: 3 });
  // "Lot" is a lot number in the material report and a state in the yield report.
  if (STATUS_COLUMNS.includes(column.name) && !(column.name === 'Lot' && title === 'Material report')) return <Badge value={String(value)} />;
  return value;
}

export default function Reports({ api, notify }: ModuleProps) {
  const [type, setType] = useState('batches');
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [report, setReport] = useState<Report | null>(null);
  const [busy, setBusy] = useState(false);

  const reversed = from !== '' && to !== '' && from > to;
  const period = new URLSearchParams({ ...(from && { from }), ...(to && { to }) }).toString();

  useEffect(() => {
    if (reversed) { setReport(null); return; }
    let current = true; // a slow answer must not replace a newer one
    api(`/reports/${type}?${period}`).then(r => { if (current) setReport(r); }).catch(e => { if (current) { setReport(null); notify(e.message, 'error'); } });
    return () => { current = false; };
  }, [type, period, reversed]);

  const download = async (name: string) => {
    setBusy(true);
    try {
      const file: Blob = await api(`/reports/${name}/excel?${period}`);
      const url = URL.createObjectURL(file);
      const link = document.createElement('a');
      const dates = from || to ? `${from || 'start'}-to-${to || 'today'}` : 'all-dates';
      link.href = url; link.download = `pharmapack-${name}-${dates}.xlsx`;
      document.body.append(link); link.click(); link.remove();
      setTimeout(() => URL.revokeObjectURL(url), 60_000); // Safari reads the file after the click
      notify('Excel file downloaded');
    } catch (x: any) { notify(x.message, 'error'); }
    finally { setBusy(false); }
  };

  return <>
    <h2>Reports</h2>
    <form className="form" onSubmit={e => { e.preventDefault(); download(type); }}>
      <SF label="Report"><select data-testid="report-type" value={type} onChange={e => { setReport(null); setType(e.target.value); }}>
        {TYPES.map(([id, label]) => <option key={id} value={id}>{label}</option>)}
      </select></SF>
      <TF label="From" testId="report-from" type="date" value={from} onChange={setFrom} />
      <TF label="To" testId="report-to" type="date" value={to} onChange={setTo} error={reversed ? 'To must not be before From.' : undefined} />
      <button data-testid="report-download" className="primary" disabled={busy || reversed}>Download this report (Excel)</button>
      <button type="button" className="secondary" data-testid="report-download-all" disabled={busy || reversed} onClick={() => download('all')}>Download all four reports in one file</button>
    </form>

    {report && <>
      <h3>{report.title}: {report.rows.length} {report.rows.length === 1 ? 'row' : 'rows'}</h3>
      <p>{from || to ? `The period is compared with the ${report.dateBasis}.` : 'All dates.'}{report.rows.length > SHOWN && ` The first ${SHOWN} rows are shown; the Excel file holds all of them.`}</p>
      <DataTable testId="report-table" empty="No records in this period." head={report.columns.map(c => c.name)}
        rows={report.rows.slice(0, SHOWN).map(r => r.map((v, i) => cell(v, report.columns[i], report.title)))} />
    </>}
  </>;
}
