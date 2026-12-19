// The live A4 preview. It shows the exact HTML the server renders, in an iframe.
//
// A new render is loaded into a hidden second iframe and swapped in when ready, so the
// preview never flickers. A small script then imitates the PDF page-break rule (an entry
// that would cross a page boundary moves whole to the next page) and draws the gap between sheets.
import { state } from './State.js';
import { renderHtml } from './Api.js';
import { setFlag, showBanner, clearBanner, $ } from './Ui.js';

const PX_PER_MM = 96 / 25.4;
const PAGE_W = 210 * PX_PER_MM;
const PAGE_H = 297 * PX_PER_MM;
const MARGIN = 15 * PX_PER_MM;
const CONTENT_H = PAGE_H - 2 * MARGIN;
// The same blocks the PDF rules keep together (see BASE_CSS in ResumeRenderer).
const UNIT = '.keep, .entry, .skill-row, .summary, tr.row';

const sheet = $('#sheet');
const zoomer = $('#zoomer');
const canvas = $('#canvas');

let handlers = {};
let frames = [];
let front = 0;
let lastHtml = null;
let totalPages = 1;
let zoomMode = 'fit';
let running = false;
let pending = false;
let timer = 0;

export function initPreview(h = {}) {
  handlers = h;
  frames = [makeFrame(), makeFrame()];
  frames[1].classList.add('is-back');
  new ResizeObserver(applyZoom).observe(canvas);
  sizeSheet();
}

function makeFrame() {
  const f = document.createElement('iframe');
  f.className = 'page-frame';
  f.title = 'Resume preview';
  f.tabIndex = -1;
  // Scripts stay off; same-origin is only so this page can measure the content.
  f.setAttribute('sandbox', 'allow-same-origin','allow-scripts');
  f.style.height = `${PAGE_H}px`;
  sheet.append(f);
  return f;
}

export function schedulePreview(delay = 300) {
  clearTimeout(timer);
  timer = setTimeout(refreshNow, delay);
}

/** Renders now. If a render is already running, runs once more when it finishes. */
export async function refreshNow() {
  clearTimeout(timer);
  if (running) { pending = true; return; }
  running = true;
  try {
    do {
      pending = false;
      await renderOnce();
    } while (pending);
  } finally {
    running = false;
  }
}

async function renderOnce() {
  const slow = setTimeout(() => setFlag('rendering', true), 500); // only show "Rendering…" if it takes a while
  try {
    const html = await renderHtml(state.resume);
    setFlag('network', false);
    clearBanner('server');
    showPreviewError('');
    if (html === lastHtml) return;

    const back = frames[1 - front];
    await loadInto(back, html);
    await fontsReady(back);
    const pages = paginate(back.contentDocument);

    back.style.height = `${pages * PAGE_H}px`;
    back.classList.remove('is-back');
    frames[front].classList.add('is-back');
    front = 1 - front;
    lastHtml = html;
    totalPages = pages;

    layoutGaps(pages);
    sizeSheet();
    if (handlers.onPages) handlers.onPages(pages);
    if (handlers.onEmpty) handlers.onEmpty(!/class="(header|section )/.test(html));
  } catch (err) {
    if (err.network) {
      setFlag('network', true);
      showBanner('Cannot reach the local Parichaya server. Is it still running?', {
        key: 'server', actionLabel: 'Retry', onAction: refreshNow,
      });
    } else {
      showPreviewError(err.message); // keep the last good preview on screen
    }
  } finally {
    clearTimeout(slow);
    setFlag('rendering', false);
  }
}

function showPreviewError(message) {
  const el = $('#preview-error');
  el.textContent = message ? `Preview problem: ${message}` : '';
  el.hidden = !message;
}

function loadInto(frame, html) {
  return new Promise((resolve) => {
    const done = () => { frame.onload = null; resolve(); };
    frame.onload = done;
    setTimeout(done, 5000); // never hang on a missing event
    frame.srcdoc = html;
  });
}

function fontsReady(frame) {
  const fonts = frame.contentDocument && frame.contentDocument.fonts;
  if (!fonts) return Promise.resolve();
  return Promise.race([fonts.ready, new Promise((r) => setTimeout(r, 1500))]);
}

/**
 * Pushes blocks that would cross a page boundary onto the next page, then returns the page count.
 * Page n covers [(n-1)*PAGE_H, n*PAGE_H]; its content area is inset by MARGIN at top and bottom.
 */
function paginate(doc) {
  const units = [...doc.querySelectorAll(UNIT)].filter((el) => !el.parentElement.closest(UNIT));

  for (const el of units) {
    const r = el.getBoundingClientRect();
    if (r.height > CONTENT_H) continue; // taller than a page: it has to split, as in the PDF
    const page = Math.floor(r.top / PAGE_H);
    const limit = (page + 1) * PAGE_H - MARGIN;
    if (r.bottom > limit + 0.5) addSpace(doc, el, (page + 1) * PAGE_H + MARGIN - r.top);
  }

  const contentEnd = doc.documentElement.scrollHeight - MARGIN;
  return Math.max(1, Math.ceil((contentEnd + MARGIN) / PAGE_H));
}

function addSpace(doc, el, px) {
  if (el.tagName === 'TR') {
    // A spacer element can't sit between table rows, so grow the row's cells instead.
    for (const td of el.cells) {
      td.style.paddingTop = `${(parseFloat(doc.defaultView.getComputedStyle(td).paddingTop) || 0) + px}px`;
    }
  } else {
    const spacer = doc.createElement('div');
    spacer.style.cssText = `height:${px}px;margin:0;padding:0;`;
    el.parentNode.insertBefore(spacer, el);
  }
}

function layoutGaps(pages) {
  sheet.querySelectorAll('.page-gap').forEach((g) => g.remove());
  for (let n = 1; n < pages; n++) {
    const gap = document.createElement('div');
    gap.className = 'page-gap';
    gap.style.top = `${n * PAGE_H - MARGIN}px`;
    gap.style.height = `${2 * MARGIN}px`;
    gap.innerHTML = `<span>Page ${n + 1}</span>`;
    sheet.append(gap);
  }
}

// ----------------------------------------------------------------------- zoom
export function setZoom(mode) {
  zoomMode = mode;
  document.querySelectorAll('[data-zoom]').forEach((b) => b.setAttribute('aria-pressed', String(b.dataset.zoom === mode)));
  applyZoom();
}

function sizeSheet() {
  sheet.style.height = `${totalPages * PAGE_H}px`;
  applyZoom();
}

function applyZoom() {
  const available = Math.max(200, canvas.clientWidth - 48);
  const scale = zoomMode === 'fit' ? Math.min(1.5, available / PAGE_W) : Number(zoomMode);
  sheet.style.transform = `scale(${scale})`;
  zoomer.style.width = `${PAGE_W * scale}px`;
  zoomer.style.height = `${totalPages * PAGE_H * scale}px`;
}