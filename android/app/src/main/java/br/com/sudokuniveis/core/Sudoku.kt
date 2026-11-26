package br.com.sudokuniveis.core

import java.util.Random
import kotlin.math.max

/** Regras do modo Clássico 9×9 (100 níveis × 10 jogos) e utilidades comuns. */
object Sudoku {
    const val LEVELS = 100
    const val GAMES_PER_LEVEL = 10
    const val MAX_ERRORS = 3

    private val S = Shape.S9
    val ROW get() = S.row
    val COL get() = S.col
    val BOX get() = S.box
    val PEERS get() = S.peers
    val UNITS get() = S.units

    /** Quantas pistas o tabuleiro tem em cada nível: 45 no nível 1 até 23 no nível 100. */
    fun cluesFor(level: Int): Int {
        val l = level.coerceIn(1, LEVELS)
        return 45 - ((l - 1) * 22 + 49) / 99
    }

    fun solve(grid: IntArray, limit: Int, rnd: Random? = null) = S.solve(grid, limit, rnd)

    /**
     * Gera o jogo [game] (1..10) do [level] (1..100) do Clássico. Determinístico:
     * o mesmo nível/jogo sempre produz o mesmo tabuleiro.
     */
    fun generate(level: Int, game: Int): Shape.Puzzle =
        S.generate(cluesFor(level), Random(level * 7919L + game * 104_729L + 20_261_125L))

    /** Pontuação: base cresce com o nível; erros, dicas e tempo acima da meta descontam. */
    fun score(level: Int, timeSec: Int, errors: Int, hints: Int): Int {
        val base = 500 + level * 20
        val timePenalty = max(0, timeSec - parSeconds(level)) / 2
        return max(50, base - errors * 60 - hints * 90 - timePenalty)
    }

    /** Tempo-meta do nível, em segundos (3 min no nível 1, ~23 min no nível 100). */
    fun parSeconds(level: Int): Int = 180 + (level - 1) * 12

    fun stars(errors: Int, hints: Int): Int = when {
        errors == 0 && hints == 0 -> 3
        errors + hints <= 2 -> 2
        else -> 1
    }

    fun key(level: Int, game: Int) = "$level-$game"

    fun formatTime(sec: Int): String {
        val s = max(0, sec)
        val h = s / 3600; val m = (s % 3600) / 60; val ss = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, ss) else "%02d:%02d".format(m, ss)
    }
}
