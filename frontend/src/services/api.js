const API_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080';

export async function request(path, options = {}) {
  const token = localStorage.getItem('smartmail-token');
  const response = await fetch(`${API_URL}${path}`, {
    ...options,
    headers: {
      ...(options.body ? { 'Content-Type': 'application/json' } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...options.headers,
    },
  });
  if (!response.ok) {
    let message = `Request failed (${response.status})`;
    try { message = (await response.json()).message || message; } catch { /* Response may not be JSON. */ }
    if (response.status === 401) {
      localStorage.removeItem('smartmail-token');
      localStorage.removeItem('smartmail-user');
      window.dispatchEvent(new Event('smartmail:logout'));
    }
    throw new Error(message);
  }
  if (response.status === 204 || response.headers.get('content-length') === '0') return null;
  return response.json();
}

export const json = (method, body) => ({ method, body: JSON.stringify(body) });
