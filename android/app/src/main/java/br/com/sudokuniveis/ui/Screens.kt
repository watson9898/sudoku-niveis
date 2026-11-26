package br.com.sudokuniveis.ui

import android.app.TimePickerDialog
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.sudokuniveis.core.Profile
import br.com.sudokuniveis.core.Reminder
import br.com.sudokuniveis.core.Store
import br.com.sudokuniveis.core.Sudoku
import br.com.sudokuniveis.core.Suggestion
import br.com.sudokuniveis.core.ThemeMode
import br.com.sudokuniveis.core.Track
import br.com.sudokuniveis.core.User
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun Root(app: AppState, requestNotifications: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            when (val s = app.screen) {
                Screen.Home -> HomeScreen(app)
                is Screen.Levels -> LevelsScreen(app, s.track)
                is Screen.Level -> LevelScreen(app, s.track, s.n)
                Screen.Play -> GameScreen(app)
                Screen.History -> HistoryScreen(app)
                Screen.Suggestions -> SuggestionsScreen(app)
                Screen.Settings -> SettingsScreen(app, requestNotifications)
            }
        }
    }
}

private fun toast(ctx: android.content.Context, msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

@Composable
private fun Card(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier.clip(shape).background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .45f), shape)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(16.dp),
    ) { content() }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
}

@Composable
private fun Avatar(name: String, size: Int = 44) {
    val palette = listOf(Color(0xFF1F4FD1), Color(0xFF0E8A5F), Color(0xFFB4441E), Color(0xFF7A3FC7), Color(0xFFC2185B), Color(0xFF00838F))
    val col = palette[Math.floorMod(name.lowercase().hashCode(), palette.size)]
    Box(Modifier.size(size.dp).clip(CircleShape).background(col), contentAlignment = Alignment.Center) {
        Text(name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size * 0.45).sp)
    }
}

