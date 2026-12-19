// Drag a section card by its handle to reorder. Native HTML5 drag and drop, no library.
// (Touch screens use the move up / move down buttons instead.)

export function initDragDrop(list, onMove) {
  const scroller = document.getElementById('editor');
  const line = document.createElement('div');
  line.className = 'drop-line';
  let from = -1;
  let to = -1;

  const clearDraggable = () => list.querySelectorAll('.sec[draggable="true"]').forEach((c) => { c.draggable = false; });

  function cleanup() {
    line.remove();
    list.classList.remove('is-dragging');
    list.querySelectorAll('.dragging').forEach((c) => c.classList.remove('dragging'));
    clearDraggable();
    from = -1;
    to = -1;
  }

  // Only the handle starts a drag: make the card draggable while the pointer is down on it.
  list.addEventListener('pointerdown', (e) => {
    const handle = e.target.closest('[data-handle]');
    if (handle) handle.closest('.sec').draggable = true;
  });
  document.addEventListener('pointerup', clearDraggable);

  list.addEventListener('dragstart', (e) => {
    const card = e.target;
    if (!(card instanceof HTMLElement) || !card.classList.contains('sec')) return;
    from = Number(card.dataset.secIndex);
    to = -1;
    e.dataTransfer.effectAllowed = 'move';
    e.dataTransfer.setData('text/plain', card.dataset.secId);
    const head = card.querySelector('.sec-head');
    if (head) e.dataTransfer.setDragImage(head, 24, 16);
    // Collapse the cards on the next frame, so the drag image is taken first.
    requestAnimationFrame(() => {
      list.classList.add('is-dragging');
      card.classList.add('dragging');
    });
  });

  list.addEventListener('dragover', (e) => {
    if (from < 0) return;
    e.preventDefault();
    e.dataTransfer.dropEffect = 'move';

    const cards = [...list.querySelectorAll('.sec')];
    let index = cards.length;
    for (let i = 0; i < cards.length; i++) {
      const r = cards[i].getBoundingClientRect();
      if (e.clientY < r.top + r.height / 2) { index = i; break; }
    }
    to = index;
    if (index === from || index === from + 1) line.remove(); // dropping here changes nothing
    else list.insertBefore(line, cards[index] || null);

    const bounds = scroller.getBoundingClientRect();
    if (e.clientY < bounds.top + 60) scroller.scrollTop -= 14;
    else if (e.clientY > bounds.bottom - 60) scroller.scrollTop += 14;
  });

  list.addEventListener('dragleave', (e) => {
    if (from >= 0 && !list.contains(e.relatedTarget)) { line.remove(); to = -1; }
  });

  list.addEventListener('drop', (e) => {
    if (from < 0) return;
    e.preventDefault();
    const source = from;
    const target = to;
    cleanup();
    if (target < 0) return;
    const dest = target > source ? target - 1 : target;
    if (dest !== source) onMove(source, dest);
  });

  list.addEventListener('dragend', cleanup);
}