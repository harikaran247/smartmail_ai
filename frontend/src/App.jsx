import React, { useCallback, useEffect, useRef, useState } from 'react';
import {
  Archive, BarChart3, ChevronDown, CircleHelp, Inbox, LoaderCircle, LogOut, Mail, Menu, Plus,
  RefreshCw, Search, Settings, Shield, Sparkles, Star, Unlink, Users, X, ChevronLeft, ChevronRight
} from 'lucide-react';
import { json, request } from './services/api.js';
import EmailForm from './components/EmailForm.jsx';
import EmailDetail from './components/EmailDetail.jsx';
import EmailList from './components/EmailList.jsx';

const categories = ['WORK', 'PERSONAL', 'PROMOTIONS', 'FINANCE', 'IMPORTANT', 'OTHER'];
const initialUser = () => { try { return JSON.parse(localStorage.getItem('smartmail-user')); } catch { return null; } };

function GoogleIcon() {
  return (
    <svg width="17" height="17" viewBox="0 0 24 24" aria-hidden="true">
      <path fill="#4285F4" d="M23.745 12.27c0-.7-.06-1.4-.19-2.07H12v4.51h6.6c-.29 1.52-1.14 2.82-2.4 3.68v3.05h3.88c2.27-2.09 3.665-5.17 3.665-9.17Z" />
      <path fill="#34A853" d="M12 24c3.24 0 5.95-1.08 7.93-2.91l-3.88-3.05c-1.08.72-2.45 1.16-4.05 1.16-3.12 0-5.77-2.11-6.72-4.96H1.29v3.14C3.26 21.3 7.31 24 12 24Z" />
      <path fill="#FBBC05" d="M5.28 14.24c-.24-.72-.38-1.49-.38-2.24s.14-1.52.38-2.24V6.62H1.29C.47 8.24 0 10.06 0 12s.47 3.76 1.29 5.38l3.99-3.14Z" />
      <path fill="#EA4335" d="M12 4.75c1.77 0 3.35.61 4.6 1.8l3.42-3.42C17.95 1.19 15.24 0 12 0 7.31 0 3.26 2.7 1.29 6.62l3.99 3.14c.95-2.85 3.6-4.96 6.72-4.96Z" />
    </svg>
  );
}

function AuthScreen({ onAuth, initialError }) {
  const [register, setRegister] = useState(false);
  const [form, setForm] = useState({ name: '', email: '', password: '' });
  const [error, setError] = useState(initialError || '');
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (initialError) setError(initialError);
  }, [initialError]);

  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setError('');
    try {
      const result = await request(`/api/auth/${register ? 'register' : 'login'}`, json('POST', form));
      onAuth(result);
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  async function continueWithGoogle() {
    setBusy(true);
    setError('');
    try {
      const { url } = await request('/api/auth/google/url');
      window.location.href = url;
    } catch (err) {
      setError(err.message);
      setBusy(false);
    }
  }

  return (
    <main className="auth-page">
      <div className="auth-brand"><div className="brand-mark"><Mail size={21} /></div><span>SmartMail<span className="brand-ai"> AI</span></span></div>
      <section className="auth-card">
        <div className="auth-badge"><Sparkles size={15} /> Your inbox, intelligently organized</div>
        <h1>{register ? 'Create your account' : 'Welcome back'}</h1>
        <p className="muted">{register ? 'Start making email feel manageable.' : 'Sign in to pick up where you left off.'}</p>

        <button type="button" className="button google-btn full" disabled={busy} onClick={continueWithGoogle}>
          <GoogleIcon /> Continue with Google
        </button>
        <div className="auth-divider"><span>or continue with email</span></div>

        <form onSubmit={submit} className="auth-form">
          {register && <label>Full name<input required maxLength="120" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} placeholder="Alex Morgan" /></label>}
          <label>Email address<input type="email" required value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} placeholder="you@example.com" /></label>
          <label>Password<input type="password" required minLength={register ? 8 : 1} value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} placeholder={register ? 'At least 8 characters' : 'Your password'} /></label>
          {register && <label>Administrator setup key (administrators only)<input type="password" maxLength="200" value={form.adminBootstrapKey || ''} onChange={(e) => setForm({ ...form, adminBootstrapKey: e.target.value })} placeholder="Leave blank for a regular account" /></label>}
          {error && <div className="alert">{error}</div>}
          <button className="button primary full" disabled={busy}>{busy ? 'Please wait…' : register ? 'Create account' : 'Sign in'}</button>
        </form>
        <p className="auth-switch">{register ? 'Already have an account?' : 'New to SmartMail?'} <button type="button" onClick={() => { setRegister(!register); setError(''); }}>{register ? 'Sign in' : 'Create an account'}</button></p>
        <p className="auth-privacy">Your email data stays private to your account.</p>
      </section>
      <div className="auth-footer">Designed for a calmer inbox <span>·</span> AI-powered organization</div>
    </main>
  );
}

function Sidebar({ active, setActive, user, open, onClose, onLogout }) {
  const folders = [{ id: 'inbox', label: 'Inbox', icon: Inbox }, { id: 'starred', label: 'Starred', icon: Star }, { id: 'archive', label: 'All mail', icon: Archive }];
  return (
    <>
      <div className={`sidebar-scrim ${open ? 'visible' : ''}`} onClick={onClose} />
      <aside className={`sidebar ${open ? 'sidebar-open' : ''}`}>
        <button className="side-close icon-btn" onClick={onClose}><X size={19} /></button>
        <div className="brand"><div className="brand-mark"><Mail size={20} /></div><span>SmartMail<span className="brand-ai"> AI</span></span></div>
        <button className="compose-button" onClick={() => { setActive('compose'); onClose(); }}><Plus size={18} /> Compose email</button>
        <div className="nav-label">MAILBOX</div>
        <nav className="side-nav">
          {folders.map(({ id, label, icon: Icon }) => (
            <button key={id} className={`nav-item ${active === id ? 'active' : ''}`} onClick={() => { setActive(id); onClose(); }}>
              <Icon size={18} />{label}
            </button>
          ))}
        </nav>
        <div className="nav-label category-label">AI CATEGORIES</div>
        <nav className="side-nav category-nav">
          {categories.map((category, i) => (
            <button key={category} className={`nav-item category-item ${active === category ? 'active' : ''}`} onClick={() => { setActive(category); onClose(); }}>
              <i className={`category-dot dot-${i}`} />{category.charAt(0) + category.slice(1).toLowerCase()}
            </button>
          ))}
        </nav>
        {user?.role === 'ADMIN' && (
          <>
            <div className="nav-label category-label">MANAGEMENT</div>
            <button className={`nav-item admin-nav ${active === 'admin' ? 'active' : ''}`} onClick={() => { setActive('admin'); onClose(); }}>
              <Shield size={17} /> Admin dashboard
            </button>
          </>
        )}
        <div className="sidebar-bottom">
          <button className={`nav-item ${active === 'settings' ? 'active' : ''}`} onClick={() => { setActive('settings'); onClose(); }}><Settings size={17} /> Settings</button>
          <button className={`nav-item ${active === 'help' ? 'active' : ''}`} onClick={() => { setActive('help'); onClose(); }}><CircleHelp size={17} /> Help & feedback</button>
          <div className="profile" onClick={onLogout} title="Sign out" role="button" tabIndex={0}>
            <div className="avatar profile-avatar">{user?.name?.slice(0, 1).toUpperCase()}</div>
            <div className="profile-copy"><strong>{user?.name}</strong><span>{user?.email}</span></div>
            <LogOut size={15} />
          </div>
        </div>
      </aside>
    </>
  );
}

