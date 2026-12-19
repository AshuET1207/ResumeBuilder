// Saving and loading the resume file, and the automatic draft in the browser.
import { state, replaceResume, markSaved } from './State.js';
import { validateText } from './Api.js';
import { toast, showBanner, clearBanner, confirmDiscard, $ } from './Ui.js';

const DRAFT_KEY = 'parichaya.draft.v1';
const MAX_FILE_BYTES = 2 * 1024 * 1024; // the server accepts at most 2 MB

export function fileNameFor(resume) {
  const base = (resume.profile.fullName || '').replace(/[^\p{L}\p{N}]+/gu, '-').replace(/^-+|-+$/g, '');
  return (base ? `${base}-resume` : 'resume') + '.json';
}

export function downloadBlob(blob, filename) {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.append(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 10000);
}

/** Downloads the whole resume (profile, settings, template, section order, hidden flags, entries). */
export function saveFile() {
  const json = JSON.stringify(state.resume, null, 2);
  downloadBlob(new Blob([json], { type: 'application/json' }), fileNameFor(state.resume));
  markSaved();
  toast('File saved');
}

/** The server cleans and checks the file; the editor is replaced with what comes back. */
export async function openFile(file) {
  if (!file) return;
  if (file.size > MAX_FILE_BYTES) {
    showBanner('That file is too large to be a saved resume.', { key: 'file' });
    return;
  }
  if (!confirmDiscard('Open this file')) return;
  try {
    const cleaned = await validateText(await file.text());
    replaceResume(cleaned, { dirty: false });
    clearBanner();
    toast(`Opened ${file.name}`);
  } catch (err) {
    showBanner(`Could not open ${file.name}: ${err.message}`, { key: 'file' });
  }
}

/** Dropping a file anywhere on the page opens it. */
export function initFileDrop() {
  const overlay = $('#drop-overlay');
  let depth = 0;
  const hasFiles = (e) => Array.from(e.dataTransfer?.types || []).includes('Files');

  window.addEventListener('dragenter', (e) => {
    if (!hasFiles(e)) return;
    depth++;
    overlay.hidden = false;
  });
  window.addEventListener('dragleave', (e) => {
    if (!hasFiles(e)) return;
    depth = Math.max(0, depth - 1);
    if (depth === 0) overlay.hidden = true;
  });
  window.addEventListener('dragover', (e) => {
    if (hasFiles(e)) e.preventDefault();
  });
  window.addEventListener('drop', (e) => {
    if (!hasFiles(e)) return;
    e.preventDefault();
    depth = 0;
    overlay.hidden = true;
    openFile(e.dataTransfer.files[0]);
  });
}

// ----------------------------------------------------------------------- draft
export function saveDraft() {
  try {
    localStorage.setItem(DRAFT_KEY, JSON.stringify({ resume: state.resume, dirty: state.dirty }));
  } catch (_) { /* storage full or unavailable: the draft is a convenience only */ }
}

export function loadDraft() {
  try {
    const raw = localStorage.getItem(DRAFT_KEY);
    return raw ? JSON.parse(raw) : null;
  } catch (_) {
    return null;
  }
}