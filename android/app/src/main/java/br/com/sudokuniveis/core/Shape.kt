package br.com.sudokuniveis.core

import java.util.Random

/**
 * Formato de um tabuleiro N×N com blocos de [br] linhas × [bc] colunas.
 * 4×4 (2×2), 6×6 (2×3), 8×8 (2×4) e 9×9 (3×3).
 */
class Shape private constructor(val n: Int, val br: Int, val bc: Int) {
    val cells = n * n
    private val all = ((1 shl (n + 1)) - 1) and 1.inv() // bits 1..n

    val row = IntArray(cells) { it / n }
    val col = IntArray(cells) { it % n }
    val box = IntArray(cells) { (row[it] / br) * (n / bc) + col[it] / bc }

    val peers: Array<IntArray> = Array(cells) { i ->
        (0 until cells).filter { j -> j != i && (row[j] == row[i] || col[j] == col[i] || box[j] == box[i]) }.toIntArray()
    }

    val units: List<IntArray> = buildList {
        for (k in 0 until n) add(IntArray(n) { k * n + it })
        for (k in 0 until n) add(IntArray(n) { it * n + k })
        for (k in 0 until n) add((0 until cells).filter { box[it] == k }.toIntArray())
    }

    val label get() = "$n×$n"

    class Solved(val count: Int, val solution: IntArray?)

    fun solve(grid: IntArray, limit: Int, rnd: Random? = null): Solved {
        val s = Solver(grid, limit, rnd)
        return Solved(s.run(), s.solution)
    }

    private inner class Solver(grid: IntArray, val limit: Int, val rnd: Random?) {
        val g = grid.copyOf()
        val rm = IntArray(n); val cm = IntArray(n); val bm = IntArray(n)
        var count = 0
        var solution: IntArray? = null
        var valid = true

        init {
            for (i in 0 until cells) {
                val v = g[i]
                if (v == 0) continue
                val b = 1 shl v
                if (((rm[row[i]] or cm[col[i]] or bm[box[i]]) and b) != 0) valid = false
                rm[row[i]] = rm[row[i]] or b
                cm[col[i]] = cm[col[i]] or b
                bm[box[i]] = bm[box[i]] or b
            }
        }

        fun run(): Int {
            if (!valid) return 0
            search()
            return count
        }

        private fun search(): Boolean {
            var best = -1; var bestMask = 0; var bestQ = n + 1
            for (i in 0 until cells) {
                if (g[i] != 0) continue
                val m = all and (rm[row[i]] or cm[col[i]] or bm[box[i]]).inv()
                val q = Integer.bitCount(m)
                if (q == 0) return false
                if (q < bestQ) { best = i; bestMask = m; bestQ = q; if (q == 1) break }
            }
            if (best == -1) {
                count++
                if (solution == null) solution = g.copyOf()
                return count >= limit
            }
            val digits = (1..n).filter { bestMask and (1 shl it) != 0 }.toMutableList()
            if (rnd != null) digits.shuffle(rnd)
            val r = row[best]; val c = col[best]; val q = box[best]
            for (d in digits) {
                val bit = 1 shl d
                g[best] = d; rm[r] = rm[r] or bit; cm[c] = cm[c] or bit; bm[q] = bm[q] or bit
                if (search()) return true
                g[best] = 0; rm[r] = rm[r] and bit.inv(); cm[c] = cm[c] and bit.inv(); bm[q] = bm[q] and bit.inv()
            }
            return false
        }
    }

    class Puzzle(val shape: Shape, val givens: IntArray, val solution: IntArray) {
        val clues: Int get() = givens.count { it != 0 }
    }

    /** Gera um tabuleiro com solução única e o mais perto possível de [target] pistas. */
    fun generate(target: Int, rnd: Random): Puzzle {
        var best = attempt(target, rnd)
        var tries = 1
        while (best.clues > target && tries < 12) {
            val p = attempt(target, rnd)
            if (p.clues < best.clues) best = p
            tries++
        }
        return best
    }

    private fun attempt(target: Int, rnd: Random): Puzzle {
        val solution = solve(IntArray(cells), 1, rnd).solution!!
        val board = solution.copyOf()
        var clues = cells
        val last = cells - 1
        // Fase 1: remove em pares simétricos (visual clássico)
        val order = (0 until cells).toMutableList().also { it.shuffle(rnd) }
        for (i in order) {
            if (clues <= target) break
            val j = last - i
            if (board[i] == 0) continue
            val qty = if (i == j) 1 else 2
            if (clues - qty < target - 1) continue
            val vi = board[i]; val vj = board[j]
            board[i] = 0; board[j] = 0
            if (solve(board, 2).count == 1) clues -= qty else { board[i] = vi; board[j] = vj }
        }
        // Fase 2: células isoladas, se ainda faltar
        if (clues > target) {
            val order2 = (0 until cells).toMutableList().also { it.shuffle(rnd) }
            for (i in order2) {
                if (clues <= target) break
                if (board[i] == 0) continue
                val v = board[i]
                board[i] = 0
                if (solve(board, 2).count == 1) clues-- else board[i] = v
            }
        }
        return Puzzle(this, board, solution)
    }

    companion object {
        val S4 = Shape(4, 2, 2)
        val S6 = Shape(6, 2, 3)
        val S8 = Shape(8, 2, 4)
        val S9 = Shape(9, 3, 3)
        fun of(n: Int) = when (n) { 4 -> S4; 6 -> S6; 8 -> S8; else -> S9 }
    }
}

/** Os dois modos de jogo. Cada um tem seus níveis, com 10 jogos por nível. */
enum class Track(val id: String, val title: String, val levels: Int) {
    CLASSIC("", "Clássico 9×9", 100),
    GROWING("c", "Crescente 4×4 → 9×9", 40);

    val totalGames get() = levels * Sudoku.GAMES_PER_LEVEL

    /** Crescente: níveis 1–10 = 4×4, 11–20 = 6×6, 21–30 = 8×8, 31–40 = 9×9. */
    fun shape(level: Int): Shape = if (this == CLASSIC) Shape.S9 else when ((level - 1) / 10) {
        0 -> Shape.S4; 1 -> Shape.S6; 2 -> Shape.S8; else -> Shape.S9
    }

    /** Posição do nível dentro do seu tamanho (0..9), para a dificuldade subir aos poucos. */
    private fun step(level: Int) = (level - 1) % 10

    fun clues(level: Int): Int {
        if (this == CLASSIC) return Sudoku.cluesFor(level)
        val (easy, hard) = when (shape(level).n) { 4 -> 10 to 6; 6 -> 22 to 13; 8 -> 36 to 24; else -> 40 to 27 }
        return easy - ((easy - hard) * step(level) + 4) / 9
    }

    fun parSeconds(level: Int): Int = if (this == CLASSIC) Sudoku.parSeconds(level) else
        when (shape(level).n) { 4 -> 45; 6 -> 120; 8 -> 300; else -> 420 } + step(level) * 10

    fun score(level: Int, timeSec: Int, errors: Int, hints: Int): Int {
        if (this == CLASSIC) return Sudoku.score(level, timeSec, errors, hints)
        val base = 200 + level * 15
        val timePenalty = maxOf(0, timeSec - parSeconds(level)) / 2
        return maxOf(30, base - errors * 60 - hints * 90 - timePenalty)
    }

    fun key(level: Int, game: Int) = if (id.isEmpty()) "$level-$game" else "$id:$level-$game"

    fun generate(level: Int, game: Int): Shape.Puzzle =
        if (this == CLASSIC) Sudoku.generate(level, game)
        else shape(level).generate(clues(level), Random(level * 6007L + game * 92_821L + 777_001L))

    /** Nome curto do nível, ex.: "Nível 12 · 6×6". */
    fun levelName(level: Int) = if (this == CLASSIC) "Nível $level" else "Nível $level · ${shape(level).label}"

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == (id ?: "") } ?: CLASSIC
    }
}
