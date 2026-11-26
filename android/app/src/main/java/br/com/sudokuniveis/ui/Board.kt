package br.com.sudokuniveis.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import br.com.sudokuniveis.core.Game
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Desenha o tabuleiro N×N (4, 6, 8 ou 9). [version] só existe para forçar redesenho.
 * Linhas finas entre células e grossas entre blocos, alinhadas ao pixel para ficarem nítidas.
 * [flash] são células de linha/coluna/bloco recém-completadas, com intensidade [flashAmount].
 */
@Composable
fun SudokuBoard(
    game: Game,
    version: Int,
    paused: Boolean,
    flash: Set<Int>,
    flashAmount: Float,
    onTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalBoard.current
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val bigNormal = remember { TextStyle(fontWeight = FontWeight.Medium) }
    val bigBold = remember { TextStyle(fontWeight = FontWeight.Bold) }
    val small = remember { TextStyle(fontWeight = FontWeight.SemiBold) }
    val shape = game.shape
    val n = shape.n

    Canvas(
        modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .pointerInput(game) {
                detectTapGestures { o ->
                    val cell = size.width / n.toFloat()
                    val col = (o.x / cell).toInt().coerceIn(0, n - 1)
                    val row = (o.y / cell).toInt().coerceIn(0, n - 1)
                    onTap(row * n + col)
                }
            },
    ) {
        if (version < 0) return@Canvas // lê a versão: redesenha a cada mudança
        val w = size.width
        val thick = 3.dp.toPx().roundToInt().coerceAtLeast(2).toFloat()
        val thin = 1.dp.toPx().roundToInt().coerceAtLeast(1).toFloat()
        val radius = 10.dp.toPx()
        // Linhas em posições inteiras de pixel = traços nítidos, sem borrão de antialias
        fun line(k: Int) = floor(k * w / n)

        val sel = game.selected
        val vSel = if (sel >= 0) game.values[sel] else 0

        drawRoundRect(c.cell, cornerRadius = CornerRadius(radius))

        // Fundo de cada célula
        for (i in 0 until shape.cells) {
            val r = shape.row[i]; val col = shape.col[i]
            var bg: Color? = null
            if (!paused && sel >= 0) {
                val peer = r == shape.row[sel] || col == shape.col[sel] || shape.box[i] == shape.box[sel]
                if (peer) bg = c.peer
                if (vSel != 0 && game.values[i] == vSel) bg = c.same
                if (i == sel) bg = c.selected
            }
            if (!paused && game.isWrong(i)) bg = if (i == sel) lerp(c.errorBg, c.selected, .45f) else c.errorBg
            if (i in flash && flashAmount > 0f) bg = lerp(bg ?: c.cell, c.flash, flashAmount)
            if (bg != null) {
                val x0 = line(col); val y0 = line(r)
                drawRect(bg, Offset(x0, y0), Size(line(col + 1) - x0, line(r + 1) - y0))
            }
        }

        if (!paused) {
            val cell = w / n
            val bigSize = (cell * 0.58f).toSp()
            // anotações: grade bc × br dentro da célula (3×3 no 9×9, 3×2 no 6×6...)
            val nCols = shape.bc; val nRows = shape.br
            val subW = cell / nCols; val subH = cell / nRows
            val noteSize = (minOf(subW, subH) * 0.72f).toSp()
            for (i in 0 until shape.cells) {
                val r = shape.row[i]; val col = shape.col[i]
                val v = game.values[i]
                val cx = col * cell + cell / 2; val cy = r * cell + cell / 2
                if (v != 0) {
                    val color = when {
                        game.isWrong(i) -> c.error
                        game.isGiven(i) -> c.given
                        else -> c.user
                    }
                    val st = (if (game.isGiven(i)) bigBold else bigNormal).copy(fontSize = bigSize)
                    val lay = measurer.measure(v.toString(), st)
                    drawText(lay, color, Offset(cx - lay.size.width / 2f, cy - lay.size.height / 2f))
                } else if (game.notes[i] != 0) {
                    val m = game.notes[i]
                    for (d in 1..n) {
                        if (m and (1 shl d) == 0) continue
                        val nx = col * cell + ((d - 1) % nCols) * subW + subW / 2
                        val ny = r * cell + ((d - 1) / nCols) * subH + subH / 2
                        val hl = d == vSel
                        if (hl) drawCircle(c.user, minOf(subW, subH) * 0.42f, Offset(nx, ny))
                        val lay = measurer.measure(d.toString(), small.copy(fontSize = noteSize))
                        drawText(lay, if (hl) c.cell else c.note, Offset(nx - lay.size.width / 2f, ny - lay.size.height / 2f))
                    }
                }
            }
        }

        // Linhas finas (entre células)
        for (k in 1 until n) {
            val p = line(k)
            if (k % shape.bc != 0) drawRect(c.thinLine, Offset(p - thin / 2, 0f), Size(thin, w))
            if (k % shape.br != 0) drawRect(c.thinLine, Offset(0f, p - thin / 2), Size(w, thin))
        }
        // Linhas grossas (entre blocos): verticais a cada bc colunas, horizontais a cada br linhas
        for (k in 1 until n) {
            val p = line(k)
            if (k % shape.bc == 0) drawRect(c.thickLine, Offset(p - thick / 2, 0f), Size(thick, w))
            if (k % shape.br == 0) drawRect(c.thickLine, Offset(0f, p - thick / 2), Size(w, thick))
        }
        // Borda externa
        drawRoundRect(
            c.thickLine,
            topLeft = Offset(thick / 2, thick / 2),
            size = Size(w - thick, w - thick),
            cornerRadius = CornerRadius(radius - thick / 2),
            style = Stroke(thick),
        )
    }
}
