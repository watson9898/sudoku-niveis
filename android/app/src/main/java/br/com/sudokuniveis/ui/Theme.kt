package br.com.sudokuniveis.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Cores do tabuleiro. Linhas grossas com contraste alto para os blocos 3x3 ficarem nítidos. */
@Immutable
data class BoardColors(
    val cell: Color,
    val thinLine: Color,
    val thickLine: Color,
    val given: Color,
    val user: Color,
    val peer: Color,
    val same: Color,
    val selected: Color,
    val error: Color,
    val errorBg: Color,
    val note: Color,
    val flash: Color,
)

private val LightBoard = BoardColors(
    cell = Color(0xFFFFFFFF),
    thinLine = Color(0xFFB4BBC9),
    thickLine = Color(0xFF1B2131),
    given = Color(0xFF12151D),
    user = Color(0xFF1656D6),
    peer = Color(0xFFE6ECF8),
    same = Color(0xFFC6D8FA),
    selected = Color(0xFF93B8FF),
    error = Color(0xFFD32F2F),
    errorBg = Color(0xFFFCE1E1),
    note = Color(0xFF5A6275),
    flash = Color(0xFFB9F0C8),
)

private val DarkBoard = BoardColors(
    cell = Color(0xFF181B24),
    thinLine = Color(0xFF3D4458),
    thickLine = Color(0xFFD5DBEA),
    given = Color(0xFFF1F3F8),
    user = Color(0xFF7DB2FF),
    peer = Color(0xFF232A3C),
    same = Color(0xFF2C416D),
    selected = Color(0xFF2E5BB3),
    error = Color(0xFFFF6B6B),
    errorBg = Color(0xFF4A2228),
    note = Color(0xFFAAB2C5),
    flash = Color(0xFF1F5A35),
)

val LocalBoard = staticCompositionLocalOf { LightBoard }

private val LightScheme = lightColorScheme(
    primary = Color(0xFF1F4FD1),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE5FF),
    onPrimaryContainer = Color(0xFF0B1F5C),
    secondary = Color(0xFF5B6478),
    tertiary = Color(0xFFE08A00),
    background = Color(0xFFF4F6FB),
    onBackground = Color(0xFF12151D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF12151D),
    surfaceVariant = Color(0xFFE9EDF5),
    onSurfaceVariant = Color(0xFF4D5568),
    outline = Color(0xFFB4BBC9),
    error = Color(0xFFD32F2F),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF8DB0FF),
    onPrimary = Color(0xFF0B1F5C),
    primaryContainer = Color(0xFF243B7A),
    onPrimaryContainer = Color(0xFFDCE5FF),
    secondary = Color(0xFFAAB2C5),
    tertiary = Color(0xFFFFB84D),
    background = Color(0xFF0F121A),
    onBackground = Color(0xFFF1F3F8),
    surface = Color(0xFF181B24),
    onSurface = Color(0xFFF1F3F8),
    surfaceVariant = Color(0xFF232838),
    onSurfaceVariant = Color(0xFFB7BFD2),
    outline = Color(0xFF3D4458),
    error = Color(0xFFFF6B6B),
)

@Composable
fun SudokuTheme(dark: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalBoard provides if (dark) DarkBoard else LightBoard) {
        MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, content = content)
    }
}
