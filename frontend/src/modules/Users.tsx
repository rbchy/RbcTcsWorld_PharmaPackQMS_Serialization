import React, { useEffect, useRef, useState } from 'react';
import { Badge, DataTable, ModuleProps, TF, when } from '../ui';

type User = { id: number; username: string; fullName: string; email: string | null; status: string; roles: string[]; mustChangePassword: boolean; createdAt: string; lockedUntil: string | null };

const ROLES = ['ADMIN', 'QA', 'SUPERVISOR', 'OPERATOR', 'INSPECTOR', 'VIEWER'];
const EMPTY = { username: '', fullName: '', email: '', roles: [] as string[], password: '' };

function RolePicker({ value, onChange }: { value: string[]; onChange: (roles: string[]) => void }) {
  return <fieldset className="roles"><legend>Roles*</legend>
    {ROLES.map(r => <label key={r}><input type="checkbox" checked={value.includes(r)} onChange={e => onChange(e.target.checked ? [...value, r] : value.filter(x => x !== r))} /> {r}</label>)}
  </fieldset>;
}

export default function Users({ api, notify, self }: ModuleProps & { self: number }) {
  const [users, setUsers] = useState<User[]>([]);
  const [nf, setNf] = useState(EMPTY);
  const [chosen, setChosen] = useState<User | null>(null);
  const [ef, setEf] = useState({ fullName: '', email: '', roles: [] as string[] });
  const [reason, setReason] = useState('');
  const [password, setPassword] = useState('');

  const load = () => api('/users').then(setUsers).catch(e => notify(e.message, 'error'));
  useEffect(() => { load(); }, []);
  const editor = useRef<HTMLElement>(null);
  useEffect(() => { editor.current?.scrollIntoView({ block: 'nearest' }); }, [chosen?.id]);

  const choose = (u: User | null) => {
    setChosen(u); setReason(''); setPassword('');
    if (u) setEf({ fullName: u.fullName, email: u.email ?? '', roles: u.roles });
  };
  const send = async (path: string, method: string, body: unknown, done: string) => {
    try { await api(path, { method, body: JSON.stringify(body) }); choose(null); await load(); notify(done); return true; }
    catch (x: any) { notify(x.message, 'error'); return false; }
  };
  const create = async (e: React.FormEvent) => { e.preventDefault(); if (await send('/users', 'POST', nf, `User ${nf.username} added; pass on the temporary password`)) setNf(EMPTY); };

  const active = chosen?.status === 'ACTIVE';
  return <>
    <h2>Users</h2>
    <DataTable head={['User name', 'Full name', 'E-mail', 'Roles', 'Status', 'Password', 'Added', '']}
      rows={users.map(u => [u.username, u.fullName, u.email, u.roles.join(', '), <Badge value={u.lockedUntil ? 'LOCKED' : u.status} />, u.mustChangePassword ? 'Temporary' : 'Own', when(u.createdAt),
        <button className="chip-btn" onClick={() => choose(u)}>Edit</button>])} />

    {chosen && <section className="edit-user" key={chosen.id} ref={editor}>
      <h3>Edit {chosen.username}</h3>
      <form className="form" onSubmit={e => { e.preventDefault(); send(`/users/${chosen.id}`, 'PUT', ef, 'User saved'); }}>
        <TF label="Full name*" value={ef.fullName} onChange={v => setEf({ ...ef, fullName: v })} />
        <TF label="E-mail" type="email" value={ef.email} onChange={v => setEf({ ...ef, email: v })} />
        <RolePicker value={ef.roles} onChange={roles => setEf({ ...ef, roles })} />
        <button className="primary">Save name and roles</button>
        <button type="button" className="secondary" onClick={() => choose(null)}>Cancel</button>
      </form>
      {chosen.lockedUntil && <form className="form" onSubmit={e => { e.preventDefault(); send(`/users/${chosen.id}/unlock`, 'POST', {}, 'User unlocked'); }}>
        <p>Locked after too many wrong passwords, until {when(chosen.lockedUntil)}. Ask the user whether it was them before you unlock.</p>
        <button className="secondary">Unlock now</button>
      </form>}
      {chosen.id === self ? <p>You cannot disable yourself. Change your own password with the Password button at the top.</p> : <>
        <form className="form" onSubmit={e => { e.preventDefault(); send(`/users/${chosen.id}/reset-password`, 'POST', { password }, 'Temporary password set; pass it on to the user'); }}>
          <TF label="Temporary password (when the user forgot theirs)" value={password} onChange={setPassword} />
          <button className="secondary" disabled={!password}>Set temporary password</button>
        </form>
        <form className="form" onSubmit={e => { e.preventDefault(); send(`/users/${chosen.id}/status`, 'PATCH', { status: active ? 'INACTIVE' : 'ACTIVE', reason: reason.trim() }, active ? 'User disabled and logged out' : 'User enabled'); }}>
          <TF label={active ? 'Reason for disabling the user*' : 'Reason for enabling the user*'} value={reason} onChange={setReason} />
          <button className="secondary" disabled={!reason.trim()}>{active ? 'Disable user' : 'Enable user'}</button>
        </form>
      </>}
    </section>}

    <h3>Add a user</h3>
    <form className="form" onSubmit={create}>
      <TF label="User name*" value={nf.username} onChange={v => setNf({ ...nf, username: v })} />
      <TF label="Full name*" value={nf.fullName} onChange={v => setNf({ ...nf, fullName: v })} />
      <TF label="E-mail" type="email" value={nf.email} onChange={v => setNf({ ...nf, email: v })} />
      <TF label="Temporary password* (8 characters, a letter and a digit)" value={nf.password} onChange={v => setNf({ ...nf, password: v })} />
      <RolePicker value={nf.roles} onChange={roles => setNf({ ...nf, roles })} />
      <button className="primary">Add user</button>
    </form>
  </>;
}
