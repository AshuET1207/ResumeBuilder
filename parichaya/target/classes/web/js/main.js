import { getJson, exportPdf } from './Api.js';
import { state, replaceResume, subscribe } from './State.js';
import { initForm, renderEditor, syncStatic, moveSection } from './Form.js';
import { initControls, syncControls, scheduleThumbs } from './control.js';
import { initPreview, schedulePreview, refreshNow, setZoom } from './Preview.js';
import { initDragDrop } from './dragdrop.js';
import { saveFile, openFile, initFileDrop, saveDraft, loadDraft, downloadBlob } from './storage.js';
import { refreshStatus, showBanner, confirmDiscard, $ } from './Ui.js';

async function start() {
  const catalog = await getJson('/api/templates');
  initControls(catalog);
  initForm();
  initPreview({
    onPages: (count) => { $('#pages').textContent = `${count} page${count === 1 ? '' : 's'}`; },
    onEmpty: (empty) => { $('#empty-state').hidden = !empty; },
  });
  initDragDrop($('#sections-list'), moveSection);
  initFileDrop();

  const draft = loadDraft();
  if (draft && draft.resume) replaceResume(draft.resume, { dirty: Boolean(draft.dirty) });
  renderEditor();
  syncStatic();
  syncControls();

  subscribe(({ structural }) => {
    if (structural) {
      renderEditor();
      syncStatic();
    }
    syncControls();
    refreshStatus();
    saveDraft();
    schedulePreview();
    scheduleThumbs();
  });

  $('#load-sample').addEventListener('click', async () => {
    if (!confirmDiscard('Load the sample resume')) return;
    try {
      replaceResume(await getJson('/api/sample'), { dirty: false });
    } catch (err) {
      showBanner(`Could not load the sample resume: ${err.message}`);
    }
  });
  $('#open-file').addEventListener('click', () => $('#file-input').click());
  $('#file-input').addEventListener('change', (event) => {
    const file = event.target.files[0];
    event.target.value = '';
    openFile(file);
  });
  $('#save-file').addEventListener('click', saveFile);
  $('#export-pdf').addEventListener('click', async () => {
    const button = $('#export-pdf');
    button.disabled = true;
    try {
      const response = await exportPdf(state.resume);
      const disposition = response.headers.get('Content-Disposition') || '';
      const filename = disposition.match(/filename="([^"]+)"/i)?.[1] || 'resume.pdf';
      downloadBlob(await response.blob(), filename);
    } catch (err) {
      showBanner(`Could not export PDF: ${err.message}`);
    } finally {
      button.disabled = false;
    }
  });
  document.querySelectorAll('[data-zoom]').forEach((button) => {
    button.addEventListener('click', () => setZoom(button.dataset.zoom));
  });

  refreshStatus();
  schedulePreview(0);
  scheduleThumbs(0);
  window.addEventListener('beforeunload', (event) => {
    if (state.dirty) {
      event.preventDefault();
      event.returnValue = '';
    }
  });
}

start().catch((err) => {
  showBanner(`Could not start Parichaya: ${err.message}`);
});
