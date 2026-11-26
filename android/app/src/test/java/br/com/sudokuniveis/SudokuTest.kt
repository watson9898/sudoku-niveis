package br.com.sudokuniveis

import br.com.sudokuniveis.core.Game
import br.com.sudokuniveis.core.Move
import br.com.sudokuniveis.core.Profile
import br.com.sudokuniveis.core.Result
import br.com.sudokuniveis.core.Sudoku
import br.com.sudokuniveis.core.Track
import br.com.sudokuniveis.core.User
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SudokuTest {

    private fun validSolution(s: IntArray) = Sudoku.UNITS.all { u -> u.map { s[it] }.toSet() == (1..9).toSet() }

    @Test fun cluesGoFrom45To23() {
        assertEquals(45, Sudoku.cluesFor(1))
        assertEquals(23, Sudoku.cluesFor(100))
        for (l in 2..100) assertTrue(Sudoku.cluesFor(l) <= Sudoku.cluesFor(l - 1))
    }

    @Test fun generatedPuzzlesAreUniqueValidAndDeterministic() {
        for (level in listOf(1, 25, 50, 75, 100)) {
            val t0 = System.currentTimeMillis()
            val a = Sudoku.generate(level, 3)
            val ms = System.currentTimeMillis() - t0
            val b = Sudoku.generate(level, 3)
            assertArrayEquals(a.givens, b.givens)
            assertTrue(validSolution(a.solution))
            assertEquals(1, Sudoku.solve(a.givens, 2).count)
            for (i in 0 until 81) if (a.givens[i] != 0) assertEquals(a.solution[i], a.givens[i])
            assertTrue("nível $level com ${a.clues} pistas (alvo ${Sudoku.cluesFor(level)})", a.clues <= Sudoku.cluesFor(level) + 3)
            println("nível $level: ${a.clues} pistas em ${ms}ms")
        }
    }

    @Test fun differentGamesAreDifferent() {
        val set = (1..10).map { Sudoku.generate(7, it).givens.joinToString("") }.toSet()
        assertEquals(10, set.size)
    }

    @Test fun gameFlowWinsAndCountsErrors() {
        val pz = Sudoku.generate(1, 1)
        val g = Game(Track.CLASSIC, 1, 1, pz.givens, pz.solution)
        val empty = (0 until 81).filter { pz.givens[it] == 0 }
        g.select(empty[0])
        val wrong = (1..9).first { it != pz.solution[empty[0]] }
        assertEquals(Move.WRONG, g.place(wrong))
        assertEquals(1, g.errors)
        assertTrue(g.undo())
        var last = Move.NONE
        for (i in empty) { g.select(i); last = g.place(pz.solution[i]) }
        assertEquals(Move.WIN, last)
        assertTrue(g.finished)
        assertEquals(2, g.stars()) // 1 erro
    }

    @Test fun threeErrorsLose() {
        val pz = Sudoku.generate(1, 2)
        val g = Game(Track.CLASSIC, 1, 2, pz.givens, pz.solution)
        val i = (0 until 81).first { pz.givens[it] == 0 }
        val wrongs = (1..9).filter { it != pz.solution[i] }
        g.select(i)
        g.place(wrongs[0]); g.place(wrongs[1])
        assertEquals(Move.LOSE, g.place(wrongs[2]))
        assertTrue(g.lost)
    }

    @Test fun levelUnlocksOnlyAfterAllTen() {
        val p = Profile(User("x", "Teste", "", 0))
        assertTrue(p.isUnlocked(1))
        assertFalse(p.isUnlocked(2))
        for (g in 1..9) p.record(Result(1, g, 600, 3, 100, 0, 0, System.currentTimeMillis(), true))
        assertFalse(p.isUnlocked(2))
        p.record(Result(1, 10, 0, 0, 100, 3, 0, System.currentTimeMillis(), false)) // derrota não conta
        assertFalse(p.isUnlocked(2))
        p.record(Result(1, 10, 600, 3, 100, 0, 0, System.currentTimeMillis(), true))
        assertTrue(p.isUnlocked(2))
        assertFalse(p.isUnlocked(3))
        assertEquals(2, p.highestUnlocked())
        assertEquals(2 to 1, p.nextGame())
    }

    @Test fun scoreRewardsCleanFastGames() {
        assertTrue(Sudoku.score(1, 60, 0, 0) > Sudoku.score(1, 60, 1, 0))
        assertTrue(Sudoku.score(1, 60, 0, 0) > Sudoku.score(1, 60, 0, 1))
        assertTrue(Sudoku.score(50, 60, 0, 0) > Sudoku.score(1, 60, 0, 0))
        assertTrue(Sudoku.score(1, 100000, 2, 9) >= 50)
    }
}
