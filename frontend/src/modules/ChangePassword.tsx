import React, { useState } from 'react';
import { AuthUser } from '../Login';
import { Api } from '../ui';

/** Full page after a login with a password that an administrator set; embedded when a user changes it freely. */
export default function ChangePassword({ api, user, onChanged, onCancel, embedded = false }: {
  api: Api; user: AuthUser; onChanged: (u: AuthUser) => void; onCancel?: () => void; embedded?: boolean;
}) {
  const [f, setF] = useState({ current: '', next: '', repeat: '' });
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (f.next !== f.repeat) { setError('The two new passwords are not the same.'); return; }
    setBusy(true); setError('');
    try {
      const u: AuthUser = await api('/auth/change-password', { method: 'POST', body: JSON.stringify({ currentPassword: f.current, newPassword: f.next }) });
      setF({ current: '', next: '', repeat: '' }); setBusy(false);
      onChanged(u);
    } catch (x: any) { setError(x.message); setBusy(false); }
  };
  const field = (label: string, name: keyof typeof f, testId: string, autoComplete: string) => <label>{label}
    <input data-testid={testId} type="password" autoComplete={autoComplete} required value={f[name]} onChange={e => setF({ ...f, [name]: e.target.value })} />
  </label>;

  const form = <>
    <h2>{embedded ? 'Change your password' : 'Choose your own password'}</h2>
    <p className="subtitle">{embedded ? 'All your other sessions are logged out.' : `Welcome, ${user.fullName}. An administrator set your password, so replace it before you go on.`} You also type it to sign records.</p>
    <form className="login-form" onSubmit={submit}>
      <input type="text" name="username" autoComplete="username" value={user.username} readOnly hidden />
      {field('Current password', 'current', 'pw-current', 'current-password')}
      {field('New password (at least 8 characters, a letter and a digit)', 'next', 'pw-new', 'new-password')}
      {field('New password again', 'repeat', 'pw-repeat', 'new-password')}
      {error && <div className="login-error" role="alert">{error}</div>}
      <button data-testid="pw-submit" className="primary" disabled={busy}>Change password</button>
      {onCancel && <button type="button" className="chip-btn" onClick={onCancel}>Log out</button>}
    </form>
  </>;
  return embedded ? <div className="password-card">{form}</div>
    : <div className="login-page"><div className="login-card"><div className="login-card__body">{form}</div></div></div>;
}
