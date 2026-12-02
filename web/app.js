// Sudoku Níveis — telas, partida e progresso (salvo no próprio aparelho).
'use strict';

const $ = (s, el = document) => el.querySelector(s);
const app = $('#app');
const esc = s => String(s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

// ---------------------------------------------------------------- dados
const KEY = 'sudokuNiveis.v1';
const P = (() => {
  let d = {};
  try { d = JSON.parse(localStorage.getItem(KEY)) || {}; } catch (e) { d = {}; }
  return Object.assign({ best: {}, history: [], sug: [], days: [], saved: null, theme: 'system', vib: true }, d);
})();
const save = () => localStorage.setItem(KEY, JSON.stringify(P));
const day = (t = new Date()) => `${t.getFullYear()}-${String(t.getMonth() + 1).padStart(2, '0')}-${String(t.getDate()).padStart(2, '0')}`;

const completedIn = (t, l) => { let c = 0; for (let g = 1; g <= GAMES_PER_LEVEL; g++) if (P.best[trackKey(t, l, g)]) c++; return c; };
const isUnlocked = (t, l) => l === 1 || completedIn(t, l - 1) === GAMES_PER_LEVEL;
const highestUnlocked = t => { let l = 1; while (l < TRACKS[t].levels && isUnlocked(t, l + 1)) l++; return l; };
function nextGame(t) {
  for (let l = 1; l <= highestUnlocked(t); l++) for (let g = 1; g <= GAMES_PER_LEVEL; g++) if (!P.best[trackKey(t, l, g)]) return [l, g];
  return null;
}
const completedTotal = t => { let s = 0; for (let l = 1; l <= TRACKS[t].levels; l++) s += completedIn(t, l); return s; };
const totalScore = () => Object.values(P.best).reduce((a, b) => a + b.s, 0);
const totalStars = () => Object.values(P.best).reduce((a, b) => a + b.st, 0);
function streak() {
  const set = new Set(P.days), d = new Date();
  if (!set.has(day(d))) { d.setDate(d.getDate() - 1); if (!set.has(day(d))) return 0; }
  let n = 0;
  while (set.has(day(d))) { n++; d.setDate(d.getDate() - 1); }
  return n;
}
function record(r) {
  P.history.push(r);
  while (P.history.length > 1500) P.history.shift();
  if (r.w) {
    const today = day(new Date(r.d));
    if (!P.days.includes(today)) { P.days.push(today); P.days = P.days.slice(-800); }
    const k = trackKey(r.tr, r.l, r.g), old = P.best[k];
    if (!old || r.s > old.s) P.best[k] = { s: r.s, st: Math.max(r.st, old ? old.st : 0), t: old ? Math.min(old.t, r.t) : r.t };
    else P.best[k] = { s: old.s, st: Math.max(old.st, r.st), t: Math.min(old.t, r.t) };
  }
}

// ---------------------------------------------------------------- tema e avisos
const mq = matchMedia('(prefers-color-scheme: dark)');
const isDark = () => P.theme === 'dark' || (P.theme === 'system' && mq.matches);
function applyTheme() {
  document.documentElement.dataset.dark = isDark() ? '1' : '0';
  $('meta[name=theme-color]').content = isDark() ? '#0F121A' : '#F4F6FB';
}
mq.addEventListener?.('change', applyTheme);
applyTheme();
let toastT = 0;
function toast(msg) {
  document.querySelector('.toast')?.remove();
  const t = document.createElement('div'); t.className = 'toast'; t.textContent = msg; document.body.appendChild(t);
  clearTimeout(toastT); toastT = setTimeout(() => t.remove(), 2200);
}
const vibrate = () => { if (P.vib) try { navigator.vibrate?.(60); } catch (e) { /* iPhone não vibra pelo navegador */ } };
const starStr = n => '★'.repeat(n) + '☆'.repeat(3 - n);

// ---------------------------------------------------------------- navegação (botão voltar do celular também)
let screen = { name: 'home' };
history.replaceState(screen, '');
function go(s) { leave(); screen = s; history.pushState(s, ''); render(); }
function back() { history.back(); }
addEventListener('popstate', e => { leave(); closeDialog(); screen = e.state || { name: 'home' }; render(); });
const topbar = (title, action = '') => `<div class="topbar"><button class="back" data-back aria-label="Voltar">←</button><h2>${title}</h2>${action}</div>`;

function render() {
  window.scrollTo(0, 0);
  ({ home: renderHome, levels: renderLevels, level: renderLevel, play: renderPlay, history: renderHistory, sug: renderSug, settings: renderSettings })[screen.name]();
  app.querySelectorAll('[data-back]').forEach(b => b.onclick = back);
}

// ---------------------------------------------------------------- início
function renderHome() {
  const s = streak(), played = P.days.includes(day()), sv = P.saved;
  const savedLabel = sv ? (sv.track === 'classic' ? `Nível ${sv.level} · Jogo ${sv.index}` : `${TRACKS.growing.shape(sv.level).label} · Nível ${sv.level} · Jogo ${sv.index}`) : '';
  const mode = t => {
    const T = TRACKS[t], nx = nextGame(t), done = completedTotal(t), total = T.levels * GAMES_PER_LEVEL;
    return `<div class="card mb"><div class="row"><span class="big-ico">${T.icon}</span><div class="grow"><b style="font-size:18px">${T.title}</b><div class="small muted">${T.sub}</div></div></div>
      <div class="row mt"><div class="bar"><i style="width:${done / total * 100}%"></i></div><b class="small">${done}/${total}</b></div>
      <div class="row mt">${nx ? `<button class="btn primary" style="flex:1.4" data-play="${t}:${nx[0]}:${nx[1]}">${t === 'classic' ? `Jogar N${nx[0]} · J${nx[1]}` : `Jogar ${T.shape(nx[0]).label} · N${nx[0]}`}</button>`
        : '<b class="accent" style="flex:1.4">🏆 Modo completo!</b>'}<button class="btn secondary" style="flex:1" data-go="levels:${t}">Níveis</button></div></div>`;
  };
  const item = (ico, t, sub, to) => `<button class="card mb" data-go="${to}"><div class="row"><span style="font-size:26px">${ico}</span><div class="grow"><b style="font-size:17px">${t}</b><div class="small muted">${sub}</div></div><span class="chev">›</span></div></button>`;
  app.innerHTML = `
    <div class="home-head"><div class="grow"><h1>Sudoku Níveis</h1><div class="muted">${totalScore()} pontos · ⭐ ${totalStars()}</div></div>
      <button class="icon-btn" id="theme" aria-label="Tema">${isDark() ? '☀️' : '🌙'}</button></div>
    <div class="pad">
      <div class="card" style="margin-top:16px"><div class="row"><span style="font-size:34px">🔥</span><div class="grow"><b style="font-size:18px">${s === 1 ? '1 dia seguido' : `${s} dias seguidos`}</b>
        <div class="small ${played ? 'accent' : 'muted'}">${played ? '✓ Você já jogou hoje. Volte amanhã!' : 'Jogue hoje para manter a sequência.'}</div></div></div></div>
      ${sv ? `<button class="btn primary wide tall" style="margin-top:16px" data-play="${sv.track}:${sv.level}:${sv.index}">▶ Continuar · ${savedLabel}</button>` : ''}
      <div class="sec">Modos de jogo</div>
      ${mode('classic')}${mode('growing')}
      ${item('📈', 'Histórico de pontuação', `${P.history.length} partidas registradas`, 'history')}
      ${item('💬', 'Sugestões', 'Anote ideias para melhorar o jogo', 'sug')}
      ${item('⚙️', 'Configurações', 'Tema e vibração', 'settings')}
      <p class="small muted center">Seu progresso é salvo automaticamente neste aparelho.</p>
    </div>`;
  $('#theme').onclick = () => { P.theme = isDark() ? 'light' : 'dark'; save(); applyTheme(); renderHome(); };
  bindNav();
}
function bindNav() {
  app.querySelectorAll('[data-go]').forEach(b => b.onclick = () => {
    const [name, a, c] = b.dataset.go.split(':');
    go(name === 'levels' ? { name, track: a } : name === 'level' ? { name, track: a, level: +c } : { name });
  });
  app.querySelectorAll('[data-play]').forEach(b => b.onclick = () => { const [t, l, g] = b.dataset.play.split(':'); startGame(t, +l, +g); });
}

// ---------------------------------------------------------------- níveis
function renderLevels() {
  const t = screen.track, T = TRACKS[t], top = highestUnlocked(t);
  app.innerHTML = `${topbar(t === 'classic' ? 'Níveis · Clássico' : 'Níveis · Crescente')}
    <p class="pad small muted" style="margin:0">Conclua os 10 jogos de um nível para liberar o próximo.</p>
    <div class="lv-grid">${Array.from({ length: T.levels }, (_, k) => {
      const l = k + 1, open = isUnlocked(t, l), done = completedIn(t, l), full = done === GAMES_PER_LEVEL;
      const sub = t === 'growing' ? T.shape(l).label + (open ? ` · ${done}` : '') : open ? `${done}/10` : l;
      return `<button class="lv ${full ? 'full' : open ? '' : 'locked'} ${l === top && !full ? 'top' : ''}" data-l="${l}" data-open="${open ? 1 : 0}"><b>${open ? l : '🔒'}</b><small>${sub}</small></button>`;
    }).join('')}</div>`;
  app.querySelector('.lv-grid').onclick = e => {
    const b = e.target.closest('[data-l]'); if (!b) return;
    const l = +b.dataset.l;
    if (b.dataset.open === '1') go({ name: 'level', track: t, level: l }); else toast(`Conclua os 10 jogos do nível ${l - 1} para liberar`);
  };
  const cur = app.querySelector('.lv.top');
  if (cur) cur.scrollIntoView({ block: 'center' });
}

function renderLevel() {
  const { track: t, level: l } = screen, T = TRACKS[t], sh = T.shape(l), done = completedIn(t, l), sv = P.saved;
  app.innerHTML = `${topbar(T.levelName(l))}
    <div class="pad"><div class="muted">Tabuleiro ${sh.label} (números 1–${sh.n}) · ${T.clues(l)} pistas · meta ${formatTime(T.par(l))}</div>
      <div class="bar" style="margin-top:6px;flex:none"><i style="width:${done * 10}%"></i></div>
      <div class="small" style="margin-top:6px">${done} de 10 concluídos${done === 10 && l < T.levels ? ` · nível ${l + 1} liberado ✓` : ''}</div></div>
    <div class="g-grid">${Array.from({ length: GAMES_PER_LEVEL }, (_, k) => {
      const g = k + 1, b = P.best[trackKey(t, l, g)], prog = sv && sv.track === t && sv.level === l && sv.index === g;
      return `<button class="card" data-play="${t}:${l}:${g}"><b>Jogo ${g}</b>${b
        ? `<div class="stars">${starStr(b.st)}</div><div class="small muted">${b.s} pts · ${formatTime(b.t)}</div>`
        : `<div class="stars off">☆☆☆</div><div class="small ${prog ? 'accent' : 'muted'}">${prog ? '▶ Em andamento' : 'Não jogado'}</div>`}</button>`;
    }).join('')}</div>`;
  bindNav();
}

// ---------------------------------------------------------------- partida
let G = null, paused = false, outcome = null, timer = 0, flash = new Set(), flashT = 0;
function saveGame() { if (G && !G.finished && !G.lost) { P.saved = G.toJSON(); save(); } }
function leave() { clearInterval(timer); timer = 0; if (screen.name === 'play' && G) saveGame(); }
document.addEventListener('visibilitychange', () => { if (document.hidden && screen.name === 'play' && G && !outcome) { paused = true; saveGame(); drawPlay(); } });

function startGame(t, l, g) {
  if (!isUnlocked(t, l)) return;
  const sv = P.saved;
  const restored = sv && sv.track === t && sv.level === l && sv.index === g ? Game.fromJSON(sv) : null;
  if (screen.name === 'play') { leave(); history.replaceState({ name: 'play' }, ''); screen = { name: 'play' }; }
  else { leave(); screen = { name: 'play' }; history.pushState(screen, ''); }
  G = null; outcome = null; paused = false;
  app.innerHTML = `${topbar('Carregando…')}<div class="loading"><div class="spin"></div>Gerando tabuleiro…</div>`;
  app.querySelector('[data-back]').onclick = back;
  setTimeout(() => {
    if (screen.name !== 'play') return;
    if (restored) G = restored;
    else { const pz = generateGame(t, l, g); G = new Game(t, l, g, pz.givens, pz.solution); }
    saveGame();
    renderPlay();
  }, 30);
}

function renderPlay() {
  if (!G) { screen = { name: 'home' }; history.replaceState(screen, ''); return renderHome(); }
  const title = G.track === 'classic' ? `Nível ${G.level} · Jogo ${G.index}/10` : `${G.shape.label} · N${G.level} · J${G.index}/10`;
  const n = G.n;
  app.innerHTML = `${topbar(title, '<button class="pause" id="pause"></button>')}
    <div class="stats"><div class="stat" id="stErr"><small>Erros</small><b></b></div><div class="stat"><small>Pistas</small><b>${G.givens.filter(v => v).length}</b></div>
      <div class="stat"><small>Meta</small><b>${formatTime(TRACKS[G.track].par(G.level))}</b></div><div class="stat end"><small>Tempo</small><b id="time"></b></div></div>
    <div class="board-wrap"><div class="board" id="board" style="grid-template-columns:repeat(${n},1fr);grid-template-rows:repeat(${n},1fr)"></div>
      <div class="paused-cover" id="pcover" hidden><h3>Jogo pausado</h3><p class="muted">O tempo está parado.</p><button class="btn primary" id="resume">Continuar</button></div></div>
    <div class="tools"><button class="tool" id="undo"><span>↶</span>Desfazer</button><button class="tool" id="erase"><span>⌫</span>Apagar</button>
      <button class="tool" id="notes"><span>✎</span><em style="font-style:normal"></em></button><button class="tool" id="hint"><span>💡</span><em style="font-style:normal"></em></button></div>
    <div class="keys" id="keys">${Array.from({ length: n }, (_, k) => `<button class="key" data-d="${k + 1}"><b>${k + 1}</b><small></small></button>`).join('')}</div>
    <p class="small muted center" id="tipSel">Toque numa célula e depois no número.</p>`;
  app.querySelector('[data-back]').onclick = back;
  const board = $('#board');
  const fs = Math.max(12, Math.min(34, (Math.min(innerWidth, 620) - 30) / n * 0.58));
  board.style.fontSize = fs + 'px';
  board.innerHTML = Array.from({ length: G.shape.cells }, (_, i) => {
    const r = G.shape.row[i], c = G.shape.col[i];
    const cls = [(c + 1) % G.shape.bc === 0 && c < n - 1 ? 'br' : '', (r + 1) % G.shape.br === 0 && r < n - 1 ? 'bb' : '', c === n - 1 ? 'last-c' : '', r === n - 1 ? 'last-r' : ''].join(' ');
    return `<div class="c ${cls}" data-i="${i}"></div>`;
  }).join('');
  board.onclick = e => { const c = e.target.closest('[data-i]'); if (!c || paused || outcome) return; if (!G.finished && !G.lost) { G.selected = +c.dataset.i; drawPlay(); } };
  $('#keys').onclick = e => { const k = e.target.closest('[data-d]'); if (!k || k.disabled || paused || outcome) return; const cell = G.selected; handle(G.place(+k.dataset.d), cell); };
  $('#undo').onclick = () => { if (!paused && G.undo()) { saveGame(); drawPlay(); } };
  $('#erase').onclick = () => { if (!paused) handle(G.erase(), G.selected); };
  $('#notes').onclick = () => { if (!paused) { G.notesMode = !G.notesMode; saveGame(); drawPlay(); } };
  $('#hint').onclick = () => { if (paused) return; const i = G.hint(); if (i >= 0) handle(G.finished ? 'win' : 'correct', i); };
  $('#pause').onclick = () => { paused = !paused; drawPlay(); };
  $('#resume').onclick = () => { paused = false; drawPlay(); };
  clearInterval(timer);
  timer = setInterval(() => {
    if (paused || outcome || G.finished || G.lost || document.hidden) return;
    G.timeSec++; $('#time').textContent = formatTime(G.timeSec);
    if (G.timeSec % 10 === 0) saveGame();
  }, 1000);
  drawPlay();
}

function handle(m, cell) {
  if (m === 'correct') {
    const units = G.completedUnits(cell);
    if (units.length) doFlash(units.flat());
    saveGame();
  } else if (m === 'wrong') { vibrate(); saveGame(); }
  else if (m === 'win') { doFlash(Array.from({ length: G.shape.cells }, (_, i) => i)); finishGame(); }
  else if (m === 'lose') { vibrate(); finishGame(); }
  else saveGame();
  drawPlay();
}
function doFlash(cells) { flash = new Set(cells); clearTimeout(flashT); drawPlay(); flashT = setTimeout(() => { flash = new Set(); drawPlay(); }, 450); }

function drawPlay() {
  if (!G || screen.name !== 'play' || !$('#board')) return;
  const sel = G.selected, vSel = sel >= 0 ? G.values[sel] : 0, S = G.shape;
  $('#pause').textContent = paused ? '▶ Continuar' : '❚❚ Pausar';
  $('#pause').hidden = !!outcome;
  $('#pcover').hidden = !paused;
  $('#time').textContent = formatTime(G.timeSec);
  $('#stErr b').textContent = `${G.errors}/${MAX_ERRORS}`;
  $('#stErr').classList.toggle('bad', G.errors > 0);
  const cells = $('#board').children;
  for (let i = 0; i < S.cells; i++) {
    const el = cells[i], v = G.values[i];
    let st = '';
    if (!paused && sel >= 0) {
      if (S.row[i] === S.row[sel] || S.col[i] === S.col[sel] || S.box[i] === S.box[sel]) st = 'peer';
      if (vSel && v === vSel) st = 'same';
      if (i === sel) st = 'sel';
    }
    el.classList.remove('peer', 'same', 'sel', 'wrong', 'given', 'flash');
    if (st) el.classList.add(st);
    if (!paused && G.isWrong(i)) el.classList.add('wrong');
    if (G.isGiven(i)) el.classList.add('given');
    if (flash.has(i)) el.classList.add('flash');
    if (paused) { el.innerHTML = ''; continue; }
    if (v) el.textContent = v;
    else if (G.notes[i]) {
      const m = G.notes[i];
      el.innerHTML = `<div class="notes" style="grid-template-columns:repeat(${S.bc},1fr);grid-template-rows:repeat(${S.br},1fr);font-size:${Math.max(8, parseFloat($('#board').style.fontSize) * 0.42)}px">${Array.from({ length: G.n }, (_, k) => { const d = k + 1; return m & (1 << d) ? `<span class="${d === vSel ? 'hl' : ''}">${d}</span>` : '<span></span>'; }).join('')}</div>`;
    } else el.textContent = '';
  }
  const rem = G.remaining();
  [...$('#keys').children].forEach((k, j) => {
    const d = j + 1, done = rem[d] <= 0;
    k.disabled = done || paused;
    k.classList.toggle('notes-mode', G.notesMode);
    k.querySelector('small').textContent = done ? '✓' : rem[d];
  });
  $('#undo').disabled = !G.history.length;
  $('#notes').classList.toggle('on', G.notesMode);
  $('#notes em').textContent = G.notesMode ? 'Notas: ON' : 'Notas: OFF';
  $('#hint em').textContent = `Dica${G.hints ? ` (${G.hints})` : ''}`;
  $('#tipSel').hidden = sel >= 0 || paused;
}

function finishGame() {
  const won = G.finished, t = G.track, T = TRACKS[t];
  const before = P.best[trackKey(t, G.level, G.index)]?.s ?? null;
  const wasUnlocked = G.level < T.levels && isUnlocked(t, G.level + 1);
  const r = { l: G.level, g: G.index, s: won ? G.score() : 0, st: won ? G.stars() : 0, t: G.timeSec, e: G.errors, h: G.hints, d: Date.now(), w: won, tr: t };
  record(r);
  if (P.saved && P.saved.track === t && P.saved.level === G.level && P.saved.index === G.index) P.saved = null;
  const unlocked = won && G.level < T.levels && !wasUnlocked && isUnlocked(t, G.level + 1) ? G.level + 1 : null;
  save();
  outcome = { won, ...r, before, unlocked };
  clearInterval(timer);
  setTimeout(showOutcome, won ? 500 : 250);
}

function nextAfterCurrent() {
  for (let i = G.index + 1; i <= GAMES_PER_LEVEL; i++) if (!P.best[trackKey(G.track, G.level, i)]) return [G.level, i];
  return nextGame(G.track);
}

function showOutcome() {
  const o = outcome; if (!o || screen.name !== 'play') return;
  const done = completedIn(G.track, G.level), nx = o.won ? nextAfterCurrent() : null;
  const d = document.createElement('div');
  d.className = 'dialog'; d.id = 'dlg';
  d.innerHTML = `<div class="dialog-c"><h3>${o.won ? '🏆 Parabéns!' : '💔 Fim de jogo'}</h3>${o.won
    ? `<div class="big">${starStr(o.st)}</div><div class="pts">${o.s} pontos</div>
       ${o.before === null || o.s > o.before ? '<div class="accent">✨ Melhor pontuação neste jogo!</div>' : `<div class="muted">Seu recorde aqui: ${o.before} pts</div>`}
       <p class="muted">Tempo ${formatTime(o.t)} · Erros ${o.e} · Dicas ${o.h}</p>
       ${o.unlocked ? `<p class="accent" style="font-size:18px;font-weight:700">🔓 Nível ${o.unlocked} desbloqueado!</p>` : done < 10 ? `<p><b>Nível ${G.level}: ${done}/10 concluídos</b></p>` : ''}`
    : `<p>Você cometeu ${MAX_ERRORS} erros.<br>Tente o mesmo tabuleiro de novo!</p>`}
    <div class="acts"><button class="btn secondary" id="dBack">Voltar</button>${o.won ? (nx ? `<button class="btn primary" id="dNext">Próximo: N${nx[0]} · J${nx[1]}</button>` : '') : '<button class="btn primary" id="dRetry">Tentar de novo</button>'}</div></div>`;
  document.body.appendChild(d);
  $('#dBack').onclick = () => { closeDialog(); back(); };
  if ($('#dNext')) $('#dNext').onclick = () => { closeDialog(); startGame(G.track, nx[0], nx[1]); };
  if ($('#dRetry')) $('#dRetry').onclick = () => { closeDialog(); G = new Game(G.track, G.level, G.index, G.givens, G.solution); outcome = null; paused = false; saveGame(); renderPlay(); };
}
function closeDialog() { $('#dlg')?.remove(); }

// ---------------------------------------------------------------- histórico
function renderHistory() {
  const wins = P.history.filter(r => r.w).length, best = Math.max(0, ...P.history.filter(r => r.w).map(r => r.s));
  const fmt = d => new Date(d).toLocaleString('pt-BR', { day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit' });
  const box = (l, v) => `<div class="card"><small>${l}</small><b>${v}</b></div>`;
  app.innerHTML = `${topbar('Histórico de pontuação')}<div class="pad">
    <div class="statgrid">${box('Pontos', totalScore())}${box('Concluídos', Object.keys(P.best).length)}${box('Estrelas', totalStars())}</div>
    <div class="statgrid">${box('Melhor', best)}${box('Vitórias', `${wins}/${P.history.length}`)}${box('Sequência', `${streak()} 🔥`)}</div>
    <div class="sec">Partidas</div>${P.history.length ? '' : '<p class="muted">Nenhuma partida terminada ainda.</p>'}
    ${P.history.slice().reverse().slice(0, 300).map(r => `<div class="card mb"><div class="row"><div class="grow"><b>${r.tr === 'classic' ? '' : `Crescente ${TRACKS.growing.shape(r.l).label} · `}Nível ${r.l} · Jogo ${r.g}</b>
      <div class="small muted">${fmt(r.d)} · ${formatTime(r.t)} · ${r.e} erro(s) · ${r.h} dica(s)</div></div>
      <div style="text-align:right">${r.w ? `<b style="font-size:17px">${r.s} pts</b><div class="stars" style="font-size:14px">${'★'.repeat(r.st)}</div>` : '<b style="color:var(--error)">Derrota</b>'}</div></div></div>`).join('')}</div>`;
}

// ---------------------------------------------------------------- sugestões
function renderSug() {
  const fmt = d => new Date(d).toLocaleString('pt-BR', { day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit' });
  app.innerHTML = `${topbar('Sugestões')}<div class="pad">
    <p class="muted">Tem uma ideia para o jogo? Escreva aqui. Fica salva neste aparelho e você pode compartilhar.</p>
    <textarea id="sugTxt" maxlength="1000" placeholder="Sua sugestão"></textarea>
    <div class="row mt"><button class="btn primary" style="flex:1" id="sugSave">Salvar</button><button class="btn secondary" style="flex:1" id="sugShare">Compartilhar</button></div>
    <div class="sec">Suas sugestões (${P.sug.length})</div>${P.sug.length ? '' : '<p class="muted">Nenhuma ainda.</p>'}
    ${P.sug.map((s, i) => ({ s, i })).reverse().map(({ s, i }) => `<div class="card mb"><div>${esc(s.txt)}</div><div class="row"><span class="small muted grow">${fmt(s.d)}</span><button class="accent" data-del="${i}" style="padding:8px">Apagar</button></div></div>`).join('')}</div>`;
  $('#sugSave').onclick = () => {
    const t = $('#sugTxt').value.trim();
    if (!t) return toast('Escreva a sugestão primeiro');
    P.sug.push({ txt: t, d: Date.now() }); save(); toast('Sugestão salva. Obrigado! 💙'); renderSug(); app.querySelector('[data-back]').onclick = back;
  };
  $('#sugShare').onclick = async () => {
    const t = $('#sugTxt').value.trim(), all = (t ? [t] : []).concat(P.sug.map(s => s.txt));
    if (!all.length) return toast('Nenhuma sugestão para compartilhar');
    const body = 'Sugestões para o Sudoku Níveis:\n\n' + all.map(s => `• ${s}`).join('\n\n');
    try { if (navigator.share) await navigator.share({ title: 'Sugestões – Sudoku Níveis', text: body }); else { await navigator.clipboard.writeText(body); toast('Copiado. Cole onde quiser enviar.'); } } catch (e) { /* cancelado */ }
  };
  app.querySelectorAll('[data-del]').forEach(b => b.onclick = () => { P.sug.splice(+b.dataset.del, 1); save(); renderSug(); app.querySelector('[data-back]').onclick = back; });
}

// ---------------------------------------------------------------- configurações
function renderSettings() {
  const opt = (v, l) => `<button data-theme="${v}" class="${P.theme === v ? 'on' : ''}">${l}</button>`;
  app.innerHTML = `${topbar('Configurações')}<div class="pad">
    <div class="sec">Tema</div><div class="theme-opts">${opt('system', '📱 Sistema')}${opt('light', '☀️ Claro')}${opt('dark', '🌙 Escuro')}</div>
    <div class="sec">Jogo</div><div class="card"><div class="row"><b class="grow">Vibrar ao errar</b><button class="switch ${P.vib ? 'on' : ''}" id="vib" aria-label="Vibrar ao errar"></button></div>
      <div class="small muted mt">No iPhone o navegador não deixa vibrar.</div></div>
    <div class="sec">Progresso</div><div class="card"><b>Clássico ${completedTotal('classic')}/1000 · Crescente ${completedTotal('growing')}/400 · ${totalScore()} pontos</b>
      <div class="small muted">Salvo automaticamente neste aparelho, inclusive o jogo em andamento.</div></div>
    <p class="small muted center" style="margin-top:24px">Sudoku Níveis · Clássico 1000 jogos · Crescente 400 jogos</p></div>`;
  app.querySelectorAll('[data-theme]').forEach(b => b.onclick = () => { P.theme = b.dataset.theme; save(); applyTheme(); renderSettings(); app.querySelector('[data-back]').onclick = back; });
  $('#vib').onclick = () => { P.vib = !P.vib; save(); $('#vib').classList.toggle('on', P.vib); };
}

render();
