// All communication with the local server goes through here (relative URLs = loopback only).

async function request(path, options = {}) {
  let res;
  try {
    res = await fetch(path, options);
  } catch (cause) {
    const error = new Error('Could not reach the local server', { cause });
    error.network = true;
    throw error;
  }
  if (!res.ok) {
    let message = res.statusText;
    try { message = (await res.json()).error || message; } catch (_) { /* not JSON */ }
    throw new Error(message);
  }
  return res;
}

export async function getJson(path) {
  return (await request(path)).json();
}

export async function postJson(path, body) {
  const res = await request(path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
  return res.json();
}

export async function renderHtml(resume) {
  const res = await request('/api/render', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(resume),
  });
  return res.text();
}

export const validateText = (text) => postJson('/api/validate', JSON.parse(text));

export async function exportPdf(resume) {
  return request('/api/pdf', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(resume),
  });
}

export const health = () => getJson('/api/health');