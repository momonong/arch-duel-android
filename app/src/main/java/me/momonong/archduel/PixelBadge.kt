package me.momonong.archduel

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size

private val sprites = mapOf(
    "monster" to listOf("..1......1..",".2112..2112.","..22222222..",".2232222322.","222332233222","222222222222",".2211111122.","..22222222..",".222....222.","11........11"),
    "subdued" to listOf("............","............","..1......1..",".221....122.",".2222222222.","222112211222","222222222222",".2211111122.","..22222222..",".11......11."),
    "quest" to listOf(".........111","........121.",".......121..","......121...",".....121....","..1.121.....","..1111......","...113......","..21..3.....",".21........."),
    "raid" to listOf(".......333..","....3333333.","..3322222333",".32222222223",".22222222222",".11111111111",".32223132223",".32223132223",".32222222223","..333333333."),
    "module" to listOf("..1.1.1.1...",".2222222222.","122333333221",".223....322.","1223.22.3221",".223.22.322.","1223....3221",".2233333322.","122222222221","..1.1.1.1...")
)
@Composable
internal fun PixelBadge(kind: String, modifier: Modifier = Modifier) {
    val rows = sprites.getValue(kind)
    val main = when (kind) { "monster" -> Coral; "raid" -> Amber; else -> Mint }
    Canvas(modifier) {
        val unit = kotlin.math.floor(minOf(size.width / rows.first().length, size.height / rows.size)).coerceAtLeast(1f)
        val ox = (size.width - unit * rows.first().length) / 2
        val oy = (size.height - unit * rows.size) / 2
        rows.forEachIndexed { y, row -> row.forEachIndexed { x, c ->
            if (c != '.') drawRect(when (c) { '1' -> Muted; '2' -> main; else -> Paper },
                Offset(ox + x * unit, oy + y * unit), Size(unit, unit))
        } }
    }
}