function Dashboard({ dashboard, gmailStatus }) {
  const stats = [
    { label: 'Total emails', value: dashboard?.total || 0, icon: Mail, accent: 'blue' },
    { label: 'Unread', value: dashboard?.unread || 0, icon: Inbox, accent: 'violet' },
    { label: 'Starred', value: dashboard?.starred || 0, icon: Star, accent: 'amber' },
    { label: 'Read', value: dashboard?.read || 0, icon: BarChart3, accent: 'green' },
  ];
  const isSyncing = gmailStatus?.syncStatus === 'SYNCING';
  return (
    <section className="dashboard">
      <div className="section-title">
        <div><span className="eyebrow">OVERVIEW</span><h2>Your inbox at a glance</h2></div>
        <span className="updated-note">
          <span className={`online-dot ${isSyncing ? 'syncing-dot' : ''}`} />
          {isSyncing ? 'Syncing Gmail…' : gmailStatus?.connected ? `Synced · ${gmailStatus.googleEmail}` : 'Live overview'}
        </span>
      </div>
      <div className="stats-grid">
        {stats.map(({ label, value, icon: Icon, accent }) => (
          <article className="stat-card" key={label}>
            <div className={`stat-icon ${accent}`}><Icon size={18} /></div>
            <span className="stat-label">{label}</span>
            <strong>{value}</strong>
            <span className="stat-caption">{label === 'Total emails' ? 'Across your inbox' : 'In your mailbox'}</span>
          </article>
        ))}
      </div>
      <div className="category-card">
        <div className="card-title"><div><h3>Email categories</h3><p>Messages organized by Gemini AI</p></div><Sparkles size={18} /></div>
        <div className="category-stats">
          {categories.map((c, i) => (
            <div className="category-stat" key={c}>
              <i className={`category-dot dot-${i}`} />
              <span>{c[0] + c.slice(1).toLowerCase()}</span>
              <strong>{dashboard?.categories?.[c] || 0}</strong>
            </div>
          ))}
        </div>
      </div>
    </section>
  );
}

function GmailConnectionBar({ gmailStatus, syncing, onConnect, onDisconnect, onSync, onUpgradeScopes }) {
  if (!gmailStatus) return null;
  const isSyncing = syncing || gmailStatus.syncStatus === 'SYNCING';
  return (
    <div className="gmail-bar">
      {gmailStatus.connected ? (
        <>
          <div className="gmail-bar-info">
            <GoogleIcon />
            <div>
              <strong>{gmailStatus.googleEmail}</strong>
              <span>
                {isSyncing ? 'Synchronizing messages & categorizing with Gemini…'
                  : gmailStatus.lastSyncedAt ? `Last synced ${new Date(gmailStatus.lastSyncedAt).toLocaleString()}`
                    : 'Connected · Ready to sync'}
              </span>
            </div>
          </div>
          <div className="gmail-bar-actions">
            {(!gmailStatus.hasModifyScope || !gmailStatus.hasSendScope) && (
              <button type="button" className="button secondary compact" onClick={onUpgradeScopes}>
                Enable Gmail Actions
              </button>
            )}
            <button type="button" className="button secondary compact" disabled={isSyncing} onClick={() => onSync(false)}>
              {isSyncing ? <LoaderCircle size={14} className="spin" /> : <RefreshCw size={14} />}
              {isSyncing ? 'Syncing…' : 'Sync now'}
            </button>
            <button type="button" className="button secondary compact" onClick={onDisconnect}>
              <Unlink size={14} /> Disconnect
            </button>
          </div>
        </>
      ) : (
        <>
          <div className="gmail-bar-info">
            <GoogleIcon />
            <div>
              <strong>Gmail not connected</strong>
              <span>{gmailStatus.oauthConfigured ? 'Connect your Gmail account to synchronize real emails.' : 'Configure Google OAuth credentials in .env to enable Gmail sync.'}</span>
            </div>
          </div>
          <div className="gmail-bar-actions">
            <button type="button" className="button primary compact" disabled={!gmailStatus.oauthConfigured} onClick={onConnect}>
              Connect Gmail
            </button>
          </div>
        </>
      )}
    </div>
  );
}

function SettingsView({ user, gmailStatus, syncing, onConnect, onDisconnect, onSync, onUpgradeScopes }) {
  return (
    <section className="admin-view">
      <div className="section-title">
        <div><span className="eyebrow">PREFERENCES</span><h2>Account & Gmail Settings</h2><p className="muted">Manage your Google OAuth connection and synchronization permissions.</p></div>
      </div>
      <div className="users-card" style={{ marginBottom: 16 }}>
        <h3>Account</h3>
        <p className="muted" style={{ fontSize: 12 }}>Signed in as <strong>{user.name}</strong> ({user.email}) · Role: {user.role}</p>
      </div>
      <div className="users-card">
        <h3>Gmail Synchronization</h3>
        <GmailConnectionBar
          gmailStatus={gmailStatus}
          syncing={syncing}
          onConnect={onConnect}
          onDisconnect={onDisconnect}
          onSync={onSync}
          onUpgradeScopes={onUpgradeScopes}
        />
        {gmailStatus?.connected && (
          <div className="scope-pills">
            <span className="tag">Read mail: Granted</span>
            <span className={`tag ${gmailStatus.hasModifyScope ? '' : 'tag-muted'}`}>
              Modify labels / Archive / Delete: {gmailStatus.hasModifyScope ? 'Granted' : 'Not granted'}
            </span>
            <span className={`tag ${gmailStatus.hasSendScope ? '' : 'tag-muted'}`}>
              Send replies: {gmailStatus.hasSendScope ? 'Granted' : 'Not granted'}
            </span>
            <span className={`tag ${gmailStatus.pubsubConfigured ? '' : 'tag-muted'}`}>
              Pub/Sub Push: {gmailStatus.pubsubConfigured ? 'Configured' : 'Fallback polling'}
            </span>
          </div>
        )}
        {gmailStatus?.lastError && <div className="alert" style={{ marginTop: 12 }}>{gmailStatus.lastError}</div>}
      </div>
    </section>
  );
}

