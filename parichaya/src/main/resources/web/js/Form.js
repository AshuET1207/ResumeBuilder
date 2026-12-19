// The editor panel: profile links, the section cards and everything inside them.
// Text typing only updates the state (so focus is never lost). Structural changes
// (add, remove, move, hide) rebuild the section list.
import {
  state, commit, LIMITS, SECTION_TYPES, newSection, newEntry,
  getPath, setPath, ensureShape, totals,
} from './State.js';
import { icon } from './Icons.js';
import { esc, toast, $ } from './Ui.js';

const editor = $('#editor');
const sectionsList = $('#sections-list');
const linksList = $('#links-list');

const collapsed = new Set(); // section ids the user has collapsed (not saved in the file)
let pendingFocus = null;     // CSS selector to focus after the next rebuild

const FIELD_LABELS = {
  experience: ['Job title', 'Company'],
  education: ['Degree', 'School'],
  projects: ['Project name', 'Role or stack'],
  custom: ['Title', 'Subtitle'],
};

// ------------------------------------------------------------------ html bits
const pathAttr = (path) => `data-path="${esc(path)}"`;

function textInput(label, path, value, placeholder = '') {
  return `<label class="field"><span>${esc(label)}</span>` +
    `<input type="text" ${pathAttr(path)} value="${esc(value)}" maxlength="${LIMITS.text}" placeholder="${esc(placeholder)}" autocomplete="off"></label>`;
}

function textArea(label, path, value, rows = 3) {
  return `<label class="field field-wide"><span class="field-label-row"><span>${esc(label)}</span>` +
    `<span class="counter" data-counter-for="${esc(path)}">${value.length} / ${LIMITS.text}</span></span>` +
    // The first newline after <textarea> is dropped by the HTML parser, so add one to keep a leading blank line.
    `<textarea ${pathAttr(path)} rows="${rows}" maxlength="${LIMITS.text}">\n${esc(value)}</textarea></label>`;
}

function iconBtn(action, s, name, label, o = {}) {
  const data = [`data-action="${action}"`];
  if (s != null) data.push(`data-s="${s}"`);
  if (o.e != null) data.push(`data-e="${o.e}"`);
  if (o.b != null) data.push(`data-b="${o.b}"`);
  if (o.i != null) data.push(`data-i="${o.i}"`);
  return `<button type="button" class="icon-btn${o.danger ? ' danger' : ''}${o.small ? ' small' : ''}" ${data.join(' ')} ` +
    `aria-label="${esc(label)}" title="${esc(label)}"${o.disabled ? ' disabled' : ''}` +
    `${o.pressed != null ? ` aria-pressed="${o.pressed}"` : ''}>${icon(name, o.small ? 14 : 18)}</button>`;
}

// ---------------------------------------------------------------- section body
function summaryBody(sec, si) {
  return sec.entries
    .map((e, ei) => textArea('Summary text', `sections.${si}.entries.${ei}.description`, e.description, 4))
    .join('');
}

function skillsBody(sec, si) {
  const rows = sec.entries.map((e, ei) => {
    const base = `sections.${si}.entries.${ei}`;
    return `<div class="skill-row-edit">` +
      textInput('Group name', `${base}.title`, e.title, 'Languages') +
      textInput('Items', `${base}.description`, e.description, 'Java, Kotlin, SQL') +
      iconBtn('remove-entry', si, 'trash', 'Remove skill group', { e: ei, danger: true }) +
      `</div>`;
  }).join('');
  const full = sec.entries.length >= LIMITS.entries;
  return rows + `<div><button type="button" class="btn btn-outline btn-sm" data-action="add-entry" data-s="${si}"${full ? ' disabled' : ''}>` +
    `${icon('plus', 14)}Add Group</button></div>`;
}

