package me.momonong.archduel

import androidx.core.graphics.createBitmap
import android.graphics.Bitmap
import android.graphics.Canvas as BitmapCanvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

internal enum class WorldRegion(val label: String, val district: String) {
    CAMP("AI", "森林營地"), MARKET("投資", "港口市集"), RUINS("DSA", "演算法試煉塔")
}

internal data class AtlasStop(val id: String, val marker: String, val title: String, val playable: Boolean)

private val worldPicture by lazy { paintWorld() }
private val districtPictures by lazy {
    mapOf(
        WorldRegion.CAMP to Bitmap.createBitmap(worldPicture, 0, 61, 110, 82).asImageBitmap(),
        WorldRegion.MARKET to Bitmap.createBitmap(worldPicture, 106, 60, 115, 82).asImageBitmap(),
        WorldRegion.RUINS to Bitmap.createBitmap(worldPicture, 215, 57, 105, 82).asImageBitmap(),
    )
}

@Composable
internal fun WorldPanorama(modifier: Modifier = Modifier) {
    Image(BitmapPainter(worldPicture.asImageBitmap(), filterQuality = FilterQuality.None), null,
        modifier, contentScale = ContentScale.Crop)
}

@Composable
internal fun WorldDistrictArt(region: WorldRegion, modifier: Modifier = Modifier) {
    Image(BitmapPainter(districtPictures.getValue(region), filterQuality = FilterQuality.None), null,
        modifier, contentScale = ContentScale.Crop)
}

@Composable
internal fun WorldRegionSelector(active: WorldRegion, select: (WorldRegion) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (region in WorldRegion.entries) {
            val activeSign = region == active
            val tone = if (region == WorldRegion.MARKET) Amber else Mint
            Surface(shape = CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp),
                color = if (activeSign) tone else Panel, border = BorderStroke(1.dp, if (activeSign) tone else Line),
                modifier = Modifier.weight(1f)) {
                Box(Modifier.heightIn(min = 48.dp)
                    .selectable(activeSign, role = Role.Tab) { select(region) }
                    .semantics { contentDescription = region.label + "・" + region.district }.padding(horizontal = 4.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center) {
                    Text(region.label, textAlign = TextAlign.Center, color = if (activeSign) Panel else Paper,
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
internal fun AtlasTrail(stops: List<AtlasStop>, selected: String, accent: Color, onSelect: (String) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = when {
            maxWidth >= 288.dp -> 4
            maxWidth >= 204.dp -> 3
            else -> 2
        }
        val rows = stops.chunked(columns)
        Surface(color = PanelRaised, shape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp)) {
            Box(Modifier.fillMaxWidth()) {
                Canvas(Modifier.matchParentSize()) {
                    // Route rails connect real selectable stop cards, including surveyed areas under planning.
                    val xStart = size.width / (2 * columns)
                    val xEnd = size.width - xStart
                    val stroke = 3.dp.toPx()
                    for (row in rows.indices) {
                        val center = (row + .5f) * size.height / rows.size
                        drawLine(accent.copy(alpha = .40f), Offset(xStart, center), Offset(xEnd, center), stroke)
                        if (row < rows.lastIndex) {
                            val outer = if (row % 2 == 0) xEnd else xStart
                            drawLine(accent.copy(alpha = .40f), Offset(outer, center),
                                Offset(outer, center + size.height / rows.size), stroke)
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().selectableGroup().padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (row in rows) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (stop in row) {
                                AtlasNode(stop, selected == stop.id, accent, Modifier.weight(1f)) { onSelect(stop.id) }
                            }
                            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AtlasNode(stop: AtlasStop, active: Boolean, accent: Color, modifier: Modifier, select: () -> Unit) {
    val stageState = if (stop.playable) "可遊玩" else "規劃中"
    Surface(color = if (active) accent else Panel, shape = CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp),
        border = BorderStroke(1.dp, if (active || stop.playable) accent else Line), modifier = modifier) {
        Column(Modifier.heightIn(min = 56.dp).selectable(active, role = Role.Tab, onClick = select)
            .semantics { contentDescription = stop.title; stateDescription = stageState }
            .padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Text(stop.marker, color = if (active) Panel else Paper, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
            Text(stageState, color = if (active) Panel else Muted,
                style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
        }
    }
}

/** Original, low-resolution sprite composition for the chapter world. Every coordinate is an art pixel. */
private fun paintWorld(): Bitmap = PixelLandscape(320, 156).apply {
    rect(0, 0, 320, 156, 0xFFFFE6AD)
    rect(0, 26, 320, 52, 0xFFFFDFAB)
    rect(0, 53, 320, 33, 0xFFFFD49B)
    blockSun(249, 26)
    clouds(24, 24)
    clouds(117, 13)
    clouds(208, 41)
    clouds(282, 17)
    polygon(0xFFCBD1A5, 0, 75, 0, 65, 28, 53, 51, 33, 77, 55, 95, 48, 113, 59,
        134, 42, 151, 55, 169, 45, 191, 66, 207, 53, 228, 58, 251, 43, 281, 61, 299, 51, 320, 59, 320, 91, 0, 91)
    polygon(0xFFA6B88F, 0, 82, 0, 73, 35, 62, 59, 50, 88, 65, 117, 58, 145, 79,
        164, 68, 192, 72, 220, 62, 246, 79, 264, 68, 299, 72, 319, 61, 319, 99, 0, 99)
    polygon(0xFF78B7A9, 0, 88, 320, 79, 320, 156, 0, 156)
    for (y in 89..153 step 7) {
        for (x in 36 + y % 9..310 step 17) {
            rect(x + (x * y) % 5, y, 4 + (x + y) % 8, 1, if ((x + y) % 3 == 0) 0xFFA6D0B1 else 0xFF589F9B)
        }
    }
    polygon(0xFFB69464, 0, 78, 33, 69, 73, 70, 91, 77, 105, 87, 105, 91, 122, 104,
        129, 118, 118, 130, 105, 137, 93, 155, 0, 155)
    polygon(0xFF7D9E65, 0, 75, 36, 66, 72, 67, 91, 75, 102, 86, 99, 92, 111, 103,
        119, 115, 112, 125, 98, 132, 91, 147, 0, 155)
    polygon(0xFFA5B970, 0, 104, 34, 81, 68, 83, 79, 96, 97, 106, 106, 116,
        85, 125, 76, 146, 0, 152)
    polygon(0xFFDAC089, 9, 145, 27, 132, 44, 128, 70, 104, 96, 100, 107, 103,
        112, 113, 103, 116, 96, 110, 77, 114, 46, 141, 32, 143, 20, 156, 0, 156)
    for ((x, y) in listOf(8 to 84, 28 to 77, 48 to 78, 68 to 75, 91 to 84, 12 to 111, 28 to 103, 79 to 96, 11 to 128)) {
        pine(x, y, if (x % 2 == 0) 3 else 2)
    }
    tent(42, 100, 0xFFC96946)
    tent(66, 107, 0xFFD28748)
    rect(61, 119, 6, 2, 0xFF966344)
    rect(62, 115, 3, 4, 0xFFFAD57C)
    rect(63, 114, 2, 4, 0xFFE3844B)
    flag(85, 105, 0xFF366D60)

    polygon(0xFFD5AB77, 101, 89, 132, 70, 162, 64, 185, 67, 208, 75, 223, 88,
        222, 111, 212, 117, 177, 110, 155, 116, 128, 106, 112, 108)
    polygon(0xFFE6C68E, 108, 88, 135, 72, 161, 68, 186, 70, 204, 79, 216, 90,
        218, 101, 204, 107, 175, 102, 153, 110, 128, 101, 112, 104)
    stall(132, 87, 0xFFBD5E45)
    stall(157, 80, 0xFF4C8874)
    stall(183, 86, 0xFFC98442)
    rect(147, 102, 66, 6, 0xFFC99359)
    rect(154, 108, 5, 22, 0xFF9E754F)
    rect(160, 106, 5, 19, 0xFFBD8857)
    rect(187, 106, 30, 5, 0xFFBA9065)
    rect(211, 108, 5, 7, 0xFF795C4E)
    boat(174, 129, 0xFFCF704A)
    boat(122, 143, 0xFF4D7E71)
    flag(205, 93, 0xFFC17644)

    polygon(0xFFB98566, 218, 110, 227, 87, 246, 76, 272, 78, 292, 63, 320, 60,
        320, 156, 222, 156, 225, 143, 215, 132)
    polygon(0xFFD2A174, 229, 106, 231, 90, 246, 85, 268, 85, 292, 70, 320, 67,
        320, 142, 263, 137, 249, 145, 224, 143, 224, 128)
    polygon(0xFFEDC790, 242, 118, 259, 105, 285, 100, 312, 91, 320, 89,
        320, 107, 298, 110, 292, 127, 266, 135, 251, 151, 230, 153)
    ruins(261, 91)
    ruins(301, 80)
    flag(258, 121, 0xFFA55849)
    rect(233, 122, 11, 4, 0xFFB78563)
    rect(234, 119, 8, 4, 0xFFE3BE92)
    rect(303, 133, 9, 4, 0xFF9D7858)
    rect(304, 130, 7, 3, 0xFFDBB483)
    for (x in 7..316 step 7) {
        val y = 142 + x * 11 % 13
        val tone = if (x < 98) 0xFF628859 else if (x < 222) 0xFFA4CEB7 else 0xFFB68362
        rect(x, y, 2 + x % 4, 1, tone)
    }
}.bitmap

private class PixelLandscape(width: Int, height: Int) {
    val bitmap: Bitmap = createBitmap(width, height, Bitmap.Config.ARGB_8888)
    private val canvas = BitmapCanvas(bitmap)
    private val paint = Paint().apply { isAntiAlias = false }

    fun rect(x: Int, y: Int, width: Int, height: Int, color: Long) {
        paint.color = color.toInt()
        canvas.drawRect(x.toFloat(), y.toFloat(), (x + width).toFloat(), (y + height).toFloat(), paint)
    }

    fun polygon(color: Long, vararg corners: Int) {
        val path = Path()
        path.moveTo(corners[0].toFloat(), corners[1].toFloat())
        for (index in 2 until corners.size step 2) path.lineTo(corners[index].toFloat(), corners[index + 1].toFloat())
        path.close()
        paint.color = color.toInt()
        canvas.drawPath(path, paint)
    }

    fun blockSun(x: Int, y: Int) {
        rect(x - 9, y - 11, 19, 22, 0xFFFFF1CA)
        rect(x - 12, y - 7, 25, 14, 0xFFFFF1CA)
    }

    fun clouds(x: Int, y: Int) {
        rect(x, y + 7, 28, 4, 0xFFF4CA9F)
        rect(x - 4, y + 4, 32, 5, 0xFFFFF2D1)
        rect(x + 4, y + 2, 17, 4, 0xFFFFF5DA)
        rect(x + 9, y, 7, 4, 0xFFFFF5DA)
    }

    fun pine(x: Int, y: Int, scale: Int) {
        rect(x - scale / 2, y, scale, scale * 4, 0xFF83664F)
        rect(x - 2 * scale, y - scale, 5 * scale, 2 * scale, 0xFF476F54)
        rect(x - scale, y - 3 * scale, 3 * scale, 3 * scale, 0xFF558461)
        rect(x, y - 4 * scale, scale, 2 * scale, 0xFF65966B)
        rect(x - scale, y - scale, 2 * scale, scale, 0xFF789D69)
    }

    fun tent(x: Int, y: Int, canvasColor: Long) {
        polygon(0xFF9D7358, x - 2, y + 13, x + 27, y + 13, x + 24, y + 17, x, y + 17)
        polygon(canvasColor, x, y + 12, x + 8, y, x + 20, y, x + 26, y + 12)
        polygon(0xFFF3CE8C, x, y + 12, x + 8, y, x + 16, y + 12)
        polygon(0xFF6B5F50, x + 5, y + 12, x + 8, y + 5, x + 12, y + 12)
        rect(x + 8, y, 13, 1, 0xFFFFDFAC)
    }

    fun stall(x: Int, y: Int, roof: Long) {
        rect(x + 1, y + 6, 16, 11, 0xFF9D7255)
        rect(x + 3, y + 9, 12, 6, 0xFFEEDCB1)
        rect(x + 3, y + 12, 12, 3, 0xFFC09B6D)
        polygon(roof, x - 2, y + 7, x + 2, y + 1, x + 16, y + 1, x + 21, y + 7)
        rect(x - 2, y + 6, 23, 2, roof)
        for (i in 0..2) rect(x + 2 + i * 6, y + 5, 2, 3, 0xFFF0D394)
    }

    fun boat(x: Int, y: Int, sail: Long) {
        rect(x - 4, y + 3, 23, 2, 0xFFA4D3BB)
        polygon(0xFF856249, x - 3, y, x + 18, y, x + 14, y + 4, x + 2, y + 4)
        rect(x + 5, y - 15, 2, 15, 0xFF856249)
        polygon(sail, x + 7, y - 15, x + 16, y - 3, x + 7, y - 3)
        polygon(0xFFFFE6AE, x + 4, y - 9, x + 4, y - 3, x - 1, y - 3)
    }

    fun ruins(x: Int, y: Int) {
        rect(x - 4, y + 24, 34, 4, 0xFFAA775D)
        rect(x, y + 4, 26, 21, 0xFFB38D69)
        rect(x + 2, y + 5, 4, 19, 0xFFDFB885)
        rect(x + 21, y + 5, 4, 19, 0xFFDFB885)
        rect(x + 9, y + 11, 8, 14, 0xFF806854)
        rect(x + 11, y + 9, 4, 4, 0xFF806854)
        rect(x - 1, y + 2, 25, 4, 0xFFF0C999)
        rect(x + 5, y, 9, 3, 0xFFF0C999)
        rect(x + 21, y + 12, 5, 1, 0xFF936D57)
        rect(x + 1, y + 17, 5, 1, 0xFF936D57)
    }

    fun flag(x: Int, y: Int, color: Long) {
        rect(x, y - 13, 2, 15, 0xFF7F5B47)
        rect(x + 2, y - 12, 8, 5, color)
        rect(x + 3, y - 11, 3, 1, 0xFFF5DE9F)
    }
}
