// Sudoku Níveis — motor: formatos (4×4, 6×6, 8×8, 9×9), resolvedor, gerador, modos e partida.
'use strict';

const GAMES_PER_LEVEL = 10;
const MAX_ERRORS = 3;

function Rng(seed) {
  let a = (seed >>> 0) || 1;
  const next = () => {
    a = (a + 0x6D2B79F5) >>> 0;
    let t = a;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
  return { next, shuffle(arr) { for (let i = arr.length - 1; i > 0; i--) { const j = Math.floor(next() * (i + 1)); [arr[i], arr[j]] = [arr[j], arr[i]]; } return arr; } };
}
const bitCount = m => { let c = 0; while (m) { m &= m - 1; c++; } return c; };

/** Tabuleiro n×n com blocos de br linhas × bc colunas. */
class Shape {
  constructor(n, br, bc) {
    this.n = n; this.br = br; this.bc = bc; this.cells = n * n;
    this.all = ((1 << (n + 1)) - 1) & ~1;
    this.row = []; this.col = []; this.box = [];
    for (let i = 0; i < this.cells; i++) {
      this.row[i] = Math.floor(i / n); this.col[i] = i % n;
      this.box[i] = Math.floor(this.row[i] / br) * (n / bc) + Math.floor(this.col[i] / bc);
    }
    this.peers = [];
    for (let i = 0; i < this.cells; i++) {
      const p = [];
      for (let j = 0; j < this.cells; j++) if (j !== i && (this.row[j] === this.row[i] || this.col[j] === this.col[i] || this.box[j] === this.box[i])) p.push(j);
      this.peers[i] = p;
    }
    this.units = [];
    for (let k = 0; k < n; k++) this.units.push(Array.from({ length: n }, (_, i) => k * n + i));
    for (let k = 0; k < n; k++) this.units.push(Array.from({ length: n }, (_, i) => i * n + k));
    for (let k = 0; k < n; k++) { const u = []; for (let i = 0; i < this.cells; i++) if (this.box[i] === k) u.push(i); this.units.push(u); }
    this.label = `${n}×${n}`;
  }

  /** Conta soluções até [limit]; devolve { count, solution }. */
  solve(grid, limit, rnd) {
    const S = this, n = S.n, g = grid.slice(), rm = new Array(n).fill(0), cm = new Array(n).fill(0), bm = new Array(n).fill(0);
    let count = 0, solution = null;
    for (let i = 0; i < S.cells; i++) {
      const v = g[i]; if (!v) continue;
      const b = 1 << v;
      if ((rm[S.row[i]] | cm[S.col[i]] | bm[S.box[i]]) & b) return { count: 0, solution: null };
      rm[S.row[i]] |= b; cm[S.col[i]] |= b; bm[S.box[i]] |= b;
    }
    const search = () => {
      let best = -1, bestMask = 0, bestQ = n + 1;
      for (let i = 0; i < S.cells; i++) {
        if (g[i]) continue;
        const m = S.all & ~(rm[S.row[i]] | cm[S.col[i]] | bm[S.box[i]]);
        const q = bitCount(m);
        if (!q) return false;
        if (q < bestQ) { best = i; bestMask = m; bestQ = q; if (q === 1) break; }
      }
      if (best === -1) { count++; if (!solution) solution = g.slice(); return count >= limit; }
      const digits = [];
      for (let d = 1; d <= n; d++) if (bestMask & (1 << d)) digits.push(d);
      if (rnd) rnd.shuffle(digits);
      const r = S.row[best], c = S.col[best], q = S.box[best];
      for (const d of digits) {
        const bit = 1 << d;
        g[best] = d; rm[r] |= bit; cm[c] |= bit; bm[q] |= bit;
        if (search()) return true;
        g[best] = 0; rm[r] &= ~bit; cm[c] &= ~bit; bm[q] &= ~bit;
      }
      return false;
    };
    search();
    return { count, solution };
  }

  /** Tabuleiro com solução única, o mais perto possível de [target] pistas. */
  generate(target, rnd) {
    let best = this.attempt(target, rnd), tries = 1;
    while (best.clues > target && tries < 12) { const p = this.attempt(target, rnd); if (p.clues < best.clues) best = p; tries++; }
    return best;
  }

  attempt(target, rnd) {
    const solution = this.solve(new Array(this.cells).fill(0), 1, rnd).solution;
    const board = solution.slice(), last = this.cells - 1;
    let clues = this.cells;
    const order = rnd.shuffle(Array.from({ length: this.cells }, (_, i) => i));
    for (const i of order) { // pares simétricos
      if (clues <= target) break;
      const j = last - i;
      if (!board[i]) continue;
      const qty = i === j ? 1 : 2;
      if (clues - qty < target - 1) continue;
      const vi = board[i], vj = board[j];
      board[i] = 0; board[j] = 0;
      if (this.solve(board, 2).count === 1) clues -= qty; else { board[i] = vi; board[j] = vj; }
    }
    if (clues > target) { // células isoladas
      for (const i of rnd.shuffle(Array.from({ length: this.cells }, (_, k) => k))) {
        if (clues <= target) break;
        if (!board[i]) continue;
        const v = board[i]; board[i] = 0;
        if (this.solve(board, 2).count === 1) clues--; else board[i] = v;
      }
    }
    return { shape: this, givens: board, solution, clues };
  }
}
const SHAPES = { 4: new Shape(4, 2, 2), 6: new Shape(6, 2, 3), 8: new Shape(8, 2, 4), 9: new Shape(9, 3, 3) };

/** Os dois modos. Clássico: 100 níveis 9×9. Crescente: 40 níveis (4×4, 6×6, 8×8, 9×9). */
const TRACKS = {
  classic: {
    id: 'classic', title: 'Clássico 9×9', levels: 100, icon: '🔢', sub: '100 níveis · tabuleiro 9×9 · números 1–9',
    shape: () => SHAPES[9],
    clues: l => 45 - Math.floor(((Math.min(100, Math.max(1, l)) - 1) * 22 + 49) / 99),
    par: l => 180 + (l - 1) * 12,
    score: (l, t, e, h) => Math.max(50, 500 + l * 20 - e * 60 - h * 90 - Math.floor(Math.max(0, t - (180 + (l - 1) * 12)) / 2)),
    seed: (l, g) => l * 7919 + g * 104729 + 20261125,
    levelName: l => `Nível ${l}`,
  },
  growing: {
    id: 'growing', title: 'Crescente 4×4 → 9×9', levels: 40, icon: '🧩', sub: 'Começa no 4×4 (1–4), passa por 6×6 e 8×8 e chega ao 9×9',
    shape: l => SHAPES[[4, 6, 8, 9][Math.min(3, Math.floor((l - 1) / 10))]],
    clues(l) { const [easy, hard] = { 4: [10, 6], 6: [22, 13], 8: [36, 24], 9: [40, 27] }[this.shape(l).n]; return easy - Math.floor(((easy - hard) * ((l - 1) % 10) + 4) / 9); },
    par(l) { return { 4: 45, 6: 120, 8: 300, 9: 420 }[this.shape(l).n] + ((l - 1) % 10) * 10; },
    score(l, t, e, h) { return Math.max(30, 200 + l * 15 - e * 60 - h * 90 - Math.floor(Math.max(0, t - this.par(l)) / 2)); },
    seed: (l, g) => l * 6007 + g * 92821 + 777001,
    levelName(l) { return `Nível ${l} · ${this.shape(l).label}`; },
  },
};
const trackKey = (t, l, g) => `${t}:${l}-${g}`;
function generateGame(trackId, level, game) {
  const t = TRACKS[trackId];
  return t.shape(level).generate(t.clues(level), Rng(t.seed(level, game)));
}
const stars = (e, h) => e === 0 && h === 0 ? 3 : e + h <= 2 ? 2 : 1;
function formatTime(sec) {
  const s = Math.max(0, sec | 0), h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), ss = s % 60;
  const p = x => String(x).padStart(2, '0');
  return h ? `${h}:${p(m)}:${p(ss)}` : `${p(m)}:${p(ss)}`;
}

/** Uma partida: valores, notas, erros, dicas, desfazer. */
class Game {
  constructor(track, level, index, givens, solution) {
    this.track = track; this.level = level; this.index = index;
    this.shape = TRACKS[track].shape(level); this.n = this.shape.n;
    this.givens = givens; this.solution = solution;
    this.values = givens.slice(); this.notes = new Array(givens.length).fill(0);
    this.errors = 0; this.hints = 0; this.timeSec = 0; this.selected = -1; this.notesMode = false;
    this.finished = false; this.lost = false; this.history = [];
  }
  isGiven(i) { return this.givens[i] !== 0; }
  locked(i) { return this.givens[i] !== 0 || this.values[i] === this.solution[i]; }
  isWrong(i) { return this.values[i] !== 0 && this.values[i] !== this.solution[i]; }
  remaining() { const r = new Array(this.n + 1).fill(this.n); this.values.forEach((v, i) => { if (v && v === this.solution[i]) r[v]--; }); return r; }
  begin() { this.pending = new Map(); }
  set(i, v, n) { if (this.pending && !this.pending.has(i)) this.pending.set(i, [i, this.values[i], this.notes[i]]); this.values[i] = v; this.notes[i] = n; }
  commit() { if (this.pending && this.pending.size) { this.history.push([...this.pending.values()]); if (this.history.length > 300) this.history.shift(); } this.pending = null; }
  clearPeerNotes(i, d) { const bit = 1 << d; for (const j of this.shape.peers[i]) if (this.notes[j] & bit) this.set(j, this.values[j], this.notes[j] & ~bit); }
  place(d) {
    if (this.finished || this.lost) return 'none';
    const i = this.selected;
    if (i < 0) return 'none';
    if (this.locked(i)) return 'blocked';
    if (this.notesMode) { if (this.values[i]) return 'blocked'; this.begin(); this.set(i, 0, this.notes[i] ^ (1 << d)); this.commit(); return 'note'; }
    if (this.values[i] === d) return 'none';
    this.begin(); this.set(i, d, 0);
    if (d === this.solution[i]) { this.clearPeerNotes(i, d); this.commit(); return this.checkWin() ? 'win' : 'correct'; }
    this.commit(); this.errors++;
    if (this.errors >= MAX_ERRORS) this.lost = true;
    return this.lost ? 'lose' : 'wrong';
  }
  erase() {
    if (this.finished || this.lost) return 'none';
    const i = this.selected;
    if (i < 0) return 'none';
    if (this.locked(i)) return 'blocked';
    if (!this.values[i] && !this.notes[i]) return 'none';
    this.begin(); this.set(i, 0, 0); this.commit(); return 'note';
  }
  hint() {
    if (this.finished || this.lost) return -1;
    let i = this.selected;
    if (i < 0 || this.locked(i)) {
      const free = []; for (let c = 0; c < this.values.length; c++) if (!this.locked(c)) free.push(c);
      if (!free.length) return -1;
      const cand = c => this.n - new Set(this.shape.peers[c].map(j => this.values[j]).filter(v => v)).size;
      i = free.reduce((a, b) => cand(b) < cand(a) ? b : a);
    }
    const d = this.solution[i];
    this.begin(); this.set(i, d, 0); this.clearPeerNotes(i, d); this.commit();
    this.hints++; this.selected = i; this.checkWin();
    return i;
  }
  undo() {
    if (this.finished || this.lost || !this.history.length) return false;
    const mv = this.history.pop();
    for (const [c, v, n] of mv) { this.values[c] = v; this.notes[c] = n; }
    this.selected = mv[0][0];
    return true;
  }
  completedUnits(i) { return this.shape.units.filter(u => u.includes(i) && u.every(c => this.values[c] === this.solution[c])); }
  checkWin() { for (let k = 0; k < this.values.length; k++) if (this.values[k] !== this.solution[k]) return false; this.finished = true; this.selected = -1; return true; }
  score() { return TRACKS[this.track].score(this.level, this.timeSec, this.errors, this.hints); }
  stars() { return stars(this.errors, this.hints); }
  toJSON() { return { track: this.track, level: this.level, index: this.index, givens: this.givens, solution: this.solution, values: this.values, notes: this.notes, errors: this.errors, hints: this.hints, time: this.timeSec, notesMode: this.notesMode }; }
  static fromJSON(o) {
    try {
      const g = new Game(o.track, o.level, o.index, o.givens, o.solution);
      if (o.values.length !== g.shape.cells || o.notes.length !== g.shape.cells) return null;
      g.values = o.values.slice(); g.notes = o.notes.slice(); g.errors = o.errors | 0; g.hints = o.hints | 0; g.timeSec = o.time | 0; g.notesMode = !!o.notesMode;
      return g.errors >= MAX_ERRORS ? null : g;
    } catch (e) { return null; }
  }
}

if (typeof module !== 'undefined') module.exports = { TRACKS, generateGame, Game, trackKey, GAMES_PER_LEVEL, formatTime };
