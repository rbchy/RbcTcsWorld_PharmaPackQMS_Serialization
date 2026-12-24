import React, { useState } from 'react';
import { ModuleProps, SF, TF } from '../ui';

/** Closes one open record with a mandatory, e-signed text: used by Deviations and CAPA. */
export default function CloseRecord({ api, notify, onClosed, title, path, field, fieldLabel, options }: ModuleProps & {
  onClosed: () => void; title: string; path: string; field: string; fieldLabel: string; options: { id: number; label: string }[];
}) {
  const [id, setId] = useState('');
  const [text, setText] = useState('');
  if (!options.length) return null;
  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!id || !text.trim()) { notify('Choose a record and fill in the text before closing.', 'error'); return; }
    try {
      await api(`/${path}/${id}/close`, { sign: `Close ${options.find(o => String(o.id) === id)?.label}`, method: 'POST', body: JSON.stringify({ [field]: text.trim() }) });
      setId(''); setText(''); notify('Closed and signed'); onClosed();
    } catch (x: any) { notify(x.message, 'error'); }
  };
  return <>
    <h3>{title}</h3>
    <form className="form" onSubmit={submit}>
      <SF label="Open record*"><select value={id} onChange={e => setId(e.target.value)}>
        <option value="">Select</option>{options.map(o => <option key={o.id} value={o.id}>{o.label}</option>)}
      </select></SF>
      <TF label={fieldLabel} value={text} onChange={setText} />
      <button className="primary">Close and sign</button>
    </form>
  </>;
}
