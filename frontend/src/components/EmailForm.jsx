import React, { useState } from 'react';
import { X } from 'lucide-react';

export default function EmailForm({ email, onClose, onSave }) {
  const [form, setForm] = useState({
    sender: email?.sender || '', recipient: email?.recipient || '',
    subject: email?.subject || '', body: email?.body || '',
    receivedAt: email?.receivedAt || new Date().toISOString(),
  });
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);
  const update = (key) => (event) => setForm((value) => ({ ...value, [key]: event.target.value }));
  async function submit(event) {
    event.preventDefault(); setSaving(true); setError('');
    try { await onSave(form); onClose(); } catch (e) { setError(e.message); } finally { setSaving(false); }
  }
  return <div className="overlay" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
    <form className="dialog form-dialog" onSubmit={submit}>
      <div className="dialog-heading"><div><span className="eyebrow">EMAIL</span><h2>{email ? 'Edit message' : 'Add an email'}</h2></div><button className="icon-btn" type="button" onClick={onClose}><X size={19}/></button></div>
      <div className="form-grid">
        <label>From<input type="email" required maxLength="190" value={form.sender} onChange={update('sender')} placeholder="sender@example.com" /></label>
        <label>To<input type="email" required maxLength="190" value={form.recipient} onChange={update('recipient')} placeholder="you@example.com" /></label>
      </div>
      <label>Subject<input required maxLength="255" value={form.subject} onChange={update('subject')} placeholder="Email subject" /></label>
      <label>Message<textarea required maxLength="20000" rows="8" value={form.body} onChange={update('body')} placeholder="Write or paste the email content..." /></label>
      {error && <div className="alert">{error}</div>}
      <div className="form-actions"><button type="button" className="button secondary" onClick={onClose}>Cancel</button><button className="button primary" disabled={saving}>{saving ? 'Saving…' : 'Save email'}</button></div>
    </form>
  </div>;
}