function HelpView() {
  return (
    <section className="admin-view">
      <div className="section-title">
        <div><span className="eyebrow">GUIDE</span><h2>Help & Shortcuts</h2><p className="muted">How SmartMail AI works with Gmail and Gemini.</p></div>
      </div>
      <div className="users-card">
        <h3>Tips</h3>
        <ul className="help-list">
          <li>Press <code>⌘ K</code> (or <code>Ctrl + K</code>) to jump to search across all synchronized emails.</li>
          <li>Emails fetched from Gmail are automatically categorized by Gemini without altering the original message.</li>
          <li>AI-generated replies always stay as editable drafts until you explicitly click <strong>Send via Gmail</strong>.</li>
        </ul>
      </div>
    </section>
  );
}

function AdminView() {
  const [users, setUsers] = useState([]);
  const [stats, setStats] = useState({});
  const [error, setError] = useState('');
  const load = useCallback(async () => {
    try {
      const [u, s] = await Promise.all([request('/api/admin/users'), request('/api/admin/stats')]);
      setUsers(u); setStats(s);
    } catch (e) { setError(e.message); }
  }, []);
  useEffect(() => { load(); }, [load]);
  async function toggle(user) {
    try { await request(`/api/admin/users/${user.id}/enabled`, json('PATCH', { enabled: !user.enabled })); load(); }
    catch (e) { setError(e.message); }
  }
  return (
    <section className="admin-view">
      <div className="section-title"><div><span className="eyebrow">ADMINISTRATION</span><h2>Admin dashboard</h2><p className="muted">Manage accounts and review application totals.</p></div><div className="admin-icon"><Users size={20} /></div></div>
      {error && <div className="alert">{error}</div>}
      <div className="stats-grid admin-stats">
        <article className="stat-card"><span className="stat-label">Registered users</span><strong>{stats.users || 0}</strong></article>
        <article className="stat-card"><span className="stat-label">Stored emails</span><strong>{stats.emails || 0}</strong></article>
      </div>
      <div className="users-card">
        <h3>Registered users</h3>
        <div className="table-scroll">
          <table>
            <thead><tr><th>User</th><th>Role</th><th>Joined</th><th>Status</th><th>Action</th></tr></thead>
            <tbody>
              {users.map((u) => (
                <tr key={u.id}>
                  <td><strong>{u.name}</strong><span className="table-email">{u.email}</span></td>
                  <td>{u.role}</td>
                  <td>{new Date(u.createdAt).toLocaleDateString()}</td>
                  <td><span className={`status ${u.enabled ? 'enabled' : 'disabled'}`}>{u.enabled ? 'Active' : 'Disabled'}</span></td>
                  <td><button className="text-button" disabled={u.role === 'ADMIN'} onClick={() => toggle(u)}>{u.enabled ? 'Disable' : 'Enable'}</button></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </section>
  );
}

export default function App() {
  const [user, setUser] = useState(initialUser);
  const [active, setActive] = useState('inbox');
  const [emails, setEmails] = useState([]);
  const [pageInfo, setPageInfo] = useState({ page: 0, size: 25, totalElements: 0, totalPages: 0 });
  const [dashboard, setDashboard] = useState(null);
  const [gmailStatus, setGmailStatus] = useState(null);
  const [syncing, setSyncing] = useState(false);
  const [selected, setSelected] = useState(null);
  const [formOpen, setFormOpen] = useState(false);
  const [editing, setEditing] = useState(null);
  const [query, setQuery] = useState('');
  const [filter, setFilter] = useState('all');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [authError, setAuthError] = useState('');
  const [mobileOpen, setMobileOpen] = useState(false);
  const searchInputRef = useRef(null);

  const auth = useCallback((result) => {
    localStorage.setItem('smartmail-token', result.token);
    const profile = { name: result.name, email: result.email, role: result.role };
    localStorage.setItem('smartmail-user', JSON.stringify(profile));
    setUser(profile);
  }, []);

  const logout = useCallback(() => {
    localStorage.removeItem('smartmail-token');
    localStorage.removeItem('smartmail-user');
    setUser(null);
    setSelected(null);
    setGmailStatus(null);
  }, []);

  useEffect(() => {
    window.addEventListener('smartmail:logout', logout);
    return () => window.removeEventListener('smartmail:logout', logout);
  }, [logout]);

  // Handle Google OAuth callback params
  useEffect(() => {
    const params = new URLSearchParams(window.location.search);
    const oauthCode = params.get('oauth_code');
    const oauthError = params.get('oauth_error');
    const gmailConnected = params.get('gmail_connected');

    if (oauthCode || oauthError || gmailConnected) {
      window.history.replaceState({}, document.title, window.location.pathname);
    }
    if (oauthError) {
      if (user) setError(oauthError);
      else setAuthError(oauthError);
    } else if (oauthCode) {
      request('/api/auth/google/exchange', json('POST', { code: oauthCode }))
        .then((res) => auth(res))
        .catch((err) => setAuthError(err.message));
    }
  }, [auth, user]);

  // Cmd/Ctrl+K search shortcut
  useEffect(() => {
    function onKeyDown(e) {
      if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        searchInputRef.current?.focus();
      }
    }
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, []);

  const load = useCallback(async (targetPage = pageInfo.page) => {
    if (!user) return;
    setLoading(true);
    setError('');
    try {
      const params = new URLSearchParams();
      params.set('page', String(targetPage));
      params.set('size', String(pageInfo.size));
      if (query.trim()) params.set('q', query.trim());
      if (active === 'inbox') params.set('box', 'inbox');
      else if (active === 'starred') params.set('box', 'starred');
      else if (active === 'archive') params.set('box', 'all');
      else if (!['admin', 'compose', 'settings', 'help'].includes(active)) {
        params.set('category', active);
      }
      if (filter === 'unread') params.set('read', 'false');
      if (filter === 'read') params.set('read', 'true');

      const [paged, stats, gStatus] = await Promise.all([
        request(`/api/emails?${params}`),
        request('/api/dashboard'),
        request('/api/gmail/status'),
      ]);
      setEmails(paged.items || []);
      setPageInfo({
        page: paged.page ?? 0,
        size: paged.size ?? 25,
        totalElements: paged.totalElements ?? 0,
        totalPages: paged.totalPages ?? 0,
      });
      setDashboard(stats);
      setGmailStatus(gStatus);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }, [user, query, active, filter, pageInfo.page, pageInfo.size]);

  useEffect(() => {
    setPageInfo((p) => (p.page === 0 ? p : { ...p, page: 0 }));
  }, [query, active, filter]);

  useEffect(() => {
    const timer = setTimeout(() => load(pageInfo.page), 220);
    return () => clearTimeout(timer);
  }, [load, pageInfo.page]);

  // Poll status while background Gmail initial sync is running
  useEffect(() => {
    if (!user || gmailStatus?.syncStatus !== 'SYNCING') return;
    const interval = setInterval(async () => {
      try {
        const gStatus = await request('/api/gmail/status');
        setGmailStatus(gStatus);
        if (gStatus.syncStatus !== 'SYNCING') {
          await load(0);
        }
      } catch { /* ignore transient poll failure */ }
    }, 2500);
    return () => clearInterval(interval);
  }, [user, gmailStatus?.syncStatus, load]);

  useEffect(() => {
    if (active === 'compose') {
      setEditing(null);
      setFormOpen(true);
      setActive('inbox');
    }
  }, [active]);

  async function startConnect(includeActions = false) {
    try {
      const { url } = await request(`/api/gmail/connect/url?includeActions=${includeActions}`);
      window.location.href = url;
    } catch (err) {
      setError(err.message);
    }
  }

  async function disconnectGmail() {
    if (!window.confirm('Disconnect your Gmail account? Already synced emails will remain until deleted.')) return;
    try {
      await request('/api/gmail/disconnect', { method: 'POST' });
      await load(0);
    } catch (err) {
      setError(err.message);
    }
  }

  async function syncNow(loadMore = false) {
    setSyncing(true);
    setError('');
    try {
      await request(`/api/gmail/sync?loadMore=${loadMore}`, { method: 'POST' });
      await load(0);
    } catch (err) {
      setError(err.message);
    } finally {
      setSyncing(false);
    }
  }

  async function saveEmail(data) {
    const saved = await request(editing ? `/api/emails/${editing.id}` : '/api/emails', json(editing ? 'PUT' : 'POST', data));
    setFormOpen(false);
    setEditing(null);
    setSelected(saved);
    await load(0);
  }

  async function updateEmail(action, value) {
    try {
      const result = await request(`/api/emails/${selected.id}/${action}`, json('PATCH', { value }));
      setSelected(result);
      setEmails((list) => list.map((e) => (e.id === result.id ? result : e)));
      await load(pageInfo.page);
    } catch (err) {
      setError(err.message);
    }
  }

  async function deleteEmail() {
    if (!window.confirm('Delete this email? If synced with Gmail, it will be moved to Gmail Trash.')) return;
    try {
      await request(`/api/emails/${selected.id}`, { method: 'DELETE' });
      setSelected(null);
      await load(pageInfo.page);
    } catch (err) {
      setError(err.message);
    }
  }

  async function ai(action, tone) {
    const params = tone ? `?tone=${encodeURIComponent(tone)}` : '';
    const result = await request(`/api/emails/${selected.id}/ai/${action}${params}`, { method: 'POST' });
    if (action === 'categorize' || action === 'priority') {
      const refreshed = await request(`/api/emails/${selected.id}`);
      setSelected(refreshed);
      setEmails((list) => list.map((e) => (e.id === refreshed.id ? refreshed : e)));
      await load(pageInfo.page);
    }
    return result;
  }

  async function sendReply(emailId, payload) {
    return request(`/api/emails/${emailId}/reply/send`, json('POST', payload));
  }

  async function updateEmailFromRow(email, read) {
    try {
      const changed = await request(`/api/emails/${email.id}/read`, json('PATCH', { value: read }));
      setEmails((list) => list.map((e) => (e.id === changed.id ? changed : e)));
      setSelected(changed);
      const stats = await request('/api/dashboard');
      setDashboard(stats);
    } catch (err) {
      setError(err.message);
    }
  }

  if (!user) return <AuthScreen onAuth={auth} initialError={authError} />;

  const breadcrumbLabel = active === 'inbox' ? 'Inbox'
    : active === 'starred' ? 'Starred'
      : active === 'archive' ? 'All mail'
        : active === 'admin' ? 'Admin'
          : active === 'settings' ? 'Settings'
            : active === 'help' ? 'Help'
              : active[0] + active.slice(1).toLowerCase();

  return (
    <div className="app-shell">
      <Sidebar active={active} setActive={setActive} user={user} open={mobileOpen} onClose={() => setMobileOpen(false)} onLogout={logout} />
      <main className="main-area">
        <header className="topbar">
          <button className="icon-btn mobile-menu" onClick={() => setMobileOpen(true)}><Menu size={20} /></button>
          <div className="breadcrumb"><span>Mail</span><b>/</b><strong>{breadcrumbLabel}</strong></div>
          <div className="topbar-right">
            <div className="searchbox">
              <Search size={16} />
              <input ref={searchInputRef} aria-label="Search email" placeholder="Search emails..." value={query} onChange={(e) => setQuery(e.target.value)} />
              <kbd>⌘ K</kbd>
            </div>
            <button className="avatar user-menu" title={`${user.name} · Sign out`} onClick={logout}>{user.name.slice(0, 1).toUpperCase()}</button>
          </div>
        </header>

        <div className="page-content">
          {error && (
            <div className="alert page-alert">
              <span>
                {error}
                {error.includes('INSUFFICIENT_GMAIL_SCOPE') && (
                  <button type="button" className="text-button" style={{ marginLeft: 8 }} onClick={() => startConnect(true)}>
                    Enable Gmail Actions
                  </button>
                )}
              </span>
              <button onClick={() => setError('')}><X size={15} /></button>
            </div>
          )}

          {active === 'admin' ? <AdminView />
            : active === 'settings' ? (
              <SettingsView
                user={user}
                gmailStatus={gmailStatus}
                syncing={syncing}
                onConnect={() => startConnect(false)}
                onDisconnect={disconnectGmail}
                onSync={syncNow}
                onUpgradeScopes={() => startConnect(true)}
              />
            ) : active === 'help' ? <HelpView />
              : (
                <>
                  <GmailConnectionBar
                    gmailStatus={gmailStatus}
                    syncing={syncing}
                    onConnect={() => startConnect(false)}
                    onDisconnect={disconnectGmail}
                    onSync={syncNow}
                    onUpgradeScopes={() => startConnect(true)}
                  />
                  <Dashboard dashboard={dashboard} gmailStatus={gmailStatus} />
                  <section className="inbox-section">
                    <div className="inbox-heading">
                      <div>
                        <span className="eyebrow">YOUR MAIL</span>
                        <h2>{active === 'starred' ? 'Starred emails' : active === 'archive' ? 'All mail' : active === 'inbox' ? 'Inbox' : active[0] + active.slice(1).toLowerCase()}</h2>
                      </div>
                      <div className="inbox-controls">
                        <select value={filter} onChange={(e) => setFilter(e.target.value)} aria-label="Filter emails">
                          <option value="all">All messages</option>
                          <option value="unread">Unread</option>
                          <option value="read">Read</option>
                        </select>
                        {gmailStatus?.connected && (
                          <button type="button" className="button secondary compact" disabled={syncing} onClick={() => syncNow(true)}>
                            Load older
                          </button>
                        )}
                        <button className="button primary compact" onClick={() => { setEditing(null); setFormOpen(true); }}><Plus size={16} /> Add email</button>
                      </div>
                    </div>
                    <div className="inbox-card">
                      <EmailList
                        emails={emails}
                        selectedId={selected?.id}
                        onSelect={async (e) => {
                          try {
                            const full = await request(`/api/emails/${e.id}`);
                            setSelected(full);
                            if (!full.read && (!full.gmailMessageId || gmailStatus?.hasModifyScope)) {
                              await updateEmailFromRow(full, true);
                            }
                          } catch (err) { setError(err.message); }
                        }}
                        onStar={async (e) => {
                          try {
                            const updated = await request(`/api/emails/${e.id}/star`, json('PATCH', { value: !e.starred }));
                            setEmails((list) => list.map((item) => (item.id === updated.id ? updated : item)));
                            const stats = await request('/api/dashboard');
                            setDashboard(stats);
                          } catch (err) { setError(err.message); }
                        }}
                        loading={loading}
                      />
                    </div>
                    {pageInfo.totalPages > 1 && (
                      <div className="pagination-bar">
                        <button className="button secondary compact" disabled={pageInfo.page <= 0} onClick={() => setPageInfo((p) => ({ ...p, page: p.page - 1 }))}>
                          <ChevronLeft size={14} /> Previous
                        </button>
                        <span>Page {pageInfo.page + 1} of {pageInfo.totalPages} ({pageInfo.totalElements} emails)</span>
                        <button className="button secondary compact" disabled={pageInfo.page + 1 >= pageInfo.totalPages} onClick={() => setPageInfo((p) => ({ ...p, page: p.page + 1 }))}>
                          Next <ChevronRight size={14} />
                        </button>
                      </div>
                    )}
                  </section>
                  {selected && (
                    <div className="detail-overlay">
                      <div className="detail-drawer">
                        <button className="drawer-close icon-btn" onClick={() => setSelected(null)}><X size={19} /></button>
                        <EmailDetail
                          key={selected.id}
                          email={selected}
                          gmailStatus={gmailStatus}
                          onBack={() => setSelected(null)}
                          onUpdate={updateEmail}
                          onEdit={() => { setEditing(selected); setFormOpen(true); }}
                          onDelete={deleteEmail}
                          onAi={ai}
                          onSendReply={sendReply}
                          onUpgradeScopes={() => startConnect(true)}
                        />
                      </div>
                    </div>
                  )}
                </>
              )}
        </div>
      </main>
      {formOpen && <EmailForm email={editing} onClose={() => { setFormOpen(false); setEditing(null); }} onSave={saveEmail} />}
    </div>
  );
}
