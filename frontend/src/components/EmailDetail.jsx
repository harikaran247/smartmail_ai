import React, { useMemo, useState } from 'react';
import DOMPurify from 'dompurify';
import { Archive, ArchiveRestore, ArrowLeft, Check, Copy, LoaderCircle, Paperclip, Pencil, Send, Sparkles, Star, Trash2 } from 'lucide-react';

function formatBytes(bytes) {
  if (!bytes) return '0 B';
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

export default function EmailDetail({ email, gmailStatus, onBack, onUpdate, onEdit, onDelete, onAi, onSendReply, onUpgradeScopes }) {
  const [result, setResult] = useState(null);
  const [busy, setBusy] = useState('');
  const [tone, setTone] = useState('professional');
  const [copied, setCopied] = useState(false);
  const [replySubject, setReplySubject] = useState(email.subject?.toLowerCase().startsWith('re:') ? email.subject : `Re: ${email.subject || ''}`);
  const [replyText, setReplyText] = useState('');
  const [sendStatus, setSendStatus] = useState(null);
  const [sending, setSending] = useState(false);
  const [showPlainText, setShowPlainText] = useState(false);

  const sanitizedHtml = useMemo(() => {
    if (!email.bodyHtml) return '';
    return DOMPurify.sanitize(email.bodyHtml, {
      USE_PROFILES: { html: true },
      FORBID_TAGS: ['script', 'style', 'iframe', 'object', 'embed', 'form'],
      FORBID_ATTR: ['onerror', 'onload', 'onclick', 'onmouseover'],
    });
  }, [email.bodyHtml]);

  async function run(action) {
    setBusy(action);
    setResult(null);
    setSendStatus(null);
    try {
      const data = await onAi(action, action === 'reply' ? tone : undefined);
      setResult({ action, data });
      if (action === 'reply' && data?.reply) {
        setReplyText(data.reply);
      }
    } catch (e) {
      setResult({ error: e.message });
    } finally {
      setBusy('');
    }
  }

  async function copy() {
    const text = result?.action === 'reply' ? replyText : (result?.data?.summary || '');
    await navigator.clipboard.writeText(text);
    setCopied(true);
    setTimeout(() => setCopied(false), 1500);
  }

  async function handleSendReply() {
    if (!replyText.trim()) return;
    setSending(true);
    setSendStatus(null);
    try {
      await onSendReply(email.id, { subject: replySubject, body: replyText });
      setSendStatus({ ok: true, message: 'Reply sent via Gmail.' });
    } catch (e) {
      setSendStatus({ ok: false, message: e.message });
    } finally {
      setSending(false);
    }
  }

  const date = new Date(email.receivedAt).toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' });
  const needsScopeUpgrade = sendStatus && !sendStatus.ok && sendStatus.message?.includes('INSUFFICIENT_GMAIL_SCOPE');

  return (
    <section className="detail-view">
      <div className="detail-toolbar">
        <button className="text-button" onClick={onBack}><ArrowLeft size={17} /> Back to inbox</button>
        <div className="toolbar-actions">
          <button className={`icon-btn ${email.starred ? 'starred' : ''}`} title={email.starred ? 'Unstar email' : 'Star email'} onClick={() => onUpdate('star', !email.starred)}>
            <Star size={18} fill={email.starred ? 'currentColor' : 'none'} />
          </button>
          <button className="icon-btn" title={email.archived ? 'Move to Inbox' : 'Archive email'} onClick={() => onUpdate('archive', !email.archived)}>
            {email.archived ? <ArchiveRestore size={17} /> : <Archive size={17} />}
          </button>
          {!email.gmailMessageId && (
            <button className="icon-btn" title="Edit email" onClick={onEdit}><Pencil size={17} /></button>
          )}
          <button className="icon-btn danger-icon" title="Delete email" onClick={onDelete}><Trash2 size={17} /></button>
        </div>
      </div>

      <article className="message-card">
        <div className="message-head">
          <div className="avatar">{(email.sender || '?').slice(0, 1).toUpperCase()}</div>
          <div className="sender-info">
            <strong>{email.sender}</strong>
            <span>to {email.recipient} · {date}</span>
          </div>
        </div>
        <h1 className="message-subject">{email.subject}</h1>
        <div className="message-tags">
          {email.category && <span className="tag">{email.category}</span>}
          {email.priority && <span className={`tag priority-${email.priority.toLowerCase()}`}>{email.priority} priority</span>}
          <span className={`tag ${email.read ? 'tag-read' : 'tag-unread'}`}>{email.read ? 'Read' : 'Unread'}</span>
          {email.archived && <span className="tag">Archived</span>}
        </div>

        {email.bodyHtml && (
          <div className="body-mode-toggle">
            <button type="button" className="text-button" onClick={() => setShowPlainText(!showPlainText)}>
              {showPlainText ? 'View formatted HTML' : 'View plain text'}
            </button>
          </div>
        )}

        {email.bodyHtml && !showPlainText ? (
          <div className="message-body message-html-body" dangerouslySetInnerHTML={{ __html: sanitizedHtml }} />
        ) : (
          <div className="message-body">{email.body}</div>
        )}

        {email.attachments?.length > 0 && (
          <div className="attachments-box">
            <strong><Paperclip size={14} /> Attachments ({email.attachments.length})</strong>
            <div className="attachments-list">
              {email.attachments.map((att) => (
                <div className="attachment-chip" key={att.id}>
                  <span>{att.filename}</span>
                  <small>{att.mimeType} · {formatBytes(att.sizeBytes)}</small>
                </div>
              ))}
            </div>
          </div>
        )}

        <div className="message-bottom">
          <button className="text-button" onClick={() => onUpdate('read', !email.read)}>
            {email.read ? 'Mark unread' : <><Check size={16} /> Mark as read</>}
          </button>
          <span>{email.gmailMessageId ? 'Synced with Gmail' : 'Original message is preserved'}</span>
        </div>
      </article>

      <section className="ai-panel">
        <div className="ai-heading">
          <div className="ai-icon"><Sparkles size={18} /></div>
          <div><h2>SmartMail AI</h2><p>AI assistance for this message</p></div>
        </div>
        <div className="ai-actions">
          <button className="button ai-button" disabled={!!busy} onClick={() => run('summarize')}><Sparkles size={15} /> Summarize</button>
          <button className="button ai-button" disabled={!!busy} onClick={() => run('categorize')}>Categorize</button>
          <button className="button ai-button" disabled={!!busy} onClick={() => run('priority')}>Check priority</button>
          <div className="reply-controls">
            <select aria-label="Reply tone" value={tone} onChange={(e) => setTone(e.target.value)}>
              <option value="professional">Professional</option>
              <option value="friendly">Friendly</option>
              <option value="formal">Formal</option>
            </select>
            <button className="button ai-button" disabled={!!busy} onClick={() => run('reply')}>Draft reply</button>
          </div>
        </div>
        {busy && <div className="loading-inline"><LoaderCircle className="spin" size={17} /> Working on it…</div>}
        {result?.error && <div className="alert">{result.error}</div>}
        {result?.data && (
          <div className="ai-result">
            <div className="result-header">
              <strong>
                {result.action === 'reply' ? 'Reply draft'
                  : result.action === 'summarize' ? 'Email summary'
                    : result.action === 'priority' ? 'Priority assessment' : 'Suggested category'}
              </strong>
              {(result.data.reply || result.data.summary) && (
                <button className="text-button" onClick={copy}><Copy size={14} />{copied ? 'Copied' : 'Copy'}</button>
              )}
            </div>
            {result.action === 'reply' && (
              <>
                <p className="draft-note">Draft only — review and edit before sending. Nothing is sent automatically.</p>
                <input
                  className="reply-subject-input"
                  aria-label="Reply subject"
                  value={replySubject}
                  onChange={(e) => setReplySubject(e.target.value)}
                />
                <textarea
                  className="reply-draft"
                  aria-label="Editable generated reply"
                  value={replyText}
                  onChange={(e) => setReplyText(e.target.value)}
                />
                {email.gmailMessageId && gmailStatus?.connected && (
                  <div className="reply-send-row">
                    {gmailStatus.hasSendScope ? (
                      <button type="button" className="button primary compact" disabled={sending || !replyText.trim()} onClick={handleSendReply}>
                        <Send size={14} /> {sending ? 'Sending…' : 'Send via Gmail'}
                      </button>
                    ) : (
                      <button type="button" className="button secondary compact" onClick={onUpgradeScopes}>
                        Enable Gmail send permission
                      </button>
                    )}
                  </div>
                )}
                {sendStatus && (
                  <div className={`alert ${sendStatus.ok ? 'alert-success' : ''}`} style={{ marginTop: 8 }}>
                    {sendStatus.message}
                    {needsScopeUpgrade && (
                      <button type="button" className="text-button" onClick={onUpgradeScopes} style={{ marginLeft: 8 }}>
                        Grant permission
                      </button>
                    )}
                  </div>
                )}
              </>
            )}
            {result.action === 'summarize' && (
              <>
                <p>{result.data.summary}</p>
                {[['Important information', result.data.important_information], ['Deadlines', result.data.deadlines], ['Action items', result.data.action_items]].map(([heading, items]) => (
                  items?.length > 0 && (
                    <div className="result-list" key={heading}>
                      <strong>{heading}</strong>
                      <ul>{items.map((item, i) => <li key={i}>{item}</li>)}</ul>
                    </div>
                  )
                ))}
              </>
            )}
            {result.action === 'priority' && (
              <p><span className={`tag priority-${result.data.priority?.toLowerCase()}`}>{result.data.priority}</span> {result.data.reason}</p>
            )}
            {result.action === 'categorize' && (
              <p>Suggested category: <span className="tag">{result.data.category}</span></p>
            )}
          </div>
        )}
      </section>
    </section>
  );
}
