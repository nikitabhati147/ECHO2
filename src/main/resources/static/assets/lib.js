// Shared by both pages: building elements, calling the API, showing messages.

/** Creates an element. Text always goes in as text, never as HTML, so user content can't run code. */
export function el(tag, props = {}, ...children) {
  const node = document.createElement(tag);
  for (const [key, value] of Object.entries(props)) {
    if (key.startsWith('on')) node.addEventListener(key.slice(2), value);
    else if (key === 'class') node.className = value;
    else if (value === true) node.setAttribute(key, '');
    else if (value !== false && value != null) node.setAttribute(key, value);
  }
  node.append(...children.flat().filter((child) => child != null && child !== false));
  return node;
}

export const session = {
  get: () => JSON.parse(localStorage.getItem('echo.session') || 'null'),
  set: (value) => localStorage.setItem('echo.session', JSON.stringify(value)),
  clear: () => localStorage.removeItem('echo.session'),
};

export class ApiError extends Error {
  constructor(status, body) {
    super(body?.detail || 'Something went wrong. Please try again.');
    this.status = status;
    this.fields = body?.errors || {};
  }
}

export async function api(method, path, body) {
  // Logging in must work even while an old, expired token is still stored.
  const token = path.startsWith('/auth/') ? null : session.get()?.accessToken;
  const headers = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body) headers['Content-Type'] = 'application/json';
  let response;
  try {
    response = await fetch(`/api/v1${path}`, { method, headers, body: body && JSON.stringify(body) });
  } catch {
    throw new ApiError(0, { detail: "Can't reach Echo. Check your connection and try again." });
  }
  if (response.status === 401 && token) {
    // The login ran out. Forget it; anything public still works without it.
    session.clear();
    window.dispatchEvent(new Event('session-ended'));
    if (method === 'GET') return api(method, path);
    throw new ApiError(401, { detail: 'Your login has expired. Please log in again.' });
  }
  const text = await response.text();
  let data = null;
  try { data = text ? JSON.parse(text) : null; } catch { /* an error page that isn't JSON */ }
  if (!response.ok) throw new ApiError(response.status, data);
  return data;
}

let toastTimer;
export function toast(message) {
  const box = document.getElementById('toast');
  box.textContent = message;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => { box.textContent = ''; }, 5000);
}

let formCount = 0;

/** A form that shows the server's own validation messages next to the right field. */
export function form(fields, submitLabel, onSubmit) {
  const summary = el('p', { class: 'error', role: 'alert' });
  const button = el('button', { class: 'main' }, submitLabel);
  const errors = {};
  const formId = `form${++formCount}`; // two forms on one page may share field names
  const rows = fields.map(({ name, label, hint, tag = 'input', options, ...attributes }) => {
    errors[name] = el('span', { class: 'error', id: `${formId}-${name}-error` });
    const input = el(tag, { name, 'aria-describedby': `${formId}-${name}-error`, ...attributes },
      (options || []).map(([value, text]) => el('option', { value }, text)));
    return el('label', {}, label, hint && el('span', { class: 'hint' }, hint), input, errors[name]);
  });
  return el('form', {
    async onsubmit(event) {
      event.preventDefault();
      summary.textContent = '';
      Object.values(errors).forEach((node) => { node.textContent = ''; });
      button.disabled = true;
      try {
        await onSubmit(Object.fromEntries(new FormData(event.target)));
      } catch (error) {
        const known = Object.entries(error.fields || {}).filter(([name]) => errors[name]);
        known.forEach(([name, message]) => { errors[name].textContent = `${message[0].toUpperCase()}${message.slice(1)}.`; });
        if (!known.length) summary.textContent = error.message;
      } finally {
        button.disabled = false;
      }
    },
  }, rows, summary, el('div', {}, button));
}

export function when(iso) {
  return new Date(iso).toLocaleString(undefined, { day: 'numeric', month: 'short', hour: 'numeric', minute: '2-digit' });
}
