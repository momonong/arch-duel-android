package me.momonong.archduel

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.momonong.archduel.engine.Expedition

/** Display the expedition's actual six stops in travel order on the trade road. */
@Composable
internal fun SupplyRoute(position: Int) {
    val stops = Expedition.Tile.values()
    Column(Modifier.fillMaxWidth().background(Color(0xFFE6D5AC), MaterialTheme.shapes.medium).padding(8.dp)) {
        Canvas(Modifier.fillMaxWidth().height(135.dp)) {
            withTransform({ scale(size.width / 160f, size.height / 66f, Offset.Zero) }) {
                fun block(x: Int, y: Int, w: Int, h: Int, c: Long) =
                    drawRect(Color(c), Offset(x.toFloat(),y.toFloat()), Size(w.toFloat(),h.toFloat()))
                fun hill(y: Float, height: Float, color: Long) {
                    val p = Path().apply {
                        moveTo(0f,66f); lineTo(0f,y)
                        for (i in 0..15) {
                            val top = y - ((i * 7 + i / 2) % 9) * height / 8
                            lineTo(i*11f,top);lineTo(i*11f+11f,top)
                        }
                        lineTo(160f,66f);close()
                    }
                    drawPath(p, Color(color))
                }
                block(0,0,160,66,0xFFB3E0D0);block(119,5,10,10,0xFFFFD873)
                hill(30f,16f,0xFF97BB9A);hill(39f,12f,0xFF779F78)
                for (i in 0..13) {
                    val x = i*13+2;val y = 20+((i*7)%11)
                    block(x,y,3,9,0xFF30685B);block(x-2,y+3,7,4,0xFF47876A)
                }
                block(0,45,160,21,0xFF83AB8B)
                val ys = listOf(54,46,41,43,39,34)
                val xs = listOf(10,38,66,92,120,147)
                for (i in 1..5) {
                    val a=Offset(xs[i-1].toFloat(),ys[i-1].toFloat()); val b=Offset(xs[i].toFloat(),ys[i].toFloat())
                    drawLine(Color(0xFFA68055),a,b,6f);drawLine(Color(0xFFF5D493),a,b,3f)
                }
                for (i in xs.indices) {
                    val x=xs[i]; val y=ys[i]
                    block(x-4,y-1,9,3,0xFF46594B);block(x-1,y-10,2,10,0xFF503C39)
                    block(x+1,y-10,6,4,if (i<=position) 0xFFBA5148 else 0xFFE9D6AA)
                    if (i==position) { block(x-3,y-18,7,3,0xFFFFD657); block(x-1,y-15,3,2,0xFFFFD657) }
                }
            }
        }
        stops.toList().chunked(3).forEachIndexed { r, group ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                group.forEachIndexed { j, tile ->
                    val index = r*3+j
                    Row(Modifier.weight(1f).heightIn(min=30.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (index == position) "◆" else index.toString(), color=if(index==position) Coral else Muted,
                            style=MaterialTheme.typography.labelMedium, fontWeight=FontWeight.Bold)
                        Text(tile.title, Modifier.padding(start=3.dp), color=Paper, style=MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