function entryCard(sec, si, e, ei) {
  const [titleLabel, subLabel] = FIELD_LABELS[sec.type] || FIELD_LABELS.custom;
  const base = `sections.${si}.entries.${ei}`;
  const bullets = e.bullets.map((b, bi) =>
    `<div class="bullet-row"><input type="text" class="bullet-input" ${pathAttr(`${base}.bullets.${bi}`)} ` +
    `data-s="${si}" data-e="${ei}" data-b="${bi}" value="${esc(b)}" maxlength="${LIMITS.text}" aria-label="Bullet point ${bi + 1}">` +
    iconBtn('remove-bullet', si, 'x', 'Remove bullet point', { e: ei, b: bi, small: true }) + `</div>`).join('');
  const bulletsFull = e.bullets.length >= LIMITS.bullets;

  return `<div class="entry-card">` +
    `<div class="entry-card-head"><span class="entry-num">Entry ${ei + 1}</span>` +
    iconBtn('remove-entry', si, 'trash', `Remove entry ${ei + 1}`, { e: ei, danger: true, small: true }) + `</div>` +
    `<div class="grid">` +
    textInput(titleLabel, `${base}.title`, e.title) +
    textInput(subLabel, `${base}.subtitle`, e.subtitle) +
    textInput('Location', `${base}.location`, e.location) +
    textInput('Start date', `${base}.startDate`, e.startDate, 'e.g. Jan 2022') +
    textInput('End date', `${base}.endDate`, e.endDate, 'e.g. Present') +
    textInput('Link', `${base}.url`, e.url) +
    `</div>` +
    textArea('Description', `${base}.description`, e.description, 3) +
    `<div class="bullets"><div class="field-label">Bullet points</div>${bullets}` +
    `<div><button type="button" class="btn btn-outline btn-sm" data-action="add-bullet" data-s="${si}" data-e="${ei}"${bulletsFull ? ' disabled' : ''}>` +
    `${icon('plus', 14)}Add bullet</button></div></div></div>`;
}

function entriesBody(sec, si) {
  const full = sec.entries.length >= LIMITS.entries;
  return sec.entries.map((e, ei) => entryCard(sec, si, e, ei)).join('') +
    `<div><button type="button" class="btn btn-outline btn-sm" data-action="add-entry" data-s="${si}"${full ? ' disabled' : ''}>` +
    `${icon('plus', 14)}Add Entry</button></div>`;
}

function sectionHtml(sec, si, count) {
  const open = !collapsed.has(sec.id);
  const typeLabel = SECTION_TYPES[sec.type] || 'Custom';
  const showBadge = sec.title.trim().toLowerCase() !== typeLabel.toLowerCase();
  const name = sec.title || typeLabel;

  let body;
  if (sec.type === 'summary') body = summaryBody(sec, si);
  else if (sec.type === 'skills') body = skillsBody(sec, si);
  else body = entriesBody(sec, si);

  return `<div class="sec${sec.visible ? '' : ' is-hidden'}" data-sec-index="${si}" data-sec-id="${esc(sec.id)}">` +
    `<div class="sec-head">` +
    `<button type="button" class="icon-btn handle" data-handle aria-label="Reorder ${esc(name)} section. Drag it, or press Alt with Up or Down arrow." title="Drag to reorder (Alt+↑/↓)">${icon('grip')}</button>` +
    `<input class="sec-title" type="text" ${pathAttr(`sections.${si}.title`)} value="${esc(sec.title)}" maxlength="${LIMITS.text}" placeholder="${esc(typeLabel)}" aria-label="Section title">` +
    (showBadge ? `<span class="badge badge-${esc(sec.type)}">${esc(typeLabel)}</span>` : '') +
    (sec.visible ? '' : `<span class="badge badge-hidden">Hidden</span>`) +
    `<span class="spacer"></span>` +
    iconBtn('toggle-visible', si, sec.visible ? 'eye' : 'eyeOff', sec.visible ? 'Hide section from the resume' : 'Show section in the resume', { pressed: !sec.visible }) +
    iconBtn('move-up', si, 'chevronUp', 'Move section up', { disabled: si === 0 }) +
    iconBtn('move-down', si, 'chevronDown', 'Move section down', { disabled: si === count - 1 }) +
    `<button type="button" class="icon-btn" data-action="collapse" data-s="${si}" aria-expanded="${open}" ` +
    `aria-label="${open ? 'Collapse' : 'Expand'} section" title="${open ? 'Collapse' : 'Expand'} section">${icon(open ? 'chevronsUp' : 'chevronsDown')}</button>` +
    iconBtn('delete-section', si, 'trash', 'Delete section', { danger: true }) +
    `</div>` +
    `<div class="sec-body"${open ? '' : ' hidden'}>${body}</div></div>`;
}

// --------------------------------------------------------------------- render
export function renderEditor() {
  ensureShape(state.resume);
  renderLinks();
  renderSections();
  renderTotals();

  if (pendingFocus) {
    const el = document.querySelector(pendingFocus);
    pendingFocus = null;
    if (el) {
      el.focus();
      el.scrollIntoView?.({ block: 'nearest' });
    }
  }
}

