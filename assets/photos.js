'use strict';
/* Synology Photos. SYNO.Foto = personal space, SYNO.FotoTeam = shared space. */
const F = { space: mem.get('space', 'SYNO.Foto'), view: 'feed', open: null, q: null, cols: mem.get('cols', 4), sel: null, grid: null, cache: {} };
const ADD = ['thumbnail', 'resolution', 'orientation'];
const foto = (n, v, m, p) => syno((F.open && F.open.space || F.space).slice(5) + '.' + n, v, m, p);
const sp = () => F.open && F.open.space || F.space;
// Photos stores "taken at" as local wall-clock time, so it is shown without shifting to the phone's time zone
const wall = t => { const d = new Date(t * 1000); return new Date(d.getUTCFullYear(), d.getUTCMonth(), d.getUTCDate(), d.getUTCHours(), d.getUTCMinutes()).getTime(); };
const photoOf = x => { if (x._f) return x._f;  const t = x.additional && x.additional.thumbnail || {}; return { space: sp(), id: undefined, pid: x.id, unit: t.unit_id || x.id, key: t.cache_key || '', name: x.filename, size: x.filesize, mtime: wall(x.time), mime: x.type === 'video' ? 'video/' : 'image/', video: x.type === 'video', live: x.type === 'live' }; };
const dayName = (y, m, d) => { const t = new Date(), a = new Date(y, m - 1, d), n = Math.round((new Date(t.getFullYear(), t.getMonth(), t.getDate()) - a) / 864e5); return n === 0 ? 'Сегодня' : n === 1 ? 'Вчера' : d + ' ' + MON[m - 1] + (y === t.getFullYear() ? '' : ' ' + y); };
const monName = (y, m) => MONT[m - 1] + (y === new Date().getFullYear() ? '' : ' ' + y);