// ======================= INÍCIO =======================
@Composable
fun HomeScreen(app: AppState) {
    val p = app.profile ?: return
    @Suppress("UNUSED_VARIABLE") val v = app.profileVersion
    val today = Store.day()
    val playedToday = p.playDays.contains(today)
    val streak = p.streak()
    val saved = app.savedGameInfo
    val sysDark = androidx.compose.foundation.isSystemInDarkTheme()
    val dark = when (app.theme) { ThemeMode.DARK -> true; ThemeMode.LIGHT -> false; ThemeMode.SYSTEM -> sysDark }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Sudoku Níveis", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                Text("${p.totalScore} pontos · ⭐ ${p.totalStars}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(
                Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { app.setThemeMode(if (dark) ThemeMode.LIGHT else ThemeMode.DARK) }.padding(10.dp),
            ) { Text(if (dark) "☀️" else "🌙", fontSize = 20.sp) }
        }

        Spacer(Modifier.height(16.dp))
        Card(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🔥", fontSize = 34.sp)
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (streak == 1) "1 dia seguido" else "$streak dias seguidos", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(
                        if (playedToday) "✓ Você já jogou hoje. Volte amanhã!" else "Jogue hoje para manter a sequência.",
                        color = if (playedToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        if (saved != null) {
            val label = if (saved.track == Track.CLASSIC) "Nível ${saved.level} · Jogo ${saved.index}"
            else "${saved.track.shape(saved.level).label} · Nível ${saved.level} · Jogo ${saved.index}"
            Button(
                onClick = { app.startGame(saved.track, saved.level, saved.index) },
                modifier = Modifier.fillMaxWidth().height(58.dp), shape = RoundedCornerShape(18.dp),
            ) { Text("▶  Continuar · $label", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(6.dp))
        }

        SectionTitle("Modos de jogo")
        ModeCard(app, p, Track.CLASSIC, "🔢", "100 níveis · tabuleiro 9×9 · números 1–9")
        Spacer(Modifier.height(10.dp))
        ModeCard(app, p, Track.GROWING, "🧩", "Começa no 4×4 (1–4), passa por 6×6 e 8×8 e chega ao 9×9")
        Spacer(Modifier.height(10.dp))
        MenuItem("📈", "Histórico de pontuação", "${p.history.size} partidas registradas") { app.go(Screen.History) }
        MenuItem("💬", "Sugestões", "Envie ideias para melhorar o jogo") { app.go(Screen.Suggestions) }
        MenuItem("⚙️", "Configurações", "Tema e lembrete diário") { app.go(Screen.Settings) }
        Spacer(Modifier.height(8.dp))
        Text("Seu progresso é salvo automaticamente.", fontSize = 13.sp, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun MenuItem(icon: String, title: String, sub: String, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(bottom = 8.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(icon, fontSize = 26.sp)
            Spacer(Modifier.size(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(sub, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("›", fontSize = 26.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ModeCard(app: AppState, p: Profile, track: Track, icon: String, sub: String) {
    val next = p.nextGame(track)
    val done = p.completedTotal(track)
    val total = track.totalGames
    Card(Modifier.fillMaxWidth()) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(icon, fontSize = 30.sp)
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(track.title, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    Text(sub, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                LinearProgressIndicator(
                    progress = { done / total.toFloat() },
                    modifier = Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)),
                )
                Text("  $done/$total", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (next != null) {
                    Button(
                        onClick = { app.startGame(track, next.first, next.second) },
                        modifier = Modifier.weight(1.4f).height(50.dp), shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(
                            if (track == Track.CLASSIC) "Jogar N${next.first} · J${next.second}"
                            else "Jogar ${track.shape(next.first).label} · N${next.first}",
                            fontWeight = FontWeight.Bold, fontSize = 15.sp,
                        )
                    }
                } else {
                    Text("🏆 Modo completo!", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1.4f).padding(top = 12.dp))
                }
                SecondaryButton("Níveis", Modifier.weight(1f)) { app.go(Screen.Levels(track)) }
            }
        }
    }
}

// ======================= NÍVEIS =======================
@Composable
fun LevelsScreen(app: AppState, track: Track) {
    val p = app.profile ?: return
    @Suppress("UNUSED_VARIABLE") val v = app.profileVersion
    val ctx = LocalContext.current
    val top = p.highestUnlocked(track)
    val grid = rememberLazyGridState(initialFirstVisibleItemIndex = ((top - 1) / 5) * 5)
    Column(Modifier.fillMaxSize()) {
        TopBar(if (track == Track.CLASSIC) "Níveis · Clássico" else "Níveis · Crescente", onBack = { app.goBack() })
        Text("Conclua os 10 jogos de um nível para liberar o próximo.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 20.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(5), state = grid,
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(track.levels) { k ->
                val level = k + 1
                val open = p.isUnlocked(level, track)
                val done = p.completedIn(level, track)
                val full = done == Sudoku.GAMES_PER_LEVEL
                val shape = RoundedCornerShape(14.dp)
                val bg = when {
                    full -> MaterialTheme.colorScheme.primary
                    open -> MaterialTheme.colorScheme.surface
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f)
                }
                val fg = when {
                    full -> MaterialTheme.colorScheme.onPrimary
                    open -> MaterialTheme.colorScheme.onSurface
                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .5f)
                }
                Column(
                    Modifier.aspectRatio(.9f).clip(shape).background(bg)
                        .border(if (level == top && !full) 2.dp else 1.dp,
                            if (level == top && !full) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = .45f), shape)
                        .clickable {
                            if (open) app.go(Screen.Level(track, level))
                            else toast(ctx, "Conclua os 10 jogos do nível ${level - 1} para liberar")
                        },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Text(if (open) "$level" else "🔒", fontSize = if (open) 20.sp else 16.sp, fontWeight = FontWeight.ExtraBold, color = fg)
                    Text(
                        if (track == Track.GROWING) track.shape(level).label + (if (open) " Â· $done" else "")
                        else if (open) "$done/10" else "$level",
                        fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = fg.copy(alpha = .8f),
                    )
                }
            }
        }
    }
}

@Composable
fun LevelScreen(app: AppState, track: Track, level: Int) {
    val p = app.profile ?: return
    @Suppress("UNUSED_VARIABLE") val v = app.profileVersion
    val saved = app.savedGameInfo
    Column(Modifier.fillMaxSize()) {
        TopBar(track.levelName(level), onBack = { app.goBack() })
        Column(Modifier.padding(horizontal = 20.dp)) {
            val sh = track.shape(level)
            Text("Tabuleiro ${sh.label} (números 1–${sh.n}) · ${track.clues(level)} pistas · meta ${Sudoku.formatTime(track.parSeconds(level))}",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            val done = p.completedIn(level, track)
            LinearProgressIndicator(progress = { done / 10f }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)))
            Text("$done de 10 concluídos" + if (done == 10 && level < track.levels) " · nível ${level + 1} liberado ✓" else "",
                fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2), contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(Sudoku.GAMES_PER_LEVEL) { k ->
                val game = k + 1
                val b = p.best[track.key(level, game)]
                val inProgress = saved == AppState.SavedInfo(track, level, game)
                Card(onClick = { app.startGame(track, level, game) }) {
                    Column(Modifier.fillMaxWidth()) {
                        Text("Jogo $game", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                        if (b != null) {
                            Text("★".repeat(b.stars) + "☆".repeat(3 - b.stars), color = MaterialTheme.colorScheme.tertiary, fontSize = 20.sp)
                            Text("${b.score} pts · ${Sudoku.formatTime(b.timeSec)}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Text("☆☆☆", color = MaterialTheme.colorScheme.outline, fontSize = 20.sp)
                            Text(if (inProgress) "▶ Em andamento" else "Não jogado", fontSize = 13.sp,
                                color = if (inProgress) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

// ======================= HISTÓRICO =======================
@Composable
fun HistoryScreen(app: AppState) {
    val p = app.profile ?: return
    @Suppress("UNUSED_VARIABLE") val v = app.profileVersion
    val fmt = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")) }
    val list = remember(p.history.size) { p.history.asReversed().toList() }
    val wins = p.history.count { it.won }
    val bestScore = p.history.filter { it.won }.maxOfOrNull { it.score } ?: 0
    Column(Modifier.fillMaxSize()) {
        TopBar("Histórico de pontuação", onBack = { app.goBack() })
        LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBox("Pontos", "${p.totalScore}", Modifier.weight(1f))
                    StatBox("Concluídos", "${p.totalCompleted}", Modifier.weight(1f))
                    StatBox("Estrelas", "${p.totalStars}", Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBox("Melhor", "$bestScore", Modifier.weight(1f))
                    StatBox("Vitórias", "$wins/${p.history.size}", Modifier.weight(1f))
                    StatBox("Sequência", "${p.streak()} 🔥", Modifier.weight(1f))
                }
                SectionTitle("Partidas")
                if (list.isEmpty()) Text("Nenhuma partida terminada ainda.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(list) { r ->
                Card(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text((if (r.track == Track.CLASSIC) "" else "Crescente ${r.track.shape(r.level).label} · ") +
                                "Nível ${r.level} · Jogo ${r.game}", fontWeight = FontWeight.Bold)
                            Text("${fmt.format(Date(r.date))} · ${Sudoku.formatTime(r.timeSec)} · ${r.errors} erro(s) · ${r.hints} dica(s)",
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            if (r.won) {
                                Text("${r.score} pts", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                                Text("★".repeat(r.stars), color = MaterialTheme.colorScheme.tertiary)
                            } else {
                                Text("Derrota", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBox(label: String, value: String, modifier: Modifier) {
    Card(modifier) {
        Column {
            Text(label.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = .6.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

// ======================= SUGESTÕES =======================
@Composable
fun SuggestionsScreen(app: AppState) {
    val p = app.profile ?: return
    @Suppress("UNUSED_VARIABLE") val v = app.profileVersion
    val ctx = LocalContext.current
    var text by remember { mutableStateOf("") }
    val fmt = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")) }
    Column(Modifier.fillMaxSize()) {
        TopBar("Sugestões", onBack = { app.goBack() })
        LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
            item {
                Text("Tem uma ideia para o jogo? Escreva aqui. Fica salva no seu perfil e você pode compartilhar.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = text, onValueChange = { text = it.take(1000) },
                    label = { Text("Sua sugestão") }, minLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            if (text.isBlank()) toast(ctx, "Escreva a sugestão primeiro")
                            else {
                                p.suggestions.add(Suggestion(text.trim(), System.currentTimeMillis()))
                                app.touchProfile(); text = ""
                                toast(ctx, "Sugestão salva. Obrigado! 💙")
                            }
                        },
                        modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(16.dp),
                    ) { Text("Salvar") }
                    SecondaryButton("Compartilhar", Modifier.weight(1f)) {
                        val all = (if (text.isNotBlank()) listOf(text.trim()) else emptyList()) + p.suggestions.map { it.text }
                        if (all.isEmpty()) toast(ctx, "Nenhuma sugestão para compartilhar")
                        else {
                            val body = "Sugestões para o Sudoku Níveis:\n\n" + all.joinToString("\n\n") { "• $it" }
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_SUBJECT, "Sugestões – Sudoku Níveis")
                                .putExtra(Intent.EXTRA_TEXT, body)
                            ctx.startActivity(Intent.createChooser(send, "Compartilhar sugestões"))
                        }
                    }
                }
                SectionTitle("Suas sugestões (${p.suggestions.size})")
                if (p.suggestions.isEmpty()) Text("Nenhuma ainda.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(p.suggestions.asReversed().toList()) { s ->
                Card(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Column {
                        Text(s.text)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(fmt.format(Date(s.date)), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f))
                            TextButton(onClick = { p.suggestions.remove(s); app.touchProfile() }) { Text("Apagar") }
                        }
                    }
                }
            }
        }
    }
}

// ======================= CONFIGURAÇÕES =======================
@Composable
fun SettingsScreen(app: AppState, requestNotifications: () -> Unit) {
    val p: Profile = app.profile ?: return
    val ctx = LocalContext.current
    var remOn by remember { mutableStateOf(app.store.reminderEnabled) }
    var hour by remember { mutableStateOf(app.store.reminderHour) }
    var minute by remember { mutableStateOf(app.store.reminderMinute) }
    var vib by remember { mutableStateOf(app.store.vibrate) }

    Column(Modifier.fillMaxSize()) {
        TopBar("Configurações", onBack = { app.goBack() })
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            SectionTitle("Tema")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeOption("📱 Sistema", app.theme == ThemeMode.SYSTEM, Modifier.weight(1f)) { app.setThemeMode(ThemeMode.SYSTEM) }
                ThemeOption("☀️ Claro", app.theme == ThemeMode.LIGHT, Modifier.weight(1f)) { app.setThemeMode(ThemeMode.LIGHT) }
                ThemeOption("🌙 Escuro", app.theme == ThemeMode.DARK, Modifier.weight(1f)) { app.setThemeMode(ThemeMode.DARK) }
            }

            SectionTitle("Lembrete diário")
            Card(Modifier.fillMaxWidth()) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Lembrar de jogar todo dia", fontWeight = FontWeight.Bold)
                            Text("Só avisa se você ainda não completou um jogo no dia.", fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = remOn, onCheckedChange = {
                            remOn = it; app.store.reminderEnabled = it; Reminder.apply(ctx)
                            if (it && !Reminder.canNotify(ctx)) requestNotifications()
                        })
                    }
                    if (remOn) {
                        Spacer(Modifier.height(10.dp))
                        SecondaryButton("⏰ Horário: %02d:%02d".format(hour, minute), Modifier.fillMaxWidth()) {
                            TimePickerDialog(ctx, { _, h, m ->
                                hour = h; minute = m
                                app.store.reminderHour = h; app.store.reminderMinute = m
                                Reminder.apply(ctx)
                                toast(ctx, "Lembrete às %02d:%02d".format(h, m))
                            }, hour, minute, true).show()
                        }
                        if (!Reminder.canNotify(ctx)) {
                            TextButton(onClick = requestNotifications) { Text("⚠️ Permitir notificações") }
                        }
                        Text("No Xiaomi/POCO, para o lembrete não ser bloqueado: Configurações › Apps › Sudoku Níveis › Economia de bateria › Sem restrições.",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }

            SectionTitle("Jogo")
            Card(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Vibrar ao errar", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Switch(checked = vib, onCheckedChange = { vib = it; app.store.vibrate = it })
                }
            }

            SectionTitle("Progresso")
            Card(Modifier.fillMaxWidth()) {
                Column {
                    Text("Clássico ${p.completedTotal(Track.CLASSIC)}/1000 · Crescente ${p.completedTotal(Track.GROWING)}/400 · ${p.totalScore} pontos", fontWeight = FontWeight.Bold)
                    Text("Salvo automaticamente neste celular, inclusive o jogo em andamento.",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(24.dp))
            Text("Sudoku Níveis 1.1 · Clássico 1000 jogos · Crescente 400 jogos", fontSize = 12.sp, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ThemeOption(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.height(50.dp).clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
            .border(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = .5f), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
}
