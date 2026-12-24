import React, { useState } from 'react';
import { ModuleProps, SF, TF, num } from '../ui';

type Product = { id: number; productCode: string; productName: string; yieldMin: number | null; yieldMax: number | null };

/** The accepted batch yield of a product, set and signed by QA. */
export default function YieldLimits({ api, notify, products, onChanged }: ModuleProps & { products: Product[]; onChanged: () => void }) {
  const [id, setId] = useState('');
  const [f, setF] = useState({ min: '', max: '', reason: '' });
  const product = products.find(p => String(p.id) === id);

  const choose = (next: string) => {
    const p = products.find(x => String(x.id) === next);
    setId(next); setF({ min: String(p?.yieldMin ?? ''), max: String(p?.yieldMax ?? ''), reason: '' });
  };
  const save = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await api(`/products/${id}/yield-limits`, { sign: `Set the yield limits of ${product?.productCode}`, method: 'PUT', body: JSON.stringify({ min: num(f.min), max: num(f.max), reason: f.reason.trim() }) });
      setId(''); setF({ min: '', max: '', reason: '' }); notify('Yield limits saved and signed'); onChanged();
    } catch (x: any) { notify(x.message, 'error'); }
  };

  return <>
    <h3>Yield limits of a product</h3>
    <p>They apply to lots closed from now on. Leave both limits empty to use the general limits.</p>
    <form className="form" onSubmit={save}>
      <SF label="Product*"><select data-testid="yl-product" value={id} onChange={e => choose(e.target.value)}>
        <option value="">Select</option>{products.map(p => <option key={p.id} value={p.id}>{`${p.productCode} - ${p.productName}`}</option>)}
      </select></SF>
      <TF label="Lowest accepted yield %" testId="yl-min" type="number" min="0.01" step="0.01" value={f.min} onChange={v => setF({ ...f, min: v })} />
      <TF label="Highest accepted yield %" testId="yl-max" type="number" min="0.01" step="0.01" value={f.max} onChange={v => setF({ ...f, max: v })} />
      <TF label="Reason*" testId="yl-reason" value={f.reason} onChange={v => setF({ ...f, reason: v })} />
      <button data-testid="yl-save" className="primary" disabled={!id || !f.reason.trim()}>Save limits and sign</button>
    </form>
  </>;
}
