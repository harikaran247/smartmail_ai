import React from 'react';
import { Mail, Star, Inbox, Paperclip } from 'lucide-react';

export default function EmailList({ emails, selectedId, onSelect, onStar, loading }) {
  if (loading) return <div className="empty-state"><div className="empty-icon"><Mail /></div><h3>Loading your inbox</h3></div>;
  if (!emails.length) return <div className="empty-state"><div className="empty-icon"><Inbox /></div><h3>No emails found</h3><p>Try changing your search, sync Gmail, or add an email to get started.</p></div>;

  return (
    <div className="email-list">
      {emails.map((email) => (
        <article
          key={email.id}
          className={`email-row ${!email.read ? 'unread' : ''} ${selectedId === email.id ? 'selected' : ''}`}
          onClick={() => onSelect(email)}
        >
          <div className="avatar small">{(email.sender || '?').slice(0, 1).toUpperCase()}</div>
          <div className="email-row-main">
            <div className="row-first">
              <strong>{email.sender}</strong>
              <span className="row-meta">
                {email.hasAttachments && <Paperclip size={12} title="Has attachments" />}
                <time>{new Date(email.receivedAt).toLocaleDateString(undefined, { month: 'short', day: 'numeric' })}</time>
              </span>
            </div>
            <div className="row-subject">{email.subject}</div>
            <div className="row-preview">{email.snippet || email.body}</div>
            <div className="row-tags">
              {email.category && <span className="tag">{email.category}</span>}
              {email.priority === 'HIGH' && <span className="tag priority-high">High priority</span>}
              {email.gmailMessageId && <span className="tag tag-gmail">Gmail</span>}
            </div>
          </div>
          <button
            className={`icon-btn row-star ${email.starred ? 'starred' : ''}`}
            onClick={(event) => { event.stopPropagation(); onStar(email); }}
            title={email.starred ? 'Unstar' : 'Star'}
          >
            <Star size={17} fill={email.starred ? 'currentColor' : 'none'} />
          </button>
        </article>
      ))}
    </div>
  );
}