/* Grid that keeps only visible rows in the page, so 100 000 photos scroll as well as 100. */
function photoGrid(src) { // src: list(offset, limit) -> items; days: [{y,m,d,n}] or null when the order is only known page by page
  const el = h('div', { className: 'pg' }), knob = h('div', { className: 'knob', 'aria-hidden': 'true' }), tip = h('span'), root = h('div', { className: 'scroll', id: 'list' }, el); knob.append(tip);
  const items = [], busyB = new Set(), nodes = new Map(), keep = new Map(); let C = F.cols, secs = [], total = 0, days = src.days, ended = !!days, tile = 90, B = 120, dead = false, raf = 0, gen = 0, warned = false;
  const G = { root, el, items, wrap: h('div', { className: 'gw' }, root, knob), count: () => total, at: i => items[i] || null, need: i => load(Math.floor(i / B)), onload: null, stop() { dead = true; }, retry() { gen++; busyB.clear(); if (!root.isConnected) return; nodes.forEach((n, k) => { if (typeof k === 'number' && !n.querySelector('img.ok')) { n.remove(); nodes.delete(k); } }); paint(); }, refresh: () => { layout(); paint(true); }, cols(n) { F.cols = Math.max(2, Math.min(7, n)); mem.set('cols', F.cols); keepAnchor(() => { layout(); paint(true); }); } };
  /* Puts a newer list in place of this one: same place on the screen, same pictures, no blinking. null: cannot, false: not now. */
  G.swap = async (n, force) => { if (!n.days || !days) return null; if (!force && n.sig === src.sig && JSON.stringify(n.days) === JSON.stringify(days)) return true;
    const sum = n.days.reduce((a, d) => a + d.n, 0), spot = () => { const t = root.scrollTop, s = secs.find(s => s.y + s.h > t); if (t < 60 || !s) return null; const i = Math.min(s.o + s.n - 1, s.o + firstOf(s, Math.max(0, Math.floor((t - s.y - s.head) / (tile + 3))))); return { i: Math.max(0, i + sum - total), off: topOf(s, i - s.o) - t }; };
    const p = spot(), a = p ? Math.max(0, p.i - C * 4) : 0, z = Math.min(sum, a + C * (Math.ceil((root.clientHeight || innerHeight) / tile) * 2 + 4)), got = []; for (let b = Math.floor(a / B); b * B < z; b++) got.push(n.list(b * B, B).then(l => [b, l.map(x => x && photoOf(x))]));
    const ready = await Promise.all(got); if (dead || F.sel || layers.length || F.grid !== G) return false; const q = spot();
    gen++; busyB.clear(); items.length = 0; ready.forEach(([b, l]) => { busyB.add(b); l.forEach((f, i) => { items[b * B + i] = f; }); }); src = n; days = n.days; ended = true;
    nodes.forEach(e => { const im = e.querySelector && e.querySelector('img.ok'); if (im && im._k) keep.set(im._k, im); }); layout(); const s = q && secs.find(s => s.o + s.n > q.i); root.scrollTop = s ? topOf(s, q.i - s.o) - q.off : root.scrollTop; paint(true); keep.clear(); return true; };
  // The first picture of a day takes 2 x 2 cells, the next ones fill the two rows beside it, the rest go on in plain rows.
  const rowOf = (s, k) => !s.big ? Math.floor(k / C) : k === 0 ? 0 : k <= s.side ? Math.floor((k - 1) / (C - 2)) : 2 + Math.floor((k - 1 - s.side) / C);
  const colOf = (s, k) => !s.big ? k % C : k === 0 ? 0 : k <= s.side ? 2 + (k - 1) % (C - 2) : (k - 1 - s.side) % C;
  const firstOf = (s, r) => Math.min(s.n, !s.big ? r * C : r < 2 ? 0 : 1 + s.side + (r - 2) * C);
  const topOf = (s, k) => s.y + s.head + rowOf(s, k) * (tile + 3);
  const layout = () => { const big = F.cols >= 5, w = root.clientWidth || innerWidth, gap = 3; C = w < 560 ? F.cols : Math.min(18, Math.round(F.cols * w / 430)); G.w = w; tile = (w - gap * (C - 1)) / C; secs = [];
    const push = (k, t, n) => { const l = secs[secs.length - 1]; if (l && l.k === k) l.n += n; else secs.push({ k, t, n }); };
    if (days) days.forEach(d => big ? push(d.y + '-' + d.m, monName(d.y, d.m), d.n) : push(d.y + '-' + d.m + '-' + d.d, dayName(d.y, d.m, d.d), d.n));
    else items.forEach(f => { const d = new Date(f.mtime), y = d.getFullYear(), m = d.getMonth() + 1; if (src.flat) push('', '', 1); else if (big) push(y + '-' + m, monName(y, m), 1); else push(y + '-' + m + '-' + d.getDate(), dayName(y, m, d.getDate()), 1); });
    let y = 4, o = 0; secs.forEach(s => { s.head = s.t ? 48 : 0; s.y = y; s.o = o; s.side = 2 * (C - 2); s.big = s.t && (F.cols === 3 || F.cols === 4) && s.n > s.side; s.rows = rowOf(s, s.n - 1) + 1; if (s.big) s.rows = Math.max(2, s.rows); s.h = s.head + s.rows * (tile + gap); y += s.h + (s.t ? 8 : 0); o += s.n; }); total = o; G.tall = y; el.style.height = y + 130 + 'px'; };
  const keepAnchor = fn => { const t = root.scrollTop, s = secs.find(s => s.y + s.h > t), i = s ? Math.min(s.o + s.n - 1, s.o + Math.max(0, Math.floor((t - s.y - s.head) / (tile + 3))) * Math.round((root.clientWidth + 3) / (tile + 3))) : 0; fn(); const n = secs.find(s => s.o + s.n > i); if (n && t > 10) root.scrollTop = topOf(n, i - n.o) - 48; paint(true); };
  async function load(b) { if (dead || b < 0 || busyB.has(b) || (!days && ended && b * B >= items.length)) return; busyB.add(b); const g = gen;
    try { const l = (await src.list(b * B, B)).map(x => x && photoOf(x)); if (dead || g !== gen) return; warned = false;
      if (b === 0 && days && l[0]) { const d = new Date(l[0].mtime), a = days[0]; if (Math.abs(new Date(a.y, a.m - 1, a.d) - new Date(d.getFullYear(), d.getMonth(), d.getDate())) > 2 * 864e5) { days = null; ended = false; } } // the NAS sorts differently: trust the photos, not the calendar
      l.forEach((f, i) => items[b * B + i] = f); if (!days) { if (l.length < B) ended = true; layout(); if (!items.length) el.replaceChildren(h('div', { className: 'empty' }, h('b', null, src.none || 'Здесь пока пусто'), src.none ? '' : 'Чтобы загрузить фото, нажмите стрелку вверху.')); } if (G.onload) G.onload(); paint(true);
    } catch (e) { if (!dead && g === gen) { if (!warned) toast(err(e)); warned = true; setTimeout(() => { if (g !== gen || dead) return; busyB.delete(b); if (root.isConnected && !document.hidden) paint(); }, 5000); } } }
  const tileOf = (i, hero) => { const f = items[i], c = h('div', { className: 'tile' + (f ? '' : ' wait') }); if (!f) return c; const k_ = f.pid + '|' + !!hero, old = keep.get(k_); const im = old || h('img', { alt: '', on: { load: () => im.classList.add('ok'), error: () => { im.remove(); c.append(h('small', null, f.name)); } } }); if (!old) { im._k = k_; im.src = pic(f, false, hero); } c.append(im);
    if (f.video) c.append(h('span', { className: 'pl' }, ic('play'))); if (f.phone) c.append(h('span', { className: 'onp', title: 'Только на телефоне' }, ic('phone'))); c.tabIndex = 0; c.setAttribute('role', F.sel ? 'checkbox' : 'button'); c.setAttribute('aria-label', f.name); if (F.sel) { const on = F.sel.has(f.pid); c.classList.toggle('sel', on); c.setAttribute('aria-checked', String(on)); c.append(tick(on)); } return c; };
  function paint(all) { if (dead) return; const t = root.scrollTop, v = root.clientHeight || innerHeight, a = t - v, z = t + v * 2, want = new Set();
    if (all) { nodes.forEach(n => n.remove()); nodes.clear(); }
    for (const s of secs) { if (s.y + s.h < a) continue; if (s.y > z) break; const hk = 'h' + s.o;
      if (s.t) { want.add(hk); if (!nodes.has(hk)) { const n = h('div', { className: 'gh' }, s.t); n.style.transform = 'translateY(' + s.y + 'px)'; nodes.set(hk, n); el.append(n); } }
      const r0 = Math.max(0, Math.floor((a - s.y - s.head) / (tile + 3))), r1 = Math.min(s.rows, Math.ceil((z - s.y - s.head) / (tile + 3)));
      for (let i = s.o + firstOf(s, r0); i < s.o + (r1 >= s.rows ? s.n : firstOf(s, Math.max(2, r1))); i++) { want.add(i); if (!items[i]) load(Math.floor(i / B)); if (!nodes.has(i)) { const k = i - s.o, hero = s.big && k === 0, n = tileOf(i, hero); n.dataset.i = i; n.style.width = n.style.height = (hero ? tile * 2 + 3 : tile) + 'px'; n.style.transform = 'translate(' + colOf(s, k) * (tile + 3) + 'px,' + topOf(s, k) + 'px)'; nodes.set(i, n); el.append(n); } } }
    nodes.forEach((n, k) => { if (!want.has(k)) { n.remove(); nodes.delete(k); } });
    if (!days && !ended && z > G.tall) load(Math.floor(items.length / B));
    const room = G.tall + 130 - v; knob.hidden = room < v * 4 || !!F.sel; if (!knob.hidden && !drag) knob.style.transform = 'translateY(' + t / room * (v - 190) + 'px)'; G.scroll = t; }
  root.addEventListener('scroll', () => { if (!raf) raf = requestAnimationFrame(() => { raf = 0; paint(); }); });
  let drag = false; const slideTo = e => { const v = root.clientHeight, y = Math.max(0, Math.min(v - 190, e.clientY - root.getBoundingClientRect().top - 24)); knob.style.transform = 'translateY(' + y + 'px)'; root.scrollTop = y / (v - 190) * (G.tall + 130 - v); const s = secs.find(s => s.y + s.h > root.scrollTop); tip.textContent = s ? s.t : ''; };
  knob.addEventListener('pointerdown', e => { drag = true; knob.setPointerCapture(e.pointerId); knob.classList.add('on'); slideTo(e); }); knob.addEventListener('pointermove', e => { if (drag) slideTo(e); }); ['pointerup', 'pointercancel'].forEach(n => knob.addEventListener(n, () => { drag = false; knob.classList.remove('on'); }));
  let timer, px, py; const hit = e => { const n = e.target.closest('.tile'); return n ? items[+n.dataset.i] && +n.dataset.i : null; };
  const toggle = i => { const f = items[i]; if (!F.sel) F.sel = new Map(); F.sel.has(f.pid) ? F.sel.delete(f.pid) : F.sel.set(f.pid, f); if (!F.sel.size) F.sel = null; draw(); };
  el.addEventListener('pointerdown', e => { const i = hit(e); if (i == null || i === false || i === undefined) return; px = e.clientX; py = e.clientY; timer = setTimeout(() => { held = true; native('buzz'); toggle(i); }, 420); });
  el.addEventListener('pointermove', e => { if (Math.abs(e.clientX - px) + Math.abs(e.clientY - py) > 10) clearTimeout(timer); }); ['pointerup', 'pointercancel'].forEach(n => el.addEventListener(n, () => clearTimeout(timer))); el.addEventListener('contextmenu', e => e.preventDefault());
  const tap = i => { if (F.sel) return toggle(i); const v = viewer(i, { count: G.count, at: G.at, need: G.need, acts: photoActs, closed: n => { G.onload = null; const s = secs.find(s => s.o + s.n > n); if (s) { const y = topOf(s, n - s.o); if (y < root.scrollTop || y > root.scrollTop + root.clientHeight - tile) root.scrollTop = y - 120; } setTimeout(photosFresh); } }); let was = !!G.at(i); G.onload = () => { if (!was) { was = true; v.refresh(); } }; };
  el.addEventListener('click', e => { if (held) return; const i = hit(e); if (typeof i === 'number') tap(i); }); el.addEventListener('keydown', e => { if (e.key === 'Enter' || e.key === ' ') { const i = hit(e); if (typeof i === 'number') { e.preventDefault(); tap(i); } } });
  let d0 = 0, c0; const gap2 = e => Math.hypot(e.touches[0].clientX - e.touches[1].clientX, e.touches[0].clientY - e.touches[1].clientY); // pinch changes the number of columns
  root.addEventListener('touchstart', e => { if (e.touches.length === 2) { clearTimeout(timer); d0 = gap2(e); c0 = F.cols; } }, { passive: true }); root.addEventListener('touchmove', e => { if (e.touches.length !== 2 || !d0) return; e.preventDefault(); const n = Math.max(2, Math.min(7, Math.round(c0 * d0 / gap2(e)))); if (n !== F.cols) G.cols(n); }, { passive: false });
  new ResizeObserver(() => { if (!dead && root.isConnected && root.clientWidth && Math.abs(root.clientWidth - (G.w || 0)) > 2) keepAnchor(() => { layout(); paint(true); }); }).observe(root);
  G.start = () => { layout(); paint(true); if (!days) load(0); }; return G;
}

async function photoInfo(f) {
  const s = sheet(s => s.set(h('h2', null, f.name), h('div', { className: 'spin' }))); let x = {};
  try { x = ((await syno(f.space.slice(5) + '.Browse.Item', 1, 'get', { id: [f.pid], additional: ['exif', 'resolution', 'address', 'person', 'tag', 'description'] })).list || [])[0] || {}; } catch (e) { toast(err(e)); }
  const a = x.additional || {}, e = a.exif || {}, r = a.resolution, w = a.address || {};
  const rows = [['Снято', when(f.mtime)], ['Размер', bytes(f.size) + (r && r.width ? ', ' + r.width + ' × ' + r.height : '')], ['Камера', e.camera], ['Объектив', e.lens], ['Съёмка', [e.aperture, e.exposure_time, e.iso && 'ISO ' + e.iso, e.focal_length].filter(Boolean).join(', ')], ['Место', [w.city || w.town || w.village, w.state, w.country].filter(Boolean).join(', ')], ['Люди', (a.person || []).map(p => p.name).filter(Boolean).join(', ')], ['Метки', (a.tag || []).map(t => t.name).join(', ')], ['Описание', a.description]].filter(r => r[1]);
  s.set(h('h2', null, f.name), h('dl', null, rows.map(([k, v]) => [h('dt', null, k), h('dd', null, String(v))])));
}
async function photoDelete(l) {
  if (!await ask('Удалить ' + (l.length === 1 ? '«' + l[0].name + '»' : l.length + ' фото') + '?', 'Файлы удалятся с NAS. Вернуть их можно, только если для этой папки включена корзина DSM.', 'Удалить', 'del')) return false;
  try { await syno(l[0].space.slice(5) + '.Browse.Item', 1, 'delete', { id: l.map(f => f.pid) }); toast('Удалено'); if (l[0].space === F.space) mapGone(l.map(f => f.pid)); return true; } catch (e) { toast(err(e)); return false; }
}
const photoActs = (f, me) => f.phone ? phoneActs(f, me) : [['info', 'Сведения', () => photoInfo(f)], ['trash', 'Удалить', async () => { if (await photoDelete([f])) { closeAll(); photosReload(); } }]];
function photosReload() { if (F.grid) F.grid.stop(); if (F.feed) F.feed.stop(); F.grid = F.feed = null; F.sel = null; F.cache = {}; draw(); }

/* F.stale: true when something changed on the NAS, 'phone' when only on the phone. Waits while pictures are being chosen or something is open on top. */
function photosFresh() { if (!F.stale || S.tab !== 'photos' || S.up || F.sel || layers.length || document.hidden || !S.signed) return; if (F.view === 'feed' && !F.open && F.q == null) feedAgain(); else if (F.stale === true) { F.stale = false; photosReload(); } }
async function feedAgain() { const g = F.grid; if (!g || !g.wrap || !g.key.startsWith('feed') || g.fresh || Date.now() < (g.wait || 0)) return; const why = F.stale; g.fresh = true; F.stale = false; if (why === true) F.cache = {}; let r = false;
  try { const src = await feedSource(); r = g === F.grid ? await g.swap(src, why === true) : false; } catch (e) { g.wait = Date.now() + 8000; } g.fresh = false; if (r === null && why === true && g === F.grid) return photosReload(); if (r === false) F.stale = F.stale || why; else photosFresh(); }

/* Releases of Photos want the unit of the calendar in different forms; the wrong one gives an empty calendar, not an error. */
async function calendar(ask_) { let r = { section: [] }, e0; for (const [v, p] of [[1, { timeline_group_unit: J('day') }], [1, { timeline_group_unit: 'day' }], [2, { timeline_group_unit: J('day') }], [1, {}]]) try { const x = await ask_('Browse.Timeline', v, 'get', p); if ((x.section || []).some(s => (s.list || []).some(i => i.year && i.item_count > 0))) return x; } catch (e) { e0 = e0 || e; if (NETERR.includes(e)) throw e; } if (e0 === 'dsm:102' || e0 === 'dsm:105') throw e0; return r; }
async function feedSource() {
  const days = [], d = await calendar(foto);
  for (const s of d.section || []) for (const x of s.list || []) if (x.item_count > 0) days.push({ y: x.year, m: x.month || 1, d: x.day || 1, n: x.item_count });
  return withPhone({ days: days.length ? days : null, list: async (offset, limit) => (await foto('Browse.Item', 1, 'list', { offset, limit, additional: ADD, sort_by: J('takentime'), sort_direction: J('desc') })).list });
}
const albumSource = o => ({ days: null, list: hideIn(async (offset, limit) => (await foto('Browse.Item', 1, 'list', { offset, limit, additional: ADD, sort_by: J('takentime'), sort_direction: J('desc'), ...o.by })).list) });
const searchSource = q => ({ days: null, none: 'Ничего не нашлось', list: hideIn(async (offset, limit) => (await foto('Search.Search', 1, 'list_item', { keyword: J(q), offset, limit, additional: ADD })).list) });
async function mountGrid(host, make, key) {
  const wait = () => host.replaceChildren(h('div', { className: 'skg', role: 'progressbar', 'aria-label': 'Загрузка' }, Array.from({ length: 24 }, () => h('i'))));
  if (F.grid && F.grid.key === key) { F.grid.host = host; if (!F.grid.wrap) return wait(); const y = F.grid.scroll || 0; host.replaceChildren(F.grid.wrap); F.grid.refresh(); F.grid.root.scrollTop = y; F.grid.refresh(); return; }
  if (F.grid && F.grid.key.startsWith('feed') && F.grid.wrap) F.feed = F.grid; else if (F.grid) F.grid.stop(); // the feed keeps its place while an album or a search is open
  if (F.feed && F.feed.key === key) { F.grid = F.feed; F.feed = null; return mountGrid(host, make, key); }
  F.grid = null; wait();
  const g = F.grid = { key, host, wrap: null, stop() { this.gone = true; } }; let src;
  try { src = await make(); } catch (e) { if (e !== 'dsm:103') { if (!g.gone) { F.grid = null; F.net = comes(e); g.host.replaceChildren(sorry(e)); } return; } } // 103: no calendar on this version, go page by page
  if (g.gone) return;
  const p = photoGrid(src || { days: null, list: async (offset, limit) => (await foto('Browse.Item', 1, 'list', { offset, limit, additional: ADD })).list }); p.key = key; p.host = g.host; F.grid = p; p.host.replaceChildren(p.wrap); p.start(); photosFresh();
}
const sorry = e => h('div', { className: 'empty' }, h('b', null, e === 'dsm:102' ? 'Synology Photos не установлен' : 'Фото не открылись'), e === 'dsm:102' ? 'Установите пакет Synology Photos в Центре пакетов DSM 7.' : String(e).endsWith(':801') || e === 'dsm:105' ? 'У этой учётной записи нет доступа к этому разделу.' : err(e), h('div', { className: 'btns' }, h('button', { className: 'btn go', on: { click: photosReload } }, 'Повторить')));

const LISTS = {
  albums: { title: 'Альбомы', load: async () => (await syno('Foto.Browse.Album', 1, 'list', { offset: 0, limit: 500, sort_by: J('create_time'), sort_direction: J('desc'), additional: ['thumbnail'] })).list.map(a => ({ id: a.id, name: a.name, n: a.item_count, th: a.additional && a.additional.thumbnail, by: a.passphrase ? { passphrase: J(a.passphrase) } : { album_id: a.id }, space: 'SYNO.Foto', album: true })), none: 'Выделите фото в ленте и соберите первый альбом.' },
  people: { title: 'Люди', load: async () => (await foto('Browse.Person', 1, 'list', { offset: 0, limit: 500, additional: ['thumbnail'] })).list.map(a => ({ id: a.id, name: a.name || 'Без имени', n: a.item_count, th: a.additional && a.additional.thumbnail, face: true, by: { person_id: a.id } })), none: 'Photos ещё не нашёл лиц. Распознавание включается в настройках Photos.' },
  places: { title: 'Места', load: async () => (await foto('Browse.Geocoding', 1, 'list', { offset: 0, limit: 500, additional: ['thumbnail'] })).list.map(a => ({ id: a.id, name: a.name, n: a.item_count, th: a.additional && a.additional.thumbnail, by: { geocoding_id: a.id } })), none: 'У фотографий нет координат съёмки.' }
};
async function mountCards(host, k) {
  const L = LISTS[k], key = k + F.space; let l = F.cache[key];
  if (!l) { host.replaceChildren(h('div', { className: 'skg two' }, Array.from({ length: 6 }, () => h('i')))); try { l = F.cache[key] = await L.load(); } catch (e) { if (host.isConnected) { F.net = NETERR.includes(e); host.replaceChildren(sorry(e)); } return; } if (!host.isConnected) return; }
  const lk = k === 'albums' ? locked() : []; host.replaceChildren(h('div', { className: 'scroll', id: 'list' }, l.length ? h('div', { className: 'cards' + (k === 'people' ? ' faces' : '') }, l.map(a => { const shut_ = !!a.album && lk.includes(a.id), im = !shut_ && a.th && a.th.cache_key ? h('img', { alt: '', loading: 'lazy', on: { error: () => im.remove() } }) : null; if (im) im.src = pic({ space: a.space || F.space, unit: a.th.unit_id, key: a.th.cache_key });
    return h('button', { className: 'card', on: { click: () => albumOpen(a) } }, h('span', { className: 'cv' }, ic(shut_ ? 'lock' : k === 'people' ? 'users' : 'album'), im), h('span', { className: 'nm' }, a.name), h('span', { className: 'mt' }, shut_ ? 'Закрыт' : a.n != null ? String(a.n) : '')); })) : h('div', { className: 'empty' }, h('b', null, 'Здесь пока пусто'), L.none), h('div', { className: 'pad' })));
}
async function makeAlbum(l) { const n = await askName('Новый альбом', '', 'Создать'); if (!n) return; try { await syno('Foto.Browse.NormalAlbum', 1, 'create', { name: J(n), item: l.map(f => f.pid) }); toast('Альбом «' + n + '» создан'); F.cache = {}; F.sel = null; draw(); } catch (e) { toast(err(e)); } }

function spaceSheet() { sheet(s => s.set(h('h2', null, 'Какие фото показывать'), [['SYNO.Foto', 'Мои фото', 'Видны только вам'], ['SYNO.FotoTeam', 'Общие фото', 'Общее пространство для семьи или команды']].map(([k, t, d]) => { const o = opt('photo', t, d, () => { s.close(); F.space = k; mem.set('space', k); photosReload(); }, F.space === k ? 'on' : ''); if (F.space === k) o.append(ic('check')); return o; }), h('label', { className: 'sw' }, ic('phone'), h('span', null, 'Снимки телефона рядом', h('small', null, 'За 60 дней, если их ещё нет на NAS')), h('input', { type: 'checkbox', className: 'tg', role: 'switch', checked: mem.get('mixed', true) && !!S.backup.allowed, on: { change: e => { const on = e.target.checked; mem.set('mixed', on); if (on && !S.backup.allowed) { waitMedia = ok => { S.backup.allowed = ok; if (ok) photosReload(); else toast('Без доступа ко всем фото это не работает'); }; s.close(); return native('media'); } s.close(); photosReload(); } } })))); }
function photoPick() { target = F.space; S.pickTo = null; native('pick', { kind: 'photos' }); }

function backupSheet() {
  sheet(s => {
    let ed = null; const show = () => { const b = S.backup, own = b.on && b.nas === S.cur, c = ed || { always: !!b.always, wifi: b.wifi, charge: b.charge, camera: b.camera, old: false }; ed = c;
      const sw = (k, t, d) => h('label', { className: 'sw' }, h('span', null, t, d && h('small', null, d)), h('input', { type: 'checkbox', className: 'tg', role: 'switch', checked: c[k], on: { change: e => { c[k] = e.target.checked; if (own) save(true).then(() => { if (k === 'always' && c.always) { if (S.backup.exempt === false) native('battery'); } }); } } }));
      const save = async on => { try { S.backup = await native('backup', { on, ...c }); show(); draw(); } catch (e) { toast(err(e)); } };
      const go2 = async () => { if (!S.backup.allowed) { waitMedia = ok => { if (ok) { S.backup.allowed = true; save(true); } else toast('Без доступа ко всем фото автозагрузка не работает. Разрешите его в настройках приложения.'); }; native('media'); } else save(true); };
      const st = b.running ? 'Загружаем ' + (b.done + 1) + ' из ' + b.total + (b.name ? ': ' + b.name : '') : b.error === 'paused' ? err('paused') : b.error === 'permission' ? 'Нет доступа к фото телефона.' : b.error ? 'Остановились: ' + err(b.error) : b.last ? 'Последняя проверка: ' + when(b.last) : 'Ещё не запускалась';
      s.set(h('h2', null, 'Автозагрузка фото'), h('p', null, 'Новые снимки попадают в «Мои фото» на этом NAS вскоре после съёмки. С телефона ничего не удаляется.'),
        b.on && !own && h('div', { className: 'warn' }, 'Сейчас автозагрузка настроена на другой NAS. Выключите её там, чтобы включить здесь.'),
        own && h('div', { className: 'warn', role: 'status' }, st, h('br'), 'Загружено: ' + b.sent + (b.had ? ', уже были на NAS: ' + b.had : '') + (b.failed ? ', не удалось: ' + b.failed + '. Повторим их по кнопке «Загрузить сейчас»' : '')),
        (!b.on || own) && [!own && h('div', { className: 'seg' }, [[false, 'Только новые'], [true, 'И все старые']].map(([v, t]) => h('button', { className: c.old === v ? 'on' : '', on: { click: () => { c.old = v; show(); } } }, t))),
          sw('camera', 'Только снимки камеры', 'Без скриншотов и картинок из мессенджеров'), sw('always', 'Всегда в фоне', 'Надёжнее, но в шторке останется уведомление'), sw('wifi', 'Только по Wi-Fi'), sw('charge', 'Только на зарядке'),
          own && b.exempt === false && h('div', { className: 'warn' }, 'Android экономит батарею и может откладывать загрузку.', h('button', { className: 'btn', style: { display: 'block', 'margin-top': '12px' }, on: { click: () => native('battery') } }, 'Снять ограничение')),
          h('div', { className: 'btns' }, own ? [h('button', { className: 'btn', on: { click: () => save(false) } }, 'Выключить'), b.running ? h('button', { className: 'btn', on: { click: () => native('backupStop') } }, 'Остановить') : h('button', { className: 'btn go', on: { click: () => native('backupNow') } }, 'Загрузить сейчас')] : h('button', { className: 'btn go', on: { click: go2 } }, 'Включить'))]); };
    show(); s.live = show; /* back from the system settings */ const seen = () => { if (!document.hidden && document.contains(s.el || $('.sh'))) native('backupGet').then(b => { if (b) { S.backup = b; show(); } }).catch(() => {}); else if (!document.hidden) document.removeEventListener('visibilitychange', seen); }; document.addEventListener('visibilitychange', seen);
  }, () => { if (S.tab === 'photos') draw(); });
}
let waitMedia = null;

