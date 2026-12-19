// The bar under the toolbar: template cards (with live thumbnails), accent colour, font, font size.
import { state, commit } from './State.js';
import { icon } from './Icons.js';
import { esc, $ } from './Ui.js';
import { renderHtml } from './Api.js';

const SWATCHES = [
  ['#2563eb', 'Blue'], ['#16a34a', 'Green'], ['#7c3aed', 'Purple'], ['#ea580c', 'Orange'], ['#64748b', 'Slate'],
];
const SIZE = { min: 8, max: 14, step: 0.5 };

let catalog = { templates: [], fonts: [] };
const thumbFrames = new Map(); // template id -> iframe
const thumbHtml = new Map();   // template id -> last html shown

export function initControls(cat) {
  catalog = cat;

  // Template cards
  const holder = $('#templates');
  holder.innerHTML = catalog.templates.map((t) =>
    `<div class="tcard" role="radio" aria-checked="false" tabindex="-1" data-template="${esc(t.id)}">` +
    `<span class="thumb"><iframe tabindex="-1" aria-hidden="true" title="" sandbox="allow-same-origin allow-scripts"></iframe></span>` +
    `<span class="tcard-text"><b>${esc(t.name)}</b><small>${esc(t.description)}</small></span>` +
    `<span class="tcard-check">${icon('check', 12)}</span></div>`).join('');
  holder.querySelectorAll('.tcard').forEach((card) => thumbFrames.set(card.dataset.template, card.querySelector('iframe')));

  holder.addEventListener('click', (e) => {
    const card = e.target.closest('.tcard');
    if (card) selectTemplate(card.dataset.template);
  });
  holder.addEventListener('keydown', (e) => {
    const card = e.target.closest('.tcard');
    if (!card) return;
    const cards = [...holder.querySelectorAll('.tcard')];
    const at = cards.indexOf(card);
    if (e.key === 'Enter' || e.key === ' ') {
      e.preventDefault();
      selectTemplate(card.dataset.template);
    } else if (e.key === 'ArrowRight' || e.key === 'ArrowDown' || e.key === 'ArrowLeft' || e.key === 'ArrowUp') {
      e.preventDefault();
      const step = e.key === 'ArrowRight' || e.key === 'ArrowDown' ? 1 : -1;
      const next = cards[(at + step + cards.length) % cards.length];
      selectTemplate(next.dataset.template);
      next.focus();
    }
  });

  // Accent colour
  $('#swatches').innerHTML = SWATCHES.map(([hex, name]) =>
    `<button type="button" class="swatch" role="radio" aria-checked="false" data-color="${hex}" ` +
    `style="background:${hex}" aria-label="${name}" title="${name}"></button>`).join('');
  $('#swatches').addEventListener('click', (e) => {
    const b = e.target.closest('[data-color]');
    if (b) setAccent(b.dataset.color);
  });
  $('#accent-custom').addEventListener('input', (e) => setAccent(e.target.value));

  // Font
  $('#font-select').innerHTML = catalog.fonts.map((f) => `<option value="${esc(f)}">${esc(f)}</option>`).join('');
  $('#font-select').addEventListener('change', (e) => {
    state.resume.settings.fontFamily = e.target.value;
    commit();
  });

  // Font size
  $('#size-down').addEventListener('click', () => setSize(state.resume.settings.fontSize - SIZE.step));
  $('#size-up').addEventListener('click', () => setSize(state.resume.settings.fontSize + SIZE.step));
}

function selectTemplate(id) {
  if (state.resume.template === id) return;
  state.resume.template = id;
  commit();
  syncControls();
}

function setAccent(hex) {
  state.resume.settings.accentColor = hex.toLowerCase();
  commit();
  syncControls();
}

function setSize(value) {
  const v = Math.round(Math.min(SIZE.max, Math.max(SIZE.min, value)) / SIZE.step) * SIZE.step;
  state.resume.settings.fontSize = v;
  commit();
  syncControls();
}

/** Makes the bar show what is in the state. */
export function syncControls() {
  const { template, settings } = state.resume;

  document.querySelectorAll('#templates .tcard').forEach((card) => {
    const on = card.dataset.template === template;
    card.setAttribute('aria-checked', String(on));
    card.tabIndex = on ? 0 : -1;
  });
  // If the saved template is unknown, the server falls back to the first one; keep one card tabbable.
  if (!document.querySelector('#templates .tcard[aria-checked="true"]')) {
    const first = document.querySelector('#templates .tcard');
    if (first) first.tabIndex = 0;
  }

  const accent = (settings.accentColor || '').toLowerCase();
  let preset = false;
  document.querySelectorAll('#swatches .swatch').forEach((b) => {
    const on = b.dataset.color === accent;
    preset = preset || on;
    b.setAttribute('aria-checked', String(on));
  });
  $('.swatch-custom').classList.toggle('is-selected', !preset);
  $('#accent-custom').value = /^#[0-9a-f]{6}$/.test(accent) ? accent : '#2563eb';

  const font = $('#font-select');
  font.value = [...font.options].some((o) => o.value === settings.fontFamily) ? settings.fontFamily : 'Inter';

  $('#size-value').textContent = `${settings.fontSize} pt`;
  $('#size-down').disabled = settings.fontSize <= SIZE.min;
  $('#size-up').disabled = settings.fontSize >= SIZE.max;
}

// ------------------------------------------------- thumbnails of the user's own resume
let thumbTimer = 0;
let thumbSeq = 0;

export function scheduleThumbs(delay = 1200) {
  clearTimeout(thumbTimer);
  thumbTimer = setTimeout(renderThumbs, delay);
}

async function renderThumbs() {
  const seq = ++thumbSeq;
  const base = JSON.parse(JSON.stringify(state.resume));
  await Promise.all(catalog.templates.map(async (t) => {
    try {
      const html = await renderHtml({ ...base, template: t.id });
      const frame = thumbFrames.get(t.id);
      if (seq === thumbSeq && frame && thumbHtml.get(t.id) !== html) {
        thumbHtml.set(t.id, html);
        frame.srcdoc = html;
      }
    } catch (_) { /* thumbnails are a nicety; the main preview reports real problems */ }
  }));
}