// The single source of truth. state.resume has exactly the same shape as the server's Resume JSON,
// which is also the save-file format.

export const LIMITS = Object.freeze({ sections: 30, entries: 100, bullets: 50, links: 10, text: 10000 });

export const SECTION_TYPES = Object.freeze({
  summary: 'Summary',
  experience: 'Experience',
  education: 'Education',
  skills: 'Skills',
  projects: 'Projects',
  custom: 'Custom',
});

export const DEFAULT_ACCENT = '#2563eb';

export const newId = () => 'sec-' + Math.random().toString(36).slice(2, 10).padEnd(8, '0');

export function newEntry() {
  return { title: '', subtitle: '', location: '', startDate: '', endDate: '', url: '', description: '', bullets: [] };
}

export function newSection(type) {
  return {
    id: newId(),
    type,
    title: type === 'custom' ? 'Custom Section' : SECTION_TYPES[type],
    visible: true,
    entries: [newEntry()],
  };
}

export function blankResume() {
  return {
    version: 1,
    template: 'classic',
    profile: { fullName: '', headline: '', email: '', phone: '', location: '', links: [] },
    settings: { accentColor: DEFAULT_ACCENT, fontFamily: 'Inter', fontSize: 10 },
    sections: ['summary', 'experience', 'education', 'skills', 'projects'].map(newSection),
  };
}

export const state = { resume: blankResume(), dirty: false };

// ---------------------------------------------------------------- change events
const listeners = new Set();
export const subscribe = (fn) => { listeners.add(fn); };
const emit = (change) => listeners.forEach((fn) => fn(change));

/** Call after any edit. structural = true means the editor must be rebuilt. */
export function commit({ structural = false } = {}) {
  state.dirty = true;
  emit({ structural });
}

export function replaceResume(resume, { dirty = false } = {}) {
  ensureShape(resume);
  state.resume = resume;
  state.dirty = dirty;
  emit({ structural: true, replaced: true });
}

export function markSaved() {
  state.dirty = false;
  emit({ structural: false, saved: true });
}

// --------------------------------------------------------------------- helpers
const FORBIDDEN = new Set(['__proto__', 'prototype', 'constructor']);

export function getPath(obj, path) {
  return path.split('.').reduce((o, k) => (o == null ? o : o[k]), obj);
}

export function setPath(obj, path, value) {
  const keys = path.split('.');
  if (keys.some((k) => FORBIDDEN.has(k))) return;
  const last = keys.pop();
  const target = keys.reduce((o, k) => (o == null ? o : o[k]), obj);
  if (target != null) target[last] = value;
}

/** Makes sure the lists the form relies on exist (the server already cleans files, this is a safety net). */
export function ensureShape(resume) {
  resume.profile = resume.profile || {};
  if (!Array.isArray(resume.profile.links)) resume.profile.links = [];
  resume.settings = resume.settings || {};
  if (!Array.isArray(resume.sections)) resume.sections = [];
  for (const s of resume.sections) {
    if (!Array.isArray(s.entries)) s.entries = [];
    if (s.type === 'summary' && s.entries.length === 0) s.entries.push(newEntry());
    for (const e of s.entries) if (!Array.isArray(e.bullets)) e.bullets = [];
  }
}

export function entryHasContent(e) {
  return ['title', 'subtitle', 'location', 'startDate', 'endDate', 'url', 'description']
    .some((k) => (e[k] || '').trim() !== '') || e.bullets.some((b) => (b || '').trim() !== '');
}

export function totals() {
  const sections = state.resume.sections;
  const entries = sections.reduce((n, s) => n + s.entries.filter(entryHasContent).length, 0);
  return { sections: sections.length, entries };
}