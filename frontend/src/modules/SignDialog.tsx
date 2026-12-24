import React, { useEffect, useRef, useState } from 'react';

export type Signing = { meaning: string; submit: (password: string) => Promise<any>; resolve: (result: any) => void; reject: (error: Error) => void };

/** Asks for the password before a signed action is sent; stays open after a wrong password. */
export default function SignDialog({ signing, signer, onDone }: { signing: Signing; signer: { fullName: string; username: string }; onDone: () => void }) {
  const box = useRef<HTMLDialogElement>(null);
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  useEffect(() => { box.current?.showModal(); }, []);

  const cancel = () => { if (busy) return; onDone(); signing.reject(Error('Cancelled: nothing was signed.')); };
  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true); setError('');
    try { const result = await signing.submit(password); onDone(); signing.resolve(result); }
    catch (x: any) {
      if (x.message.startsWith('Wrong password')) { setError(x.message); setPassword(''); setBusy(false); }
      else { onDone(); signing.reject(x); }
    }
  };

  return <dialog ref={box} className="sign-dialog" aria-labelledby="sign-title" onCancel={e => { e.preventDefault(); cancel(); }}>
    <form className="login-form" onSubmit={submit}>
      <h2 id="sign-title">{signing.meaning}</h2>
      <p>You sign as <strong>{signer.fullName}</strong>. Your name, the time and the reason are kept with the record.</p>
      <input type="text" name="username" autoComplete="username" value={signer.username} readOnly hidden />
      <label>Your password
        <input data-testid="sign-password" type="password" autoComplete="current-password" autoFocus value={password} onChange={e => setPassword(e.target.value)} />
      </label>
      {error && <div className="login-error" role="alert" data-testid="sign-error">{error}</div>}
      <div className="sign-dialog__buttons">
        <button type="button" className="chip-btn" onClick={cancel} disabled={busy}>Cancel</button>
        <button data-testid="sign-submit" className="primary" disabled={!password || busy}>Sign</button>
      </div>
    </form>
  </dialog>;
}
