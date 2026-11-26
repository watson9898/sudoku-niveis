package br.com.sudokuniveis.core

import org.json.JSONArray
import org.json.JSONObject

/** Resultado de uma jogada, para a interface reagir (animação, vibração, diálogos). */
enum class Move { NONE, NOTE, CORRECT, WRONG, WIN, LOSE, BLOCKED }

/**
 * Estado de uma partida. Classe sem dependência de Android/Compose para poder
 * ser testada; a interface observa [version], que muda a cada alteração.
 */
class Game(
    val track: Track,
    val level: Int,
    val index: Int,
    val givens: IntArray,
    val solution: IntArray,
) {
    val shape: Shape = track.shape(level)
    val n get() = shape.n
    val cells get() = shape.cells
    val values: IntArray = givens.copyOf()
    val notes = IntArray(givens.size)
    var errors = 0; private set
    var hints = 0; private set
    var timeSec = 0
    var selected = -1
    var notesMode = false
    var finished = false; private set
    var lost = false; private set

    /** Cada item: lista de (célula, valorAnterior, notasAnteriores). */
    private val history = ArrayDeque<List<IntArray>>()
    var onChange: (() -> Unit)? = null

    fun canUndo() = history.isNotEmpty()
    fun isGiven(i: Int) = givens[i] != 0
    fun locked(i: Int) = givens[i] != 0 || values[i] == solution[i]
    fun isWrong(i: Int) = values[i] != 0 && values[i] != solution[i]

    /** Quantos de cada dígito ainda faltam colocar corretamente (índice 1..9). */
    fun remaining(): IntArray {
        val r = IntArray(n + 1) { n }
        for (i in 0 until cells) if (values[i] != 0 && values[i] == solution[i]) r[values[i]]--
        return r
    }

    private var pending: LinkedHashMap<Int, IntArray>? = null
    private fun begin() { pending = LinkedHashMap() }
    private fun set(i: Int, v: Int, n: Int) {
        pending?.let { if (!it.containsKey(i)) it[i] = intArrayOf(i, values[i], notes[i]) }
        values[i] = v; notes[i] = n
    }
    private fun commit() {
        val p = pending
        if (p != null && p.isNotEmpty()) {
            history.addLast(p.values.toList())
            while (history.size > 300) history.removeFirst()
        }
        pending = null
    }
    private fun changed() = onChange?.invoke()

    fun select(i: Int) {
        if (finished || lost) return
        selected = i
        changed()
    }

    private fun clearPeerNotes(i: Int, d: Int) {
        val bit = 1 shl d
        for (j in shape.peers[i]) if (notes[j] and bit != 0) set(j, values[j], notes[j] and bit.inv())
    }

    fun place(d: Int): Move {
        if (finished || lost) return Move.NONE
        val i = selected
        if (i < 0) return Move.NONE
        if (locked(i)) return Move.BLOCKED
        if (notesMode) {
            if (values[i] != 0) return Move.BLOCKED
            begin(); set(i, 0, notes[i] xor (1 shl d)); commit()
            changed()
            return Move.NOTE
        }
        if (values[i] == d) return Move.NONE
        begin()
        set(i, d, 0)
        return if (d == solution[i]) {
            clearPeerNotes(i, d)
            commit()
            if (checkWin()) Move.WIN.also { changed() } else Move.CORRECT.also { changed() }
        } else {
            commit()
            errors++
            if (errors >= Sudoku.MAX_ERRORS) lost = true
            changed()
            if (lost) Move.LOSE else Move.WRONG
        }
    }

    fun erase(): Move {
        if (finished || lost) return Move.NONE
        val i = selected
        if (i < 0) return Move.NONE
        if (locked(i)) return Move.BLOCKED
        if (values[i] == 0 && notes[i] == 0) return Move.NONE
        begin(); set(i, 0, 0); commit()
        changed()
        return Move.NOTE
    }

    /** Revela a célula selecionada (ou uma livre qualquer). Retorna a célula ou -1. */
    fun hint(): Int {
        if (finished || lost) return -1
        var i = selected
        if (i < 0 || locked(i)) {
            val free = (0 until cells).filter { !locked(it) }
            if (free.isEmpty()) return -1
            // escolhe a livre com menos candidatos: a dica mais útil
            i = free.minBy { c -> n - shape.peers[c].map { values[it] }.filter { it != 0 }.toSet().size }
        }
        val d = solution[i]
        begin(); set(i, d, 0); clearPeerNotes(i, d); commit()
        hints++
        selected = i
        checkWin()
        changed()
        return i
    }

    fun undo(): Boolean {
        if (finished || lost) return false
        val mv = history.removeLastOrNull() ?: return false
        for (c in mv) { values[c[0]] = c[1]; notes[c[0]] = c[2] }
        selected = mv.first()[0]
        changed()
        return true
    }

    fun toggleNotes() { notesMode = !notesMode; changed() }

    /** Unidades (linha/coluna/bloco) da célula i que ficaram completas e corretas. */
    fun completedUnits(i: Int): List<IntArray> = shape.units.filter { u ->
        i in u && u.all { values[it] == solution[it] }
    }

    private fun checkWin(): Boolean {
        for (k in 0 until cells) if (values[k] != solution[k]) return false
        finished = true
        selected = -1
        return true
    }

    fun score() = track.score(level, timeSec, errors, hints)
    fun stars() = Sudoku.stars(errors, hints)

    fun toJson(): JSONObject = JSONObject().apply {
        put("track", track.id); put("level", level); put("index", index)
        put("givens", givens.toJson()); put("solution", solution.toJson())
        put("values", values.toJson()); put("notes", notes.toJson())
        put("errors", errors); put("hints", hints); put("time", timeSec)
        put("notesMode", notesMode)
    }

    companion object {
        fun fromJson(o: JSONObject): Game? = try {
            val g = Game(
                Track.fromId(o.optString("track")), o.getInt("level"), o.getInt("index"),
                o.getJSONArray("givens").toIntArray(), o.getJSONArray("solution").toIntArray(),
            )
            val v = o.getJSONArray("values").toIntArray()
            val n = o.getJSONArray("notes").toIntArray()
            val c = g.cells
            require(g.givens.size == c && g.solution.size == c && v.size == c && n.size == c)
            v.copyInto(g.values); n.copyInto(g.notes)
            g.errors = o.optInt("errors"); g.hints = o.optInt("hints")
            g.timeSec = o.optInt("time"); g.notesMode = o.optBoolean("notesMode")
            if (g.errors >= Sudoku.MAX_ERRORS) null else g
        } catch (e: Exception) { null }
    }
}

fun IntArray.toJson() = JSONArray().also { a -> forEach { a.put(it) } }
fun JSONArray.toIntArray() = IntArray(length()) { getInt(it) }
