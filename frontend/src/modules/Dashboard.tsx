import React, { useEffect, useState } from 'react';
import DemoBatch from './DemoBatch';
import { DataTable, Badge, ModuleProps } from '../ui';

type Data = { batchesByStatus: Record<string, number>; lotsInQuarantine: number; openDeviations: number; overdueCapa: number;
  goodYieldPercent: number | null; aqlAcceptPercent: number | null; commissionedSerials: number };

const percent = (v: number | null) => (v === null ? 'No data' : `${v}%`);

export default function DashboardPanel({ api, notify, products, onDemo }: ModuleProps & { products: number; onDemo?: (batchId: number) => void }) {
  const [d, setD] = useState<Data | null>(null);
  useEffect(() => { api('/dashboard').then(setD).catch(e => notify(e.message, 'error')); }, []);
  if (!d) return <p className="empty">Loading…</p>;
  const batches = Object.values(d.batchesByStatus).reduce((a, b) => a + b, 0);
  return <>
    <h2>Plant overview</h2>
    <div className="cards cards--kpi" data-testid="kpi-cards">
      <div>Batches<strong>{batches}</strong><small>{products} products</small></div>
      <div>Lots in quarantine<strong>{d.lotsInQuarantine}</strong><small>waiting for QA</small></div>
      <div>Open deviations<strong>{d.openDeviations}</strong><small>{d.overdueCapa} CAPA overdue</small></div>
      <div>Serials commissioned<strong>{d.commissionedSerials}</strong><small>including aggregated</small></div>
      <div>Good yield<strong>{percent(d.goodYieldPercent)}</strong><small>good / produced</small></div>
      <div>AQL acceptance<strong>{percent(d.aqlAcceptPercent)}</strong><small>of all inspections</small></div>
    </div>
    {onDemo && <DemoBatch api={api} notify={notify} onMade={onDemo} />}
    <h3>Batches by status</h3>
    <DataTable head={['Status', 'Batches']} rows={Object.entries(d.batchesByStatus).filter(([, n]) => n > 0).map(([s, n]) => [<Badge value={s} />, n])} />
    <h3>Lifecycle</h3>
    <p>Product → Material → Batch → Production → Serialization → Quality → QA → Release → Audit</p>
  </>;
}
