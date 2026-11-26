package br.com.sudokuniveis

import br.com.sudokuniveis.core.Game
import br.com.sudokuniveis.core.Move
import br.com.sudokuniveis.core.Sudoku
import br.com.sudokuniveis.core.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Verifica os 1000 jogos (100 níveis × 10): gera, valida e joga cada um até vencer. */
class AllGamesTest {

    /** Os 1000 jogos clássicos têm que ser exatamente os mesmos de antes do motor genérico. */
    @Test fun classicGamesUnchangedByGenericEngine() {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        for (l in 1..100) for (g in 1..10) {
            val p = Sudoku.generate(l, g)
            md.update(p.givens.joinToString("").toByteArray()); md.update(p.solution.joinToString("").toByteArray())
        }
        val hex = md.digest().joinToString("") { "%02x".format(it) }
        assertEquals("8fcc3e7becb50c8bfbd51949544d7a8b97fc25783b4ea62760bbcd795ca6ac6f", hex)
    }

    /** Modo Crescente: 40 níveis × 10 jogos (4×4, 6×6, 8×8, 9×9). */
    @Test fun all400GrowingGamesAreValidUniqueAndWinnable() {
        val t = Track.GROWING
        val seen = HashSet<String>()
        val report = StringBuilder()
        var slowest = 0L; var slowestAt = ""
        for (level in 1..t.levels) {
            val shape = t.shape(level)
            val clues = IntArray(10)
            for (game in 1..10) {
                val t0 = System.nanoTime()
                val pz = t.generate(level, game)
                val ms = (System.nanoTime() - t0) / 1_000_000
                if (ms > slowest) { slowest = ms; slowestAt = "N$level J$game" }
                val tag = "crescente nível $level (${shape.label}) jogo $game"
                assertEquals(tag, shape.cells, pz.givens.size)
                assertTrue(tag, shape.units.all { u -> u.map { pz.solution[it] }.toSet() == (1..shape.n).toSet() })
                for (i in 0 until shape.cells) if (pz.givens[i] != 0) assertEquals(tag, pz.solution[i], pz.givens[i])
                assertEquals(tag, 1, shape.solve(pz.givens, 2).count)
                assertTrue("$tag: ${pz.clues} pistas", pz.clues <= t.clues(level) + 3)
                assertTrue("$tag repetido", seen.add("${shape.n}:" + pz.givens.joinToString("")))
                // joga até vencer
                val g = Game(t, level, game, pz.givens, pz.solution)
                var last = Move.NONE
                for (i in 0 until shape.cells) if (pz.givens[i] == 0) { g.select(i); last = g.place(pz.solution[i]) }
                assertEquals(tag, Move.WIN, last)
                clues[game - 1] = pz.clues
            }
            report.append("crescente nível $level ${shape.label}: pistas ${clues.min()}..${clues.max()} (alvo ${t.clues(level)})\n")
        }
        assertEquals(400, seen.size)
        println(report)
        println("400 jogos do Crescente OK. Mais lento: $slowestAt em ${slowest}ms")
        assertTrue(slowest < 3000)
    }

    @Test fun all1000GamesGenerateAreUniqueAndWinnable() {
        val seen = HashSet<String>()
        var slowest = 0L; var slowestAt = ""
        val report = StringBuilder()
        for (level in 1..Sudoku.LEVELS) {
            val clues = IntArray(Sudoku.GAMES_PER_LEVEL)
            for (game in 1..Sudoku.GAMES_PER_LEVEL) {
                val t0 = System.nanoTime()
                val pz = Sudoku.generate(level, game)
                val ms = (System.nanoTime() - t0) / 1_000_000
                if (ms > slowest) { slowest = ms; slowestAt = "N$level J$game" }
                val tag = "nível $level jogo $game"

                // solução completa e válida
                assertTrue(tag, Sudoku.UNITS.all { u -> u.map { pz.solution[it] }.toSet() == (1..9).toSet() })
                // pistas batem com a solução
                for (i in 0 until 81) if (pz.givens[i] != 0) assertEquals(tag, pz.solution[i], pz.givens[i])
                // solução única
                assertEquals(tag, 1, Sudoku.solve(pz.givens, 2).count)
                // dificuldade perto do alvo do nível
                assertTrue("$tag: ${pz.clues} pistas", pz.clues <= Sudoku.cluesFor(level) + 4 && pz.clues >= 17)
                // nenhum tabuleiro repetido entre os 1000
                assertTrue("$tag repetido", seen.add(pz.givens.joinToString("")))

                // joga o tabuleiro até o fim pela lógica do jogo
                val g = Game(Track.CLASSIC, level, game, pz.givens, pz.solution)
                var last = Move.NONE
                for (i in 0 until 81) if (pz.givens[i] == 0) { g.select(i); last = g.place(pz.solution[i]) }
                assertEquals(tag, Move.WIN, last)
                assertTrue(tag, g.finished)
                clues[game - 1] = pz.clues
            }
            if (level == 1 || level % 10 == 0) report.append("nível $level: pistas ${clues.min()}..${clues.max()} (alvo ${Sudoku.cluesFor(level)})\n")
        }
        assertEquals(1000, seen.size)
        println(report)
        println("1000 jogos OK. Mais lento: $slowestAt em ${slowest}ms")
        assertTrue("geração lenta demais: $slowest ms", slowest < 3000)
    }
}
