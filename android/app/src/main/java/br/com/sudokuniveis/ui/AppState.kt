package br.com.sudokuniveis.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import br.com.sudokuniveis.core.Game
import br.com.sudokuniveis.core.Profile
import br.com.sudokuniveis.core.Result
import br.com.sudokuniveis.core.Store
import br.com.sudokuniveis.core.Sudoku
import br.com.sudokuniveis.core.ThemeMode
import br.com.sudokuniveis.core.Track
import br.com.sudokuniveis.core.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Screen {
    data object Home : Screen
    data class Levels(val track: Track) : Screen
    data class Level(val track: Track, val n: Int) : Screen
    data object Play : Screen
    data object History : Screen
    data object Suggestions : Screen
    data object Settings : Screen
}

/** Resumo de uma partida encerrada, para o diálogo de vitória/derrota. */
data class Outcome(
    val won: Boolean, val score: Int, val stars: Int, val timeSec: Int,
    val errors: Int, val hints: Int, val bestBefore: Int?, val unlockedLevel: Int?,
)

class AppState(context: Context) {
    val store = Store(context)

    var theme by mutableStateOf(store.theme)
    var profile by mutableStateOf<Profile?>(null); private set
    /** Muda sempre que o perfil (progresso/histórico/sugestões) muda. */
    var profileVersion by mutableIntStateOf(0); private set

    var screen by mutableStateOf<Screen>(Screen.Home); private set
    private val back = ArrayDeque<Screen>()

    var game by mutableStateOf<Game?>(null); private set
    var gameVersion by mutableIntStateOf(0); private set
    var loading by mutableStateOf(false); private set
    var paused by mutableStateOf(false)
    var outcome by mutableStateOf<Outcome?>(null)

    /**
     * Escopo do app inteiro: a geração do tabuleiro roda aqui para não ser
     * cancelada quando a tela que tocou "Jogar" sai de cena (era o bug do
     * "fica só carregando").
     */
    private val scope = MainScope()

    init {
        // Sem login: usa o jogador já existente (mantém o progresso) ou cria um local.
        val users = store.users()
        val u = users.firstOrNull { it.id == store.currentUserId } ?: users.firstOrNull()
            ?: store.createUser("Jogador", "")!!
        open(u)
    }

    private fun open(u: User) {
        profile = store.load(u)
        store.currentUserId = u.id
        back.clear()
        screen = Screen.Home
        profileVersion++
    }

    fun go(s: Screen) {
        back.addLast(screen)
        screen = s
    }

    /** Volta uma tela. Retorna false se já está na raiz (aí o app fecha). */
    fun goBack(): Boolean {
        if (screen == Screen.Play) leaveGame()
        val prev = back.removeLastOrNull() ?: return false
        screen = prev
        return true
    }

    fun touchProfile() {
        profile?.let { store.save(it) }
        profileVersion++
    }

    fun setThemeMode(m: ThemeMode) { theme = m; store.theme = m }

    // ---------- Partida ----------
    /** Jogo em andamento salvo: modo, nível e jogo. */
    data class SavedInfo(val track: Track, val level: Int, val index: Int)

    val savedGameInfo: SavedInfo?
        get() = profile?.saved?.let { SavedInfo(Track.fromId(it.optString("track")), it.optInt("level"), it.optInt("index")) }
            ?.takeIf { it.level > 0 }

    private fun isSaved(t: Track, level: Int, index: Int) = savedGameInfo == SavedInfo(t, level, index)

    private var loadJob: Job? = null

    fun startGame(track: Track, level: Int, index: Int) {
        val p = profile ?: return
        if (!p.isUnlocked(level, track)) return
        saveGame()
        outcome = null
        paused = false
        loading = true
        game = null
        if (screen != Screen.Play) go(Screen.Play)
        val saved = p.saved
        val restored = if (saved != null && isSaved(track, level, index)) {
            Game.fromJson(saved)
        } else null
        loadJob?.cancel()
        loadJob = scope.launch {
            try {
                val newGame = restored ?: withContext(Dispatchers.Default) {
                    val pz = track.generate(level, index)
                    Game(track, level, index, pz.givens, pz.solution)
                }
                if (screen == Screen.Play) attach(newGame)
            } finally {
                loading = false
            }
        }
    }

    fun restartSame() {
        val g = game ?: return
        outcome = null
        paused = false
        attach(Game(g.track, g.level, g.index, g.givens, g.solution))
        saveGame()
    }

    private fun attach(g: Game) {
        g.onChange = { gameVersion++ }
        game = g
        gameVersion++
    }

    fun bump() { gameVersion++ }

    fun saveGame() {
        val g = game ?: return
        val p = profile ?: return
        if (!g.finished && !g.lost) {
            p.saved = g.toJson()
            store.save(p)
        }
    }

    private fun leaveGame() {
        saveGame()
        game = null
        outcome = null
        paused = false
        profileVersion++
    }

    /** Chamado quando a partida termina (vitória ou 3 erros). */
    fun finishGame() {
        val g = game ?: return
        val p = profile ?: return
        val won = g.finished
        val t = g.track
        val before = p.best[t.key(g.level, g.index)]?.score
        val wasUnlocked = g.level < t.levels && p.isUnlocked(g.level + 1, t)
        val r = Result(g.level, g.index, if (won) g.score() else 0, if (won) g.stars() else 0,
            g.timeSec, g.errors, g.hints, System.currentTimeMillis(), won, t)
        p.record(r)
        if (isSaved(t, g.level, g.index)) p.saved = null
        val unlocked = if (won && g.level < t.levels && !wasUnlocked && p.isUnlocked(g.level + 1, t)) g.level + 1 else null
        store.save(p)
        profileVersion++
        outcome = Outcome(won, r.score, r.stars, r.timeSec, r.errors, r.hints, before, unlocked)
    }

    /** Próximo jogo depois do atual: o seguinte no nível, ou o primeiro pendente em geral. */
    fun nextAfterCurrent(): Pair<Int, Int>? {
        val g = game ?: return profile?.nextGame()
        val p = profile ?: return null
        for (i in g.index + 1..Sudoku.GAMES_PER_LEVEL) if (!p.best.containsKey(g.track.key(g.level, i))) return g.level to i
        return p.nextGame(g.track)
    }
}
