package me.momonong.archduel

import android.graphics.Rect
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun GameFrame(hinge: Rect?, modeControl: @Composable () -> Unit,
    updateControl: @Composable () -> Unit, content: @Composable (PaneSplit?) -> Unit) {
    val density = LocalDensity.current
    var originX by remember { mutableFloatStateOf(0f) }
    Column(Modifier.fillMaxSize().background(Ink).windowInsetsPadding(WindowInsets.safeDrawing)) {
        Row(Modifier.fillMaxWidth().background(Panel).padding(horizontal = 12.dp).heightIn(min = 54.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = MaterialTheme.shapes.small, color = Panel) {
                Icon(painterResource(R.drawable.ic_mark), null, Modifier.size(40.dp),
                    tint = androidx.compose.ui.graphics.Color.Unspecified)
            }
            Text("ArchDuel", Modifier.padding(start = 9.dp), color = Paper, fontSize = 23.sp,
                fontFamily = FontFamily.Serif, fontWeight = FontWeight.Black, letterSpacing = (-0.7).sp)
            Spacer(Modifier.width(8.dp))
            modeControl()
            Spacer(Modifier.weight(1f))
            updateControl()
        }
        HorizontalDivider(color = Line)
        BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { originX = it.positionInWindow().x }) {
            val split = paneSplit(maxWidth.value, maxHeight.value,
                hinge?.let { (it.left - originX) / density.density },
                hinge?.let { (it.right - originX) / density.density })
            content(split)
        }
    }
}
