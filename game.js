/* =========================================================
   Sudoku — lógica do jogo
   Sem bibliotecas. Funciona abrindo o index.html direto.
   ========================================================= */
'use strict';

/* ---------------------------------------------------------
   1. Armazenamento seguro (localStorage pode falhar em
      alguns navegadores/modos privados — nunca quebra o jogo)
   --------------------------------------------------------- */
const armazenamento = {
  ler(chave) {
    try {
      const v = localStorage.getItem(chave);
      return v == null ? null : JSON.parse(v);
    } catch (e) { return null; }
  },
  gravar(chave, valor) {
    try { localStorage.setItem(chave, JSON.stringify(valor)); } catch (e) { /* sem espaço / bloqueado */ }
  },
  apagar(chave) {
    try { localStorage.removeItem(chave); } catch (e) { /* ignora */ }
  }
};

const CHAVE_TEMA = 'sudoku.tema';
const CHAVE_JOGO = 'sudoku.jogo.v1';
const CHAVE_RECORDES = 'sudoku.recordes.v1';

/* ---------------------------------------------------------
   2. Tema claro/escuro — aplicado imediatamente (o script
      está no <head>) para não "piscar" a cor errada
   --------------------------------------------------------- */
const consultaEscuro = window.matchMedia ? window.matchMedia('(prefers-color-scheme: dark)') : null;

function temaEfetivo() {
  const salvo = armazenamento.ler(CHAVE_TEMA);
  if (salvo === 'light' || salvo === 'dark') return salvo;
  return consultaEscuro && consultaEscuro.matches ? 'dark' : 'light';
}

function aplicarTema() {
  const tema = temaEfetivo();
  document.documentElement.dataset.theme = tema;
  const meta = document.querySelector('meta[name="theme-color"]');
  if (meta) meta.setAttribute('content', tema === 'dark' ? '#0d0f24' : '#e9edff');
}
aplicarTema();

// Se o usuário nunca escolheu manualmente, acompanha o sistema
if (consultaEscuro) {
  const aoMudarSistema = () => { if (!armazenamento.ler(CHAVE_TEMA)) aplicarTema(); };
  if (consultaEscuro.addEventListener) consultaEscuro.addEventListener('change', aoMudarSistema);
  else if (consultaEscuro.addListener) consultaEscuro.addListener(aoMudarSistema);
}

/* ---------------------------------------------------------
   3. Constantes e geometria do tabuleiro
   --------------------------------------------------------- */
const DIFICULDADES = {
  facil:   { nome: 'Fácil',   pistas: 40, nivel: 1 },
  medio:   { nome: 'Médio',   pistas: 32, nivel: 2 },
  dificil: { nome: 'Difícil', pistas: 27, nivel: 3 },
  expert:  { nome: 'Expert',  pistas: 23, nivel: 4 }
};
const MAX_ERROS = 3;
const TODOS_DIGITOS = 0x3FE; // bits 1..9 ligados

const linhaDe = i => (i / 9) | 0;
const colunaDe = i => i % 9;
const blocoDe = i => ((linhaDe(i) / 3) | 0) * 3 + ((colunaDe(i) / 3) | 0);

// Unidades: 9 linhas, 9 colunas e 9 blocos (listas de índices)
const LINHAS = [], COLUNAS = [], BLOCOS = [];
for (let k = 0; k < 9; k++) { LINHAS.push([]); COLUNAS.push([]); BLOCOS.push([]); }
for (let i = 0; i < 81; i++) {
  LINHAS[linhaDe(i)].push(i);
  COLUNAS[colunaDe(i)].push(i);
  BLOCOS[blocoDe(i)].push(i);
}

// Vizinhos de cada célula (mesma linha, coluna ou bloco)
const VIZINHOS = [];
for (let i = 0; i < 81; i++) {
  const s = new Set([...LINHAS[linhaDe(i)], ...COLUNAS[colunaDe(i)], ...BLOCOS[blocoDe(i)]]);
  s.delete(i);
  VIZINHOS.push([...s]);
}

function contarBits(m) { let c = 0; while (m) { m &= m - 1; c++; } return c; }

function embaralhar(lista) {
  for (let i = lista.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [lista[i], lista[j]] = [lista[j], lista[i]];
  }
  return lista;
}

function formatarTempo(seg) {
  seg = Math.max(0, Math.floor(seg || 0));
  const h = Math.floor(seg / 3600), m = Math.floor((seg % 3600) / 60), s = seg % 60;
  const mm = String(m).padStart(2, '0'), ss = String(s).padStart(2, '0');
  return h ? `${h}:${mm}:${ss}` : `${mm}:${ss}`;
}

/* ---------------------------------------------------------
   4. Resolvedor (backtracking com máscaras de bits e
      heurística MRV — escolhe a célula com menos candidatos)
   --------------------------------------------------------- */
/**
 * @param {number[]} grade   81 valores (0 = vazio)
 * @param {number}   limite  para de contar ao atingir este nº de soluções
 * @param {boolean}  aleatorio  testa os dígitos em ordem aleatória
 * @returns {{quantidade:number, solucao:number[]|null}}
 */
function resolver(grade, limite, aleatorio) {
  const g = grade.slice();
  const lin = new Array(9).fill(0), col = new Array(9).fill(0), blo = new Array(9).fill(0);

  for (let i = 0; i < 81; i++) {
    const v = g[i];
    if (!v) continue;
    const b = 1 << v, r = linhaDe(i), c = colunaDe(i), q = blocoDe(i);
    if ((lin[r] | col[c] | blo[q]) & b) return { quantidade: 0, solucao: null }; // grade inválida
    lin[r] |= b; col[c] |= b; blo[q] |= b;
  }

  let quantidade = 0, solucao = null;

  function busca() {
    // Encontra a célula vazia com menos candidatos
    let melhor = -1, melhorMascara = 0, melhorQtd = 10;
    for (let i = 0; i < 81; i++) {
      if (g[i]) continue;
      const m = TODOS_DIGITOS & ~(lin[linhaDe(i)] | col[colunaDe(i)] | blo[blocoDe(i)]);
      const q = contarBits(m);
      if (q === 0) return false;            // beco sem saída
      if (q < melhorQtd) { melhor = i; melhorMascara = m; melhorQtd = q; if (q === 1) break; }
    }
    if (melhor === -1) {                     // tabuleiro completo = uma solução
      quantidade++;
      if (!solucao) solucao = g.slice();
      return quantidade >= limite;
    }
    const digitos = [];
    for (let d = 1; d <= 9; d++) if (melhorMascara & (1 << d)) digitos.push(d);
    if (aleatorio) embaralhar(digitos);

    const r = linhaDe(melhor), c = colunaDe(melhor), q = blocoDe(melhor);
    for (const d of digitos) {
      const b = 1 << d;
      g[melhor] = d; lin[r] |= b; col[c] |= b; blo[q] |= b;
      if (busca()) return true;
      g[melhor] = 0; lin[r] &= ~b; col[c] &= ~b; blo[q] &= ~b;
    }
    return false;
  }

  busca();
  return { quantidade, solucao };
}

/* ---------------------------------------------------------
   5. Gerador com SOLUÇÃO ÚNICA
      1) gera uma grade completa aleatória;
      2) remove números (em pares simétricos) e só mantém a
         remoção se o tabuleiro continuar com solução única.
   --------------------------------------------------------- */
function gerarTentativa(alvo) {
  const solucao = resolver(new Array(81).fill(0), 1, true).solucao;
  const tabuleiro = solucao.slice();
  let pistas = 81;

  // Fase 1: remoção simétrica (visual clássico de sudoku)
  for (const i of embaralhar([...Array(81).keys()])) {
    if (pistas <= alvo) break;
    const j = 80 - i;
    if (!tabuleiro[i]) continue;
    const qtd = i === j ? 1 : 2;
    if (pistas - qtd < alvo - 1) continue;
    const vi = tabuleiro[i], vj = tabuleiro[j];
    tabuleiro[i] = 0; tabuleiro[j] = 0;
    if (resolver(tabuleiro, 2, false).quantidade === 1) pistas -= qtd;
    else { tabuleiro[i] = vi; tabuleiro[j] = vj; }
  }

  // Fase 2: se ainda faltar, remove células isoladas
  if (pistas > alvo) {
    for (const i of embaralhar([...Array(81).keys()])) {
      if (pistas <= alvo) break;
      if (!tabuleiro[i]) continue;
      const v = tabuleiro[i];
      tabuleiro[i] = 0;
      if (resolver(tabuleiro, 2, false).quantidade === 1) pistas--;
      else tabuleiro[i] = v;
    }
  }
  return { tabuleiro, solucao, pistas };
}

function gerarSudoku(chaveDif) {
  const alvo = DIFICULDADES[chaveDif].pistas;
  const inicio = performance.now();
  let melhor = null;
  // Algumas tentativas para chegar perto do alvo (importante no Expert)
  for (let t = 0; t < 12; t++) {
    const r = gerarTentativa(alvo);
    if (!melhor || r.pistas < melhor.pistas) melhor = r;
    if (melhor.pistas <= alvo || performance.now() - inicio > 1800) break;
  }
  return melhor;
}

/* ---------------------------------------------------------
   6. Estado do jogo
   --------------------------------------------------------- */
const E = {
  dif: 'facil',
  tabuleiro: null,       // pistas iniciais (0 = vazio)
  solucao: null,         // solução completa
  valores: null,         // o que está na tela
  notas: null,           // anotações por célula (máscara de bits 1..9)
  erros: 0,
  dicas: 0,
  tempo: 0,              // segundos
  historico: [],         // pilha de movimentos para desfazer
  sel: -1,               // célula selecionada
  modoNotas: false,
  pausado: false,
  fim: false,
  gerando: false
};

/* ---------------------------------------------------------
   7. Referências ao DOM (preenchidas no init)
   --------------------------------------------------------- */
const $ = (s) => document.querySelector(s);
let celulas = [];       // 81 elementos .cell
let celNum = [];        // span do número de cada célula
let celNotas = [];      // 9 spans de anotação por célula
let teclas = [];        // botões 1..9 (índice 1..9)
let dom = {};

/* ---------------------------------------------------------
   8. Montagem da interface
   --------------------------------------------------------- */
function montarTabuleiro() {
  const board = dom.board;
  board.innerHTML = '';
  const blocos = [];
  for (let b = 0; b < 9; b++) {
    const div = document.createElement('div');
    div.className = 'box';
    board.appendChild(div);
    blocos.push(div);
  }
  celulas = []; celNum = []; celNotas = [];
  for (let i = 0; i < 81; i++) {
    const c = document.createElement('div');
    c.className = 'cell';
    c.dataset.i = i;
    c.setAttribute('role', 'gridcell');
    c.style.setProperty('--d', `${(linhaDe(i) + colunaDe(i)) * 22}ms`);

    const num = document.createElement('span');
    num.className = 'num';
    const notas = document.createElement('div');
    notas.className = 'notes';
    const spans = [null];
    for (let d = 1; d <= 9; d++) {
      const s = document.createElement('span');
      s.textContent = d;
      notas.appendChild(s);
      spans.push(s);
    }
    c.append(num, notas);
    // Percorrendo em ordem de linha, cada bloco recebe suas células na ordem certa
    blocos[blocoDe(i)].appendChild(c);
    celulas.push(c); celNum.push(num); celNotas.push(spans);
  }
}

function montarTeclado() {
  dom.numpad.innerHTML = '';
  teclas = [null];
  for (let d = 1; d <= 9; d++) {
    const b = document.createElement('button');
    b.className = 'key';
    b.dataset.d = d;
    b.setAttribute('aria-label', `Número ${d}`);
    b.innerHTML = `<span class="d">${d}</span><span class="r">9</span>`;
    dom.numpad.appendChild(b);
    teclas.push(b);
  }
}

function montarListaDificuldades() {
  const recordes = armazenamento.ler(CHAVE_RECORDES) || {};
  dom.diffList.innerHTML = '';
  for (const [chave, info] of Object.entries(DIFICULDADES)) {
    const b = document.createElement('button');
    b.className = 'diff-btn' + (E.tabuleiro && chave === E.dif ? ' atual' : '');
    b.dataset.dif = chave;
    let pontos = '';
    for (let n = 1; n <= 4; n++) pontos += `<i class="${n <= info.nivel ? 'on' : ''}"></i>`;
    const rec = recordes[chave] ? `🏆 ${formatarTempo(recordes[chave])}` : 'Sem recorde';
    b.innerHTML = `<span class="diff-name">${info.nome}<span class="diff-dots">${pontos}</span></span>
                   <span class="diff-best">${rec}</span>`;
    dom.diffList.appendChild(b);
  }
}

/* ---------------------------------------------------------
   9. Renderização
   --------------------------------------------------------- */
function bloqueada(i) {
  return E.tabuleiro[i] !== 0 || E.valores[i] === E.solucao[i];
}

function render() {
  if (!E.tabuleiro) return;
  const sel = E.sel;
  const vSel = sel >= 0 ? E.valores[sel] : 0;
  const rS = sel >= 0 ? linhaDe(sel) : -1, cS = sel >= 0 ? colunaDe(sel) : -1, bS = sel >= 0 ? blocoDe(sel) : -1;

  for (let i = 0; i < 81; i++) {
    const c = celulas[i], v = E.valores[i];
    const fixa = E.tabuleiro[i] !== 0;
    celNum[i].textContent = v || '';

    const cl = c.classList;
    cl.toggle('given', fixa);
    cl.toggle('user', !fixa && v !== 0);
    cl.toggle('erro', v !== 0 && v !== E.solucao[i]);
    cl.toggle('sel', i === sel);
    cl.toggle('peer', sel >= 0 && i !== sel && (linhaDe(i) === rS || colunaDe(i) === cS || blocoDe(i) === bS));
    cl.toggle('same', vSel !== 0 && i !== sel && v === vSel);

    // Anotações
    const m = v ? 0 : E.notas[i];
    const spans = celNotas[i];
    for (let d = 1; d <= 9; d++) {
      const on = (m & (1 << d)) !== 0;
      spans[d].classList.toggle('on', on);
      spans[d].classList.toggle('hl', on && d === vSel);
    }
    c.setAttribute('aria-label', `Linha ${linhaDe(i) + 1}, coluna ${colunaDe(i) + 1}: ${v || 'vazia'}`);
  }

  // Teclado: quantos de cada número ainda faltam (só conta os corretos)
  const usados = new Array(10).fill(0);
  for (let i = 0; i < 81; i++) {
    const v = E.valores[i];
    if (v && v === E.solucao[i]) usados[v]++;
  }
  for (let d = 1; d <= 9; d++) {
    const resta = 9 - usados[d];
    teclas[d].querySelector('.r').textContent = resta;
    teclas[d].disabled = resta <= 0;
  }

  // Status
  dom.errors.textContent = `${E.erros}/${MAX_ERROS}`;
  dom.errors.classList.toggle('danger', E.erros > 0);
  dom.diffChip.textContent = DIFICULDADES[E.dif].nome;
  const recordes = armazenamento.ler(CHAVE_RECORDES) || {};
  dom.record.textContent = recordes[E.dif] ? formatarTempo(recordes[E.dif]) : '—';
  atualizarTimer();

  // Modo notas
  dom.btnNotes.classList.toggle('ativo', E.modoNotas);
  dom.btnNotes.setAttribute('aria-pressed', String(E.modoNotas));
  dom.notesBadge.textContent = E.modoNotas ? 'ON' : 'OFF';
  document.body.classList.toggle('notas', E.modoNotas);
  dom.btnUndo.style.opacity = E.historico.length ? '' : '.5';
}

function atualizarTimer() {
  dom.timer.textContent = formatarTempo(E.tempo);
}

// Aplica uma classe de animação temporária a uma célula
function animar(i, classe) {
  const c = celulas[i];
  c.classList.remove(classe);
  void c.offsetWidth; // reinicia a animação
  c.classList.add(classe);
  c.addEventListener('animationend', function fim(ev) {
    if (ev.target !== c && classe !== 'pop') return;
    c.classList.remove(classe);
    c.removeEventListener('animationend', fim);
  });
}

/* ---------------------------------------------------------
   10. Histórico (desfazer)
       Cada movimento guarda o estado anterior das células
       que ele alterou: [índice, valorAnterior, notasAnteriores]
   --------------------------------------------------------- */
let movimento = null;

function iniciarMovimento() { movimento = new Map(); }

function alterarCelula(i, valor, notas) {
  if (movimento && !movimento.has(i)) movimento.set(i, [E.valores[i], E.notas[i]]);
  E.valores[i] = valor;
  E.notas[i] = notas;
}

function concluirMovimento() {
  if (movimento && movimento.size) {
    E.historico.push([...movimento].map(([i, [v, n]]) => [i, v, n]));
    if (E.historico.length > 400) E.historico.shift();
  }
  movimento = null;
}

function desfazer() {
  if (!podeJogar()) return;
  const mov = E.historico.pop();
  if (!mov) { mostrarToast('Nada para desfazer'); return; }
  for (const [i, v, n] of mov) { E.valores[i] = v; E.notas[i] = n; }
  E.sel = mov[0][0];
  render();
  animar(E.sel, 'nudge');
  salvar();
}

/* ---------------------------------------------------------
   11. Ações do jogador
   --------------------------------------------------------- */
function algumModalAberto() { return !!document.querySelector('.modal.aberto'); }

function podeJogar() {
  return !!E.tabuleiro && !E.fim && !E.pausado && !E.gerando && !algumModalAberto();
}

function selecionar(i) {
  if (!podeJogar()) return;
  E.sel = i;
  render();
}

function mover(dl, dc) {
  if (!podeJogar()) return;
  if (E.sel < 0) { selecionar(40); return; }
  const l = (linhaDe(E.sel) + dl + 9) % 9;
  const c = (colunaDe(E.sel) + dc + 9) % 9;
  selecionar(l * 9 + c);
}

// Remove a anotação "d" das células vizinhas de i
function limparNotasVizinhas(i, d) {
  const bit = 1 << d;
  for (const j of VIZINHOS[i]) {
    if (E.notas[j] & bit) alterarCelula(j, E.valores[j], E.notas[j] & ~bit);
  }
}

function colocarNumero(d) {
  if (!podeJogar()) return;
  const i = E.sel;
  if (i < 0) { mostrarToast('Selecione uma célula'); return; }
  if (bloqueada(i)) { animar(i, 'nudge'); return; }

  // Modo anotação: liga/desliga o número pequeno
  if (E.modoNotas) {
    if (E.valores[i]) { mostrarToast('Apague o número antes de anotar'); animar(i, 'nudge'); return; }
    iniciarMovimento();
    alterarCelula(i, 0, E.notas[i] ^ (1 << d));
    concluirMovimento();
    render();
    salvar();
    return;
  }

  if (E.valores[i] === d) return;
  iniciarMovimento();
  alterarCelula(i, d, 0);

  if (d === E.solucao[i]) {
    // Acerto: limpa essa anotação da linha/coluna/bloco
    limparNotasVizinhas(i, d);
    concluirMovimento();
    render();
    animar(i, 'pop');
    celebrarUnidades(i);
    if (verificarVitoria()) return;
  } else {
    // Erro: fica em vermelho e conta para o limite
    concluirMovimento();
    E.erros++;
    render();
    animar(i, 'shake');
    if (navigator.vibrate) { try { navigator.vibrate(60); } catch (e) { /* ignora */ } }
    if (E.erros >= MAX_ERROS) { fimDeJogo(); return; }
  }
  salvar();
}

function apagar() {
  if (!podeJogar()) return;
  const i = E.sel;
  if (i < 0) return;
  if (bloqueada(i)) { animar(i, 'nudge'); return; }
  if (!E.valores[i] && !E.notas[i]) return;
  iniciarMovimento();
  alterarCelula(i, 0, 0);
  concluirMovimento();
  render();
  animar(i, 'nudge');
  salvar();
}

function alternarNotas() {
  if (!E.tabuleiro || E.fim) return;
  E.modoNotas = !E.modoNotas;
  render();
  mostrarToast(E.modoNotas ? 'Anotações ativadas ✏️' : 'Anotações desativadas');
  salvar();
}

function darDica() {
  if (!podeJogar()) return;
  let i = E.sel;
  if (i < 0 || bloqueada(i)) {
    // Sem célula válida selecionada: escolhe uma livre ao acaso
    const livres = [];
    for (let j = 0; j < 81; j++) if (!bloqueada(j)) livres.push(j);
    if (!livres.length) return;
    i = livres[Math.floor(Math.random() * livres.length)];
  }
  const d = E.solucao[i];
  iniciarMovimento();
  alterarCelula(i, d, 0);
  limparNotasVizinhas(i, d);
  concluirMovimento();
  E.dicas++;
  E.sel = i;
  render();
  animar(i, 'hint');
  animar(i, 'pop');
  celebrarUnidades(i);
  if (!verificarVitoria()) salvar();
}

// Se a linha, coluna ou bloco ficou completo, faz uma "onda" de destaque
function celebrarUnidades(i) {
  const unidades = [LINHAS[linhaDe(i)], COLUNAS[colunaDe(i)], BLOCOS[blocoDe(i)]];
  for (const u of unidades) {
    if (u.every(j => E.valores[j] === E.solucao[j])) {
      u.forEach(j => {
        const dist = Math.abs(linhaDe(j) - linhaDe(i)) + Math.abs(colunaDe(j) - colunaDe(i));
        celulas[j].style.setProperty('--d', `${dist * 45}ms`);
        animar(j, 'wave');
      });
    }
  }
}

/* ---------------------------------------------------------
   12. Pausa e cronômetro
   --------------------------------------------------------- */
function definirPausa(pausar, titulo, subtitulo) {
  if (!E.tabuleiro || E.fim || E.gerando) return;
  E.pausado = pausar;
  document.body.classList.toggle('pausado', pausar);
  dom.btnPause.setAttribute('aria-label', pausar ? 'Continuar' : 'Pausar');
  if (pausar) {
    dom.pauseTitle.textContent = titulo || 'Jogo pausado';
    dom.pauseSub.textContent = subtitulo || 'O tempo está parado.';
  }
  salvar();
}

function iniciarCronometro() {
  setInterval(() => {
    if (!E.tabuleiro || E.pausado || E.fim || E.gerando || document.hidden || algumModalAberto()) return;
    E.tempo++;
    atualizarTimer();
    if (E.tempo % 5 === 0) salvar();
  }, 1000);
}

/* ---------------------------------------------------------
   13. Novo jogo, vitória e derrota
   --------------------------------------------------------- */
function novoJogo(chaveDif) {
  fecharModais();
  E.gerando = true;
  document.body.classList.add('gerando');
  document.body.classList.remove('pausado');
  // Pequeno atraso para o "Gerando…" aparecer antes do cálculo
  setTimeout(() => {
    const { tabuleiro, solucao } = gerarSudoku(chaveDif);
    Object.assign(E, {
      dif: chaveDif,
      tabuleiro,
      solucao,
      valores: tabuleiro.slice(),
      notas: new Array(81).fill(0),
      erros: 0, dicas: 0, tempo: 0,
      historico: [],
      sel: -1,
      pausado: false, fim: false, gerando: false
    });
    document.body.classList.remove('gerando');
    animarEntrada();
    render();
    salvar();
  }, 80);
}

function reiniciarMesmoTabuleiro() {
  fecharModais();
  Object.assign(E, {
    valores: E.tabuleiro.slice(),
    notas: new Array(81).fill(0),
    erros: 0, dicas: 0, tempo: 0,
    historico: [], sel: -1,
    pausado: false, fim: false
  });
  document.body.classList.remove('pausado');
  animarEntrada();
  render();
  salvar();
}

function animarEntrada() {
  for (let i = 0; i < 81; i++) celulas[i].style.setProperty('--d', `${(linhaDe(i) + colunaDe(i)) * 22}ms`);
  dom.board.classList.remove('entrada');
  void dom.board.offsetWidth;
  dom.board.classList.add('entrada');
  clearTimeout(animarEntrada.t);
  animarEntrada.t = setTimeout(() => dom.board.classList.remove('entrada'), 1100);
}

function verificarVitoria() {
  for (let i = 0; i < 81; i++) if (E.valores[i] !== E.solucao[i]) return false;

  E.fim = true;
  E.sel = -1;
  armazenamento.apagar(CHAVE_JOGO);

  // Recorde por dificuldade
  const recordes = armazenamento.ler(CHAVE_RECORDES) || {};
  const anterior = recordes[E.dif];
  const novoRecorde = !anterior || E.tempo < anterior;
  if (novoRecorde) { recordes[E.dif] = E.tempo; armazenamento.gravar(CHAVE_RECORDES, recordes); }

  dom.winTime.textContent = formatarTempo(E.tempo);
  dom.winErrors.textContent = E.erros;
  dom.winDiff.textContent = DIFICULDADES[E.dif].nome;
  dom.winHints.textContent = E.dicas;
  dom.newRecord.classList.toggle('on', novoRecorde);
  dom.winBest.textContent = novoRecorde && anterior
    ? `Recorde anterior: ${formatarTempo(anterior)}`
    : `Melhor tempo (${DIFICULDADES[E.dif].nome}): ${formatarTempo(recordes[E.dif])}`;

  render();
  // Onda em todo o tabuleiro antes da tela de vitória
  for (let i = 0; i < 81; i++) {
    celulas[i].style.setProperty('--d', `${(linhaDe(i) + colunaDe(i)) * 30}ms`);
    animar(i, 'wave');
  }
  setTimeout(() => { abrirModal(dom.modalWin); soltarConfete(); }, 900);
  return true;
}

function fimDeJogo() {
  E.fim = true;
  armazenamento.apagar(CHAVE_JOGO);
  setTimeout(() => abrirModal(dom.modalLose), 450);
}

/* ---------------------------------------------------------
   14. Salvar / carregar
   --------------------------------------------------------- */
function salvar() {
  if (!E.tabuleiro || E.fim || E.gerando) return;
  armazenamento.gravar(CHAVE_JOGO, {
    dif: E.dif,
    tabuleiro: E.tabuleiro,
    solucao: E.solucao,
    valores: E.valores,
    notas: E.notas,
    erros: E.erros,
    dicas: E.dicas,
    tempo: E.tempo,
    historico: E.historico.slice(-200),
    modoNotas: E.modoNotas
  });
}

function carregarJogoSalvo() {
  const d = armazenamento.ler(CHAVE_JOGO);
  const lista81 = a => Array.isArray(a) && a.length === 81 && a.every(n => Number.isInteger(n));
  if (!d || !DIFICULDADES[d.dif] || !lista81(d.tabuleiro) || !lista81(d.solucao) ||
      !lista81(d.valores) || !lista81(d.notas)) return null;
  return d;
}

/* ---------------------------------------------------------
   15. Modais, toast e confete
   --------------------------------------------------------- */
function abrirModal(m) {
  m.classList.add('aberto');
  // Tira o foco do tabuleiro/botão de trás para o teclado não agir no jogo
  if (document.activeElement && document.activeElement.blur) document.activeElement.blur();
}
function fecharModais() {
  document.querySelectorAll('.modal.aberto').forEach(m => m.classList.remove('aberto'));
}

function abrirNovoJogo() {
  montarListaDificuldades();
  // Sem jogo em andamento não há o que cancelar
  dom.btnCancelNew.style.display = E.tabuleiro && !E.fim ? '' : 'none';
  abrirModal(dom.modalNew);
}

function mostrarToast(texto) {
  dom.toast.textContent = texto;
  dom.toast.classList.add('on');
  clearTimeout(mostrarToast.t);
  mostrarToast.t = setTimeout(() => dom.toast.classList.remove('on'), 1600);
}

function soltarConfete() {
  if (window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
  const cv = dom.confetti, ctx = cv.getContext('2d');
  const dpr = window.devicePixelRatio || 1;
  const W = window.innerWidth, H = window.innerHeight;
  cv.width = W * dpr; cv.height = H * dpr;
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

  const cores = ['#ff375f', '#ff9f0a', '#ffd60a', '#30d158', '#0a84ff', '#bf5af2', '#64d2ff'];
  const pecas = [];
  for (let k = 0; k < 170; k++) {
    pecas.push({
      x: W / 2 + (Math.random() - .5) * W * .3,
      y: H * .35 + (Math.random() - .5) * 40,
      vx: (Math.random() - .5) * 14,
      vy: -Math.random() * 14 - 4,
      w: 6 + Math.random() * 6, h: 8 + Math.random() * 8,
      rot: Math.random() * Math.PI, vr: (Math.random() - .5) * .3,
      cor: cores[k % cores.length]
    });
  }
  const inicio = performance.now();
  function quadro(agora) {
    const t = agora - inicio;
    ctx.clearRect(0, 0, W, H);
    for (const p of pecas) {
      p.vy += .32; p.vx *= .99; p.x += p.vx; p.y += p.vy; p.rot += p.vr;
      ctx.save();
      ctx.globalAlpha = Math.max(0, 1 - t / 3800);
      ctx.translate(p.x, p.y); ctx.rotate(p.rot);
      ctx.fillStyle = p.cor;
      ctx.fillRect(-p.w / 2, -p.h / 2, p.w, p.h * Math.abs(Math.cos(p.rot * 2)));
      ctx.restore();
    }
    if (t < 3800) requestAnimationFrame(quadro);
    else ctx.clearRect(0, 0, W, H);
  }
  requestAnimationFrame(quadro);
}

/* ---------------------------------------------------------
   16. Eventos (toque, mouse e teclado físico)
   --------------------------------------------------------- */
function ligarEventos() {
  dom.board.addEventListener('pointerdown', ev => {
    const c = ev.target.closest('.cell');
    if (c) selecionar(Number(c.dataset.i));
  });

  dom.numpad.addEventListener('click', ev => {
    const b = ev.target.closest('.key');
    if (b) colocarNumero(Number(b.dataset.d));
  });

  dom.btnUndo.addEventListener('click', desfazer);
  dom.btnErase.addEventListener('click', apagar);
  dom.btnNotes.addEventListener('click', alternarNotas);
  dom.btnHint.addEventListener('click', darDica);

  dom.btnPause.addEventListener('click', () => definirPausa(!E.pausado));
  dom.btnResume.addEventListener('click', () => definirPausa(false));

  dom.btnTheme.addEventListener('click', () => {
    armazenamento.gravar(CHAVE_TEMA, temaEfetivo() === 'dark' ? 'light' : 'dark');
    aplicarTema();
  });

  dom.btnNew.addEventListener('click', abrirNovoJogo);
  dom.btnCancelNew.addEventListener('click', fecharModais);
  dom.diffList.addEventListener('click', ev => {
    const b = ev.target.closest('.diff-btn');
    if (b) novoJogo(b.dataset.dif);
  });

  dom.btnWinAgain.addEventListener('click', () => novoJogo(E.dif));
  dom.btnWinNew.addEventListener('click', () => { fecharModais(); abrirNovoJogo(); });
  dom.btnRetry.addEventListener('click', reiniciarMesmoTabuleiro);
  dom.btnLoseNew.addEventListener('click', () => { fecharModais(); abrirNovoJogo(); });

  // Tocar fora da folha fecha o modal de novo jogo (se houver jogo em andamento)
  dom.modalNew.addEventListener('click', ev => {
    if (ev.target === dom.modalNew && E.tabuleiro && !E.fim) fecharModais();
  });

  // Teclado físico
  document.addEventListener('keydown', ev => {
    if (algumModalAberto()) {
      if (ev.key === 'Escape' && dom.modalNew.classList.contains('aberto') && E.tabuleiro && !E.fim) fecharModais();
      return;
    }
    const k = ev.key;

    if ((ev.ctrlKey || ev.metaKey) && k.toLowerCase() === 'z') { ev.preventDefault(); desfazer(); return; }
    if (ev.ctrlKey || ev.metaKey || ev.altKey) return;

    if (k === 'p' || k === 'P' || (k === ' ' && E.pausado)) { ev.preventDefault(); definirPausa(!E.pausado); return; }

    if (/^[1-9]$/.test(k)) { ev.preventDefault(); colocarNumero(Number(k)); return; }

    switch (k) {
      case 'ArrowUp':    ev.preventDefault(); mover(-1, 0); break;
      case 'ArrowDown':  ev.preventDefault(); mover(1, 0); break;
      case 'ArrowLeft':  ev.preventDefault(); mover(0, -1); break;
      case 'ArrowRight': ev.preventDefault(); mover(0, 1); break;
      case 'Backspace':
      case 'Delete':
      case '0':          ev.preventDefault(); apagar(); break;
      case 'n': case 'N': ev.preventDefault(); alternarNotas(); break;
      case 'd': case 'D': ev.preventDefault(); darDica(); break;
      case 'u': case 'U': ev.preventDefault(); desfazer(); break;
      case 'Escape':     E.sel = -1; render(); break;
    }
  });

  // Ao sair da aba/app: pausa e salva
  document.addEventListener('visibilitychange', () => {
    if (document.hidden && E.tabuleiro && !E.fim && !E.pausado) definirPausa(true);
    salvar();
  });
  window.addEventListener('pagehide', salvar);
  window.addEventListener('beforeunload', salvar);
}

/* ---------------------------------------------------------
   17. Inicialização
   --------------------------------------------------------- */
function init() {
  dom = {
    board: $('#board'), numpad: $('#numpad'), diffList: $('#diffList'),
    errors: $('#errors'), timer: $('#timer'), record: $('#record'), diffChip: $('#diffChip'),
    btnUndo: $('#btnUndo'), btnErase: $('#btnErase'), btnNotes: $('#btnNotes'), btnHint: $('#btnHint'),
    notesBadge: $('#notesBadge'), btnPause: $('#btnPause'), btnResume: $('#btnResume'),
    pauseTitle: $('#pauseTitle'), pauseSub: $('#pauseSub'),
    btnTheme: $('#btnTheme'), btnNew: $('#btnNew'), btnCancelNew: $('#btnCancelNew'),
    modalNew: $('#modalNew'), modalWin: $('#modalWin'), modalLose: $('#modalLose'),
    winTime: $('#winTime'), winErrors: $('#winErrors'), winDiff: $('#winDiff'), winHints: $('#winHints'),
    winBest: $('#winBest'), newRecord: $('#newRecord'),
    btnWinAgain: $('#btnWinAgain'), btnWinNew: $('#btnWinNew'),
    btnRetry: $('#btnRetry'), btnLoseNew: $('#btnLoseNew'),
    confetti: $('#confetti'), toast: $('#toast')
  };

  montarTabuleiro();
  montarTeclado();
  ligarEventos();
  iniciarCronometro();

  const salvo = carregarJogoSalvo();
  if (salvo) {
    // Continua o jogo anterior (começa pausado para o tempo não correr sozinho)
    Object.assign(E, {
      dif: salvo.dif,
      tabuleiro: salvo.tabuleiro,
      solucao: salvo.solucao,
      valores: salvo.valores,
      notas: salvo.notas,
      erros: salvo.erros | 0,
      dicas: salvo.dicas | 0,
      tempo: salvo.tempo | 0,
      historico: Array.isArray(salvo.historico) ? salvo.historico : [],
      modoNotas: !!salvo.modoNotas,
      sel: -1, fim: false, gerando: false
    });
    render();
    definirPausa(true, 'Bem-vindo de volta! 👋', `Jogo ${DIFICULDADES[E.dif].nome} salvo em ${formatarTempo(E.tempo)}.`);
  } else {
    // Primeira visita: começa no Fácil e mostra a escolha de dificuldade
    novoJogo('facil');
    setTimeout(abrirNovoJogo, 200);
  }
}

document.addEventListener('DOMContentLoaded', init);
