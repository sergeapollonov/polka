'use strict';
/* Pulling a list down from its very top asks the NAS again, as people expect. The same as the button "refresh" of the page, where it has one. */
const PULL = 72;
function pullJob(box) {
  if (S.sel || F.sel || Q.sel || S.up || S.q != null || F.q != null || $('.sh') || document.activeElement && document.activeElement.isContentEditable) return null;
  const pg_ = box.closest('.spage'); if (pg_) { const b = pg_.querySelector('.top [aria-label="Обновить"]'), p = layers.find(l => l.el === pg_); return b && p && !p.el.querySelector('.savebar:not([hidden])') ? async () => { b.click(); for (let i = 0; p.wait && i < 150; i++) await wait(100); } : null; }
  if (box.id !== 'list' || layers.length && !D.wide) return null;
  return { files: () => reload(), nas: () => { newsNow(); return nasLoad(); }, photos: F.view === 'map' && !F.open ? null : () => photosReload(), notes: () => notesLoad() }[S.tab] || null;
}
(() => {
  let box, job, x = 0, y = 0, d = 0, on = false, busy = false, el = null;
  const place = (v, spin) => { if (!el) { el = h('div', { className: 'pull', 'aria-hidden': 'true' }, ic('redo')); document.body.append(el); } el.style.transform = 'translate(-50%,' + Math.round(v) + 'px)'; el.style.opacity = String(Math.min(1, v / 40)); el.classList.toggle('go', !!spin); el.classList.toggle('ok', v >= PULL * .75); el.firstChild.style.transform = spin ? '' : 'rotate(' + Math.round(v * 3) + 'deg)'; };
  const drop = () => { document.removeEventListener('touchmove', move); box = job = null; on = false; d = 0; }, gone = () => { if (el) { el.remove(); el = null; } };
  function move(e) {
    if (e.touches.length !== 1) { drop(); return gone(); } const t = e.touches[0], dx = t.clientX - x, dy = t.clientY - y;
    if (!on) { if (Math.abs(dx) < 8 && Math.abs(dy) < 8) return; if (dy <= Math.abs(dx) * 1.3 || box.scrollTop > 0 || !e.cancelable) return drop(); on = true; const r = box.getBoundingClientRect(); place(0); el.style.top = Math.max(0, r.top - 44) + 'px'; el.style.left = r.left + r.width / 2 + 'px'; }
    if (e.cancelable) e.preventDefault(); d = Math.max(0, dy - 8); d = d < 120 ? d * .6 : 72 + (d - 120) * .2; place(d);
  }
  document.addEventListener('touchstart', e => { if (busy || e.touches.length !== 1) return drop(); const t = e.target; box = t.closest && t.closest('.scroll'); if (!box || box.scrollTop > 0 || t.closest('input,textarea,select,.xterm,canvas')) return drop();
    for (let n = t; n && n !== box; n = n.parentElement) if (n.scrollTop > 0 || n.scrollHeight > n.clientHeight + 4 && /auto|scroll/.test(getComputedStyle(n).overflowY)) return drop();
    job = pullJob(box); if (!job) return drop(); x = e.touches[0].clientX; y = e.touches[0].clientY; document.addEventListener('touchmove', move, { passive: false }); }, { passive: true });
  document.addEventListener('touchend', async () => { if (!on) return drop(); const run = d >= PULL * .75 && job; drop(); if (!run) return gone(); busy = true; place(PULL * .75, true); if (navigator.vibrate) navigator.vibrate(10); try { await Promise.all([Promise.race([Promise.resolve(run()), wait(15000)]), wait(450)]); } catch (e) {} busy = false; gone(); }, { passive: true });
  document.addEventListener('touchcancel', () => { drop(); if (!busy) gone(); }, { passive: true });
})();