function renderLinks() {
  linksList.innerHTML = state.resume.profile.links.map((link, i) =>
    `<div class="link-row"><span class="link-ico">${icon('link', 16)}</span>` +
    `<input type="text" ${pathAttr(`profile.links.${i}`)} value="${esc(link)}" maxlength="${LIMITS.text}" placeholder="https://github.com/you" aria-label="Link ${i + 1}">` +
    iconBtn('remove-link', null, 'x', `Remove link ${i + 1}`, { i, small: true }) + `</div>`).join('');
  $('#add-link').disabled = state.resume.profile.links.length >= LIMITS.links;
}

function renderSections() {
  const secs = state.resume.sections;
  sectionsList.innerHTML = secs.length
    ? secs.map((s, i) => sectionHtml(s, i, secs.length)).join('')
    : `<p class="muted empty-sections">No sections yet. Use “Add Section” to start.</p>`;
}

function renderTotals() {
  const t = totals();
  $('#sec-count').textContent = `(${t.sections}/${LIMITS.sections})`;
  $('#totals').textContent = `${t.sections} section${t.sections === 1 ? '' : 's'} • ${t.entries} entr${t.entries === 1 ? 'y' : 'ies'}`;
  const full = t.sections >= LIMITS.sections;
  editor.querySelectorAll('[data-menu-toggle]').forEach((b) => {
    b.disabled = full;
    b.title = full ? `Limit of ${LIMITS.sections} sections reached` : '';
  });
}

/** Copies the state into the profile inputs that live in index.html. */
export function syncStatic() {
  editor.querySelectorAll('[data-static]').forEach((el) => {
    el.value = getPath(state.resume, el.dataset.path) ?? '';
  });
}

// ------------------------------------------------------------------- actions
export function moveSection(from, to) {
  const secs = state.resume.sections;
  if (to < 0 || to >= secs.length || from === to || from < 0 || from >= secs.length) return;
  const [moved] = secs.splice(from, 1);
  secs.splice(to, 0, moved);
  pendingFocus = `[data-sec-id="${moved.id}"] [data-handle]`;
  commit({ structural: true });
}

function hasContent(sec) {
  return sec.entries.some((e) => Object.values(e).some((v) => (Array.isArray(v) ? v.some((x) => x.trim()) : String(v).trim())));
}

function handleClick(ev) {
  const btn = ev.target.closest('[data-action]');
  if (!btn || btn.disabled || !editor.contains(btn)) return;

  const num = (v) => (v === undefined ? -1 : Number(v));
  const s = num(btn.dataset.s), e = num(btn.dataset.e), b = num(btn.dataset.b), i = num(btn.dataset.i);
  const secs = state.resume.sections;
  const sec = secs[s];
  const where = sec ? `[data-sec-id="${sec.id}"]` : '';
  const structural = () => commit({ structural: true });

  switch (btn.dataset.action) {
    case 'add-link': {
      const links = state.resume.profile.links;
      if (links.length >= LIMITS.links) return;
      links.push('');
      pendingFocus = `[data-path="profile.links.${links.length - 1}"]`;
      structural();
      break;
    }
    case 'remove-link':
      state.resume.profile.links.splice(i, 1);
      pendingFocus = '#add-link';
      structural();
      break;

    case 'add-section': {
      closeMenus();
      if (secs.length >= LIMITS.sections) { toast(`You can have at most ${LIMITS.sections} sections`, 'err'); return; }
      const created = newSection(btn.dataset.type);
      secs.push(created);
      pendingFocus = `[data-sec-id="${created.id}"] .sec-title`;
      structural();
      break;
    }
    case 'toggle-visible':
      sec.visible = !sec.visible;
      pendingFocus = `${where} [data-action="toggle-visible"]`;
      structural();
      break;
    case 'move-up':
    case 'move-down': {
      const to = btn.dataset.action === 'move-up' ? s - 1 : s + 1;
      moveSection(s, to);
      const atEdge = to === 0 || to === secs.length - 1;
      if (!atEdge) pendingFocus = `${where} [data-action="${btn.dataset.action}"]`;
      break;
    }
    case 'collapse':
      if (collapsed.has(sec.id)) collapsed.delete(sec.id); else collapsed.add(sec.id);
      pendingFocus = `${where} [data-action="collapse"]`;
      renderEditor(); // layout only, nothing in the resume changed
      break;
    case 'delete-section':
      if (hasContent(sec) && !window.confirm(`Delete the section “${sec.title || SECTION_TYPES[sec.type]}”?`)) return;
      secs.splice(s, 1);
      structural();
      break;

    case 'add-entry':
      if (sec.entries.length >= LIMITS.entries) return;
      sec.entries.push(newEntry());
      pendingFocus = `[data-path="sections.${s}.entries.${sec.entries.length - 1}.title"]`;
      structural();
      break;
    case 'remove-entry':
      sec.entries.splice(e, 1);
      pendingFocus = `${where} [data-action="add-entry"]`;
      structural();
      break;

    case 'add-bullet': {
      const bullets = sec.entries[e].bullets;
      if (bullets.length >= LIMITS.bullets) return;
      bullets.push('');
      pendingFocus = `[data-path="sections.${s}.entries.${e}.bullets.${bullets.length - 1}"]`;
      structural();
      break;
    }
    case 'remove-bullet':
      sec.entries[e].bullets.splice(b, 1);
      pendingFocus = `${where} [data-action="add-bullet"][data-e="${e}"]`;
      structural();
      break;
    default:
  }
}

function handleInput(ev) {
  const el = ev.target;
  const path = el.dataset && el.dataset.path;
  if (!path) return;
  setPath(state.resume, path, el.value);
  const counter = editor.querySelector(`[data-counter-for="${path}"]`);
  if (counter) counter.textContent = `${el.value.length} / ${LIMITS.text}`;
  commit();
}

function handleKeydown(ev) {
  const t = ev.target;

  // Alt+Up / Alt+Down on a drag handle reorders without a mouse.
  if (t.matches('[data-handle]') && ev.altKey && (ev.key === 'ArrowUp' || ev.key === 'ArrowDown')) {
    ev.preventDefault();
    const si = Number(t.closest('.sec').dataset.secIndex);
    moveSection(si, si + (ev.key === 'ArrowUp' ? -1 : 1));
    return;
  }

  // In a bullet point: Enter adds the next one, Backspace on an empty one removes it.
  if (t.matches('.bullet-input')) {
    const s = Number(t.dataset.s), e = Number(t.dataset.e), b = Number(t.dataset.b);
    const bullets = state.resume.sections[s].entries[e].bullets;
    if (ev.key === 'Enter') {
      ev.preventDefault();
      if (bullets.length >= LIMITS.bullets) return;
      bullets.splice(b + 1, 0, '');
      pendingFocus = `[data-path="sections.${s}.entries.${e}.bullets.${b + 1}"]`;
      commit({ structural: true });
    } else if (ev.key === 'Backspace' && t.value === '') {
      ev.preventDefault();
      bullets.splice(b, 1);
      pendingFocus = b > 0
        ? `[data-path="sections.${s}.entries.${e}.bullets.${b - 1}"]`
        : `[data-sec-index="${s}"] [data-action="add-bullet"][data-e="${e}"]`;
      commit({ structural: true });
    }
  }
}

// ---------------------------------------------------------------------- menus
export function closeMenus() {
  editor.querySelectorAll('.menu').forEach((m) => { m.hidden = true; });
  editor.querySelectorAll('[data-menu-toggle]').forEach((b) => b.setAttribute('aria-expanded', 'false'));
}

function initMenus() {
  const items = Object.entries(SECTION_TYPES)
    .map(([type, label]) => `<button type="button" role="menuitem" data-action="add-section" data-type="${type}">${esc(label)}</button>`)
    .join('');
  editor.querySelectorAll('.menu').forEach((m) => { m.innerHTML = items; });

  editor.addEventListener('click', (ev) => {
    const toggle = ev.target.closest('[data-menu-toggle]');
    if (!toggle || toggle.disabled) return;
    const menu = toggle.closest('.menu-wrap').querySelector('.menu');
    const willOpen = menu.hidden;
    closeMenus();
    if (willOpen) {
      menu.hidden = false;
      toggle.setAttribute('aria-expanded', 'true');
      menu.querySelector('button')?.focus();
    }
  });

  document.addEventListener('click', (ev) => { if (!ev.target.closest('.menu-wrap')) closeMenus(); });

  editor.addEventListener('keydown', (ev) => {
    const menu = ev.target.closest('.menu');
    if (!menu) return;
    const buttons = [...menu.querySelectorAll('button')];
    const at = buttons.indexOf(document.activeElement);
    if (ev.key === 'Escape') {
      const toggle = menu.closest('.menu-wrap').querySelector('[data-menu-toggle]');
      closeMenus();
      toggle.focus();
    } else if (ev.key === 'ArrowDown') {
      ev.preventDefault();
      buttons[(at + 1) % buttons.length].focus();
    } else if (ev.key === 'ArrowUp') {
      ev.preventDefault();
      buttons[(at - 1 + buttons.length) % buttons.length].focus();
    }
  });
}

export function initForm() {
  initMenus();
  editor.addEventListener('click', handleClick);
  editor.addEventListener('input', handleInput);
  editor.addEventListener('keydown', handleKeydown);
}