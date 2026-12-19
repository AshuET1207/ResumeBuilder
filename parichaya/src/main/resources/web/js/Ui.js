// Small shared helpers: DOM shortcuts, escaping, toasts, banner, status chip, theme.
import { state } from './State.js';
import { icon } from './Icons.js';

export const $ = (selector, root = document) => root.querySelector(selector);

const ESCAPES = { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' };
/** Escapes text for use in HTML content or attribute values. */
export const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ESCAPES[c]);

export function injectIcons(root = document) {
  root.querySelectorAll('[data-icon]').forEach((el) => {
    el.insertAdjacentHTML('afterbegin', icon(el.dataset.icon, Number(el.dataset.size) || 16));
  });
}

// ---------------------------------------------------------------------- toasts
export function toast(message, kind = 'ok') {
  const el = document.createElement('div');
  el.className = kind === 'err' ? 'toast err' : 'toast';
  el.textContent = message;
  $('#toasts').append(el);
  setTimeout(() => el.remove(), 3500);
}

// ---------------------------------------------------------------------- banner
let bannerKey = null;

export function showBanner(message, { key = 'general', kind = 'error', actionLabel, onAction } = {}) {
  const el = $('#banner');
  bannerKey = key;
  el.className = kind === 'info' ? 'banner is-info' : 'banner';
  el.innerHTML =
    `<span class="banner-text">${esc(message)}</span>` +
    (actionLabel ? `<button type="button" class="btn btn-outline btn-sm" data-banner-action>${esc(actionLabel)}</button>` : '') +
    `<button type="button" class="icon-btn" data-banner-close aria-label="Dismiss message">${icon('x')}</button>`;
  el.hidden = false;
  $('[data-banner-action]', el)?.addEventListener('click', () => onAction && onAction());
  $('[data-banner-close]', el).addEventListener('click', () => clearBanner());
}

/** With a key, only clears a banner that was shown with that same key. */
export function clearBanner(key) {
  if (key && key !== bannerKey) return;
  $('#banner').hidden = true;
  bannerKey = null;
}

// ---------------------------------------------------------------- status chip
const flags = { network: false, rendering: false };

export function setFlag(name, value) {
  flags[name] = value;
  refreshStatus();
}

export function refreshStatus() {
  let kind, text, glyph;
  if (flags.network) { kind = 'err'; text = 'Server unreachable'; glyph = 'alert'; }
  else if (flags.rendering) { kind = 'info'; text = 'Rendering…'; glyph = 'refresh'; }
  else if (state.dirty) { kind = 'warn'; text = 'Unsaved changes'; glyph = 'dot'; }
  else { kind = 'ok'; text = 'Saved'; glyph = 'check'; }
  const el = $('#status');
  el.className = `chip chip-${kind}`;
  el.innerHTML = `${icon(glyph, 14)}<span>${text}</span>`;
}

// ---------------------------------------------------------------------- misc
export function confirmDiscard(action) {
  return !state.dirty || window.confirm(`You have unsaved changes. ${action} and lose them?`);
}

export function setBusy(button, busy, label) {
  if (busy) {
    button.dataset.html = button.innerHTML;
    button.disabled = true;
    button.innerHTML = `${icon('refresh', 16)}<span class="lbl">${esc(label)}</span>`;
  } else {
    button.disabled = false;
    if (button.dataset.html) button.innerHTML = button.dataset.html;
  }
}

export function initTheme() {
  const sw = $('#theme-toggle');
  const apply = (theme) => {
    document.documentElement.dataset.theme = theme;
    sw.setAttribute('aria-checked', String(theme === 'dark'));
    $('.switch-knob', sw).innerHTML = icon(theme === 'dark' ? 'moon' : 'sun', 12);
    try { localStorage.setItem('parichaya.theme', theme); } catch (_) { /* storage unavailable */ }
  };
  sw.addEventListener('click', () => apply(document.documentElement.dataset.theme === 'dark' ? 'light' : 'dark'));
  apply(document.documentElement.dataset.theme || 'light');
}