package br.com.sudokuniveis.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.sudokuniveis.core.Game
import br.com.sudokuniveis.core.Move
import br.com.sudokuniveis.core.Sudoku
import br.com.sudokuniveis.core.Track
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun GameScreen(app: AppState) {
    val g = app.game
    val v = app.gameVersion
    Column(Modifier.fillMaxSize()) {
        TopBar(
            title = if (g == null) "Carregando…" else if (g.track == Track.CLASSIC) "Nível ${g.level} · Jogo ${g.index}/10" else "${g.shape.label} · N${g.level} · J${g.index}/10",
            onBack = { app.goBack() },
            action = if (g != null && app.outcome == null) {
                { PauseButton(app.paused) { app.paused = !app.paused } }
            } else null,
        )
        if (g == null || app.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text("Gerando tabuleiro…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            return@Column
        }
        PlayArea(app, g, v)
    }
    app.outcome?.let { OutcomeDialog(app, it) }
}

@Composable
private fun PauseButton(paused: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
    ) { Text(if (paused) "▶  Continuar" else "❚❚  Pausar", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
}

@Composable
private fun PlayArea(app: AppState, g: Game, version: Int) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var flash by remember(g) { mutableStateOf(emptySet<Int>()) }
    val flashAnim = remember(g) { Animatable(0f) }

    // Cronômetro: só corre com o jogo aberto, sem pausa e sem diálogo
    LaunchedEffect(g, app.paused, app.outcome) {
        while (!app.paused && app.outcome == null && !g.finished && !g.lost) {
            delay(1000)
            if (app.paused || app.outcome != null) break
            g.timeSec++
            app.bump()
            if (g.timeSec % 10 == 0) app.saveGame()
        }
    }

    fun handle(m: Move, cell: Int) {
        when (m) {
            Move.CORRECT -> {
                val units = g.completedUnits(cell)
                if (units.isNotEmpty()) {
                    flash = units.flatMap { it.toList() }.toSet()
                    scope.launch { flashAnim.snapTo(1f); flashAnim.animateTo(0f, tween(900)) }
                }
                app.saveGame()
            }
            Move.WRONG -> {
                if (app.store.vibrate) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                app.saveGame()
            }
            Move.WIN -> {
                flash = (0 until 81).toSet()
                scope.launch {
                    flashAnim.snapTo(1f); flashAnim.animateTo(0f, tween(1200))
                }
                app.finishGame()
            }
            Move.LOSE -> {
                if (app.store.vibrate) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                app.finishGame()
            }
            Move.BLOCKED, Move.NOTE, Move.NONE -> app.saveGame()
        }
    }

    val bc = LocalBoard.current
    Column(
        Modifier.fillMaxSize().padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Status
        Row(
            Modifier.fillMaxWidth().widthIn(max = 560.dp).padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Stat("Erros", "${g.errors}/${Sudoku.MAX_ERRORS}", if (g.errors > 0) MaterialTheme.colorScheme.error else null)
            Stat("Pistas", "${g.givens.count { it != 0 }}", null)
            Stat("Meta", Sudoku.formatTime(g.track.parSeconds(g.level)), null)
            Stat("Tempo", Sudoku.formatTime(g.timeSec), null, end = true)
        }

        Box(Modifier.fillMaxWidth().widthIn(max = 560.dp), contentAlignment = Alignment.Center) {
            SudokuBoard(
                game = g, version = version, paused = app.paused,
                flash = flash, flashAmount = flashAnim.value,
                onTap = { if (!app.paused && app.outcome == null) g.select(it) },
                modifier = Modifier.fillMaxWidth(),
            )
            if (app.paused) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Jogo pausado", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Text("O tempo está parado.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = { app.paused = false }) { Text("Continuar") }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Ferramentas
        Row(Modifier.fillMaxWidth().widthIn(max = 560.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            Tool("↶", "Desfazer", enabled = g.canUndo()) { if (!app.paused) { g.undo(); app.saveGame() } }
            Tool("⌫", "Apagar") { if (!app.paused) handle(g.erase(), g.selected) }
            Tool("✎", if (g.notesMode) "Notas: ON" else "Notas: OFF", active = g.notesMode) { if (!app.paused) g.toggleNotes() }
            Tool("💡", "Dica${if (g.hints > 0) " (${g.hints})" else ""}") {
                if (!app.paused) {
                    val i = g.hint()
                    if (i >= 0) handle(if (g.finished) Move.WIN else Move.CORRECT, i)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Teclado numérico: dígito + quantos faltam
        val rem = g.remaining()
        Row(Modifier.fillMaxWidth().widthIn(max = 560.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (d in 1..g.n) {
                val done = rem[d] <= 0
                Column(
                    Modifier.weight(1f).height(66.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (done) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .4f) else MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .6f), RoundedCornerShape(12.dp))
                        .clickable(enabled = !done && !app.paused) {
                            val cell = g.selected
                            handle(g.place(d), cell)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        "$d",
                        fontSize = if (g.notesMode) 20.sp else 28.sp,
                        fontWeight = FontWeight.Medium,
                        color = when {
                            done -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .35f)
                            g.notesMode -> MaterialTheme.colorScheme.onSurfaceVariant
                            else -> bc.user
                        },
                    )
                    Text(
                        if (done) "✓" else "${rem[d]}",
                        fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (g.selected < 0 && !app.paused) {
            Text("Toque numa célula e depois no número.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Stat(label: String, value: String, color: Color?, end: Boolean = false) {
    Column(horizontalAlignment = if (end) Alignment.End else Alignment.Start) {
        Text(label.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = color ?: MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun Tool(icon: String, label: String, enabled: Boolean = true, active: Boolean = false, onClick: () -> Unit) {
    val col = when {
        active -> MaterialTheme.colorScheme.primary
        enabled -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .4f)
    }
    Column(
        Modifier.clip(RoundedCornerShape(14.dp))
            .background(if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(icon, fontSize = 24.sp, color = col)
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = col)
    }
}

@Composable
private fun OutcomeDialog(app: AppState, o: Outcome) {
    val g = app.game
    AlertDialog(
        onDismissRequest = {},
        title = {
            Text(
                if (o.won) "🏆  Parabéns!" else "💔  Fim de jogo",
                fontWeight = FontWeight.ExtraBold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
            )
        },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (o.won) {
                    Text("★".repeat(o.stars) + "☆".repeat(3 - o.stars), fontSize = 34.sp, color = MaterialTheme.colorScheme.tertiary)
                    Text("${o.score} pontos", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    if (o.bestBefore == null || o.score > o.bestBefore) {
                        Text("✨ Melhor pontuação neste jogo!", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    } else {
                        Text("Seu recorde aqui: ${o.bestBefore} pts", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Tempo ${Sudoku.formatTime(o.timeSec)} · Erros ${o.errors} · Dicas ${o.hints}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (o.unlockedLevel != null) {
                        Spacer(Modifier.height(12.dp))
                        Text("🔓 Nível ${o.unlockedLevel} desbloqueado!", fontSize = 18.sp, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary)
                    } else if (g != null) {
                        val p = app.profile
                        val done = p?.completedIn(g.level, g.track) ?: 0
                        if (done < Sudoku.GAMES_PER_LEVEL) {
                            Spacer(Modifier.height(8.dp))
                            Text("Nível ${g.level}: $done/10 concluídos", fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    Text("Você cometeu ${Sudoku.MAX_ERRORS} erros.\nTente o mesmo tabuleiro de novo!", textAlign = TextAlign.Center)
                }
            }
        },
        confirmButton = {
            if (o.won) {
                val next = app.nextAfterCurrent()
                if (next != null) {
                    Button(onClick = { app.startGame(g?.track ?: Track.CLASSIC, next.first, next.second) }) {
                        Text("Próximo: N${next.first} · J${next.second}")
                    }
                }
            } else {
                Button(onClick = { app.restartSame() }) { Text("Tentar de novo") }
            }
        },
        dismissButton = {
            TextButton(onClick = { app.goBack() }) { Text("Voltar") }
        },
    )
}

@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, action: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp).height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Box(
                Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onBack).padding(10.dp),
            ) { Text("←", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
        } else Spacer(Modifier.padding(start = 10.dp))
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f).padding(start = 4.dp))
        if (action != null) action()
    }
}

@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = modifier.height(52.dp), shape = RoundedCornerShape(16.dp)) {
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    }
}