function drawPhotos() { F.net = false;
  const host = h('div', { className: 'host ' + slide }), b = S.backup; let top, chips = null;
  if (F.sel) top = h('div', { className: 'top in' }, ib('x', 'Снять выделение', () => { F.sel = null; draw(); }), h('h1', null, 'Выбрано: ' + F.sel.size));
  else if (F.q != null) { const i = h('input', { className: 'find', type: 'search', enterKeyHint: 'search', value: F.q, placeholder: 'Место, имя, камера, метка', 'aria-label': 'Поиск фото' }); top = h('form', { className: 'top in', on: { submit: e => { e.preventDefault(); F.q = i.value.trim(); i.blur(); if (F.q) draw(); } } }, ib('back', 'Закрыть поиск', () => { F.q = null; draw(); }), i, h('button', { type: 'submit', className: 'ib', 'aria-label': 'Найти' }, ic('search'))); }
  else if (F.open) top = h('div', { className: 'top in' }, ib('back', 'Назад', photosBack), h('h1', null, F.open.name), F.view === 'albums' && ib('lock', locked().includes(F.open.id) ? 'Снова показывать альбом' : 'Закрыть альбом отпечатком', () => albumLock(F.open)));
  else { top = h('div', { className: 'top' }, h('h1', null, h('button', { className: 'pickh', on: { click: spaceSheet } }, F.space === 'SYNO.Foto' ? 'Мои фото' : 'Общие фото', ic('chev'))), ib('search', 'Поиск', finder), ib('up', 'Загрузить', photoPick), ib('cloud', 'Автозагрузка', backupSheet), ib('more', 'Ещё', () => acts('Фото', '', [['copy', 'Найти дубликаты', 'Одинаковые снимки', dupPage], ['broom', 'Освободить место на телефоне', 'Снимки, которые уже на NAS', () => freePage()], TV.on && ['cast', 'Показ на телевизоре', TV.on.name, tvPage]])));
    chips = h('div', { className: 'chips' }, [['feed', 'Лента'], ['memory', 'Воспоминания'], ['map', 'Карта'], ...Object.keys(LISTS).map(k => [k, LISTS[k].title])].map(([k, t]) => h('button', { className: 'chip' + (F.view === k ? ' main' : ''), 'aria-pressed': String(F.view === k), on: { click: () => { F.view = k; draw(); } } }, t))); }
  const l = F.sel ? [...F.sel.values()] : [];
  const el = h('div', { className: 'page ph' }, top, chips, !F.sel && !F.open && F.q == null && b.running && b.total > 0 && h('button', { className: 'note bk', on: { click: backupSheet } }, 'Автозагрузка: ' + b.done + ' из ' + b.total, h('span', { className: 'bar' }, h('i', { style: { width: (b.total ? b.done / b.total * 100 : 0) + '%' } }))), host,
    F.sel && selActs(l.some(f => f.phone) ? [['up', 'Загрузить на NAS', () => phoneUp(l.filter(f => f.phone))]] : [['share', 'Отправить', () => { if (l.length > 1) return toast('Отправить можно по одному. Несколько фото лучше скачать.'); give('share', l); toast('Готовим файл к отправке'); }], ['down', 'Скачать', async () => { await give('download', l); F.sel = null; toast('Скачиваем: ' + files(l.length)); draw(); }], F.space === 'SYNO.Foto' && ['album', 'В альбом', () => makeAlbum(l)], ['trash', 'Удалить', async () => { if (await photoDelete(l)) photosReload(); }]].filter(Boolean)));
  queueMicrotask(() => { if (!host.isConnected) return; if (F.q) mountGrid(host, () => searchSource(F.q), 'q' + F.q + F.space); else if (F.q === '') host.replaceChildren(h('div', { className: 'empty' }, 'Введите, что ищете.')); else if (F.open) mountGrid(host, () => albumSource(F.open), 'o' + F.open.id + F.view); else if (F.view === 'feed') mountGrid(host, feedSource, 'feed' + F.space); else if (F.view === 'memory') mountMemories(host); else if (F.view === 'map') mountMap(host); else mountCards(host, F.view); });
  queueMicrotask(photosFresh); return el;
}
function photosBack() { if (F.sel) F.sel = null; else if (F.q != null) F.q = null; else if (F.open) { F.open = null; slide = 'rew'; } else return false; draw(); return true; }
