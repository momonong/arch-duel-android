package me.momonong.archduel

import android.media.AudioManager
import android.media.ToneGenerator
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal val WorldRegion.world get() = when (this) {
    WorldRegion.CAMP -> ChapterScreen.MILL
    WorldRegion.MARKET -> ChapterScreen.FUND
    WorldRegion.RUINS -> ChapterScreen.VAULT
}
internal val WorldRegion.tint get() = when (this) {
    WorldRegion.CAMP -> Mint
    WorldRegion.MARKET -> Color(0xFF87441E)
    WorldRegion.RUINS -> Color(0xFF513879)
}

internal fun CaseBook.won(world: ChapterScreen) = this["world.${world.id}.won"] == "yes"
internal fun CaseBook.worldSave(world: ChapterScreen) = this["world.${world.id}.run"]
internal fun CaseBook.independent(world: ChapterScreen) = this["world.${world.id}.independent"] == "yes"
internal fun CaseBook.saveWorld(world: ChapterScreen, save: String, clear: Boolean, independent: Boolean = false) {
    // Never infer a new achievement from a previous win or erase one on replay.
    val key = "world.${world.id}"
    when {
        independent -> putAll("$key.run" to save, "$key.won" to "yes", "$key.independent" to "yes")
        clear -> putAll("$key.run" to save, "$key.won" to "yes")
        else -> put("$key.run", save)
    }
}

@Composable
internal fun WorldPortal(region: WorldRegion, book: CaseBook, enter: () -> Unit) {
    val world = region.world
    val earned = book.won(world)
    val action = if (book.worldSave(world).isEmpty()) "出發" else "繼續"
    val line = if (book.independent(world)) "✓ 已獨立通過新題" else if (earned) {
        "已完成教學・試試獨立挑戰"
    } else when (region) {
        WorldRegion.CAMP -> "分六朵花，教機器人接班"
        WorldRegion.MARKET -> "拿一千金幣，守住薪水袋"
        WorldRegion.RUINS -> "湊出能量，趕在火把熄滅前開門"
    }
    Surface(onClick = enter, modifier = Modifier.fillMaxWidth().semantics { role = Role.Button },
        shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp), color = region.tint) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text((if (earned) "★ " else "") + world.title, style = MaterialTheme.typography.titleLarge,
                    color = if (earned) Torch else Panel, fontWeight = FontWeight.Black)
                Text(line, color = Panel, style = MaterialTheme.typography.bodyMedium)
            }
            Text("$action  ›", Modifier.padding(start = 6.dp), color = Torch, fontWeight = FontWeight.Bold)
        }
    }
}

internal enum class Cue { TAP, HIT, MISS, WIN }

@Composable
internal fun worldFeedback(book: CaseBook): (Cue) -> Unit {
    val vibrate = rememberFeedback()
    val audible = book["settings.worldSounds"] == "on"
    var tones by remember { mutableStateOf<ToneGenerator?>(null) }
    DisposableEffect(audible) {
        val player = if (audible) try {
            ToneGenerator(AudioManager.STREAM_MUSIC, 22)
        } catch (error: RuntimeException) {
            Log.w("ArchDuel", "Audio output unavailable", error)
            null
        } else null
        tones = player
        onDispose { player?.release() }
    }
    return { cue ->
        vibrate(cue == Cue.WIN || cue == Cue.HIT)
        when (cue) {
            Cue.WIN -> tones?.startTone(ToneGenerator.TONE_PROP_ACK, 240)
            Cue.MISS -> tones?.startTone(ToneGenerator.TONE_PROP_NACK, 115)
            Cue.HIT -> tones?.startTone(ToneGenerator.TONE_PROP_BEEP2, 100)
            Cue.TAP -> tones?.startTone(ToneGenerator.TONE_PROP_BEEP, 45)
        }
    }
}

@Composable
internal fun Dispatch(title: String, message: String, accent: Color = Mint) {
    Surface(color = Panel, border = BorderStroke(1.dp, accent.copy(alpha = .48f)),
        shape = CutCornerShape(topEnd = 10.dp), modifier = Modifier.fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = accent, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text(message, color = Paper, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun WorldButton(text: String, tint: Color, modifier: Modifier = Modifier,
                         enabled: Boolean = true, press: () -> Unit) {
    Button(press, modifier.fillMaxWidth().heightIn(min = 53.dp), enabled = enabled,
        contentPadding = PaddingValues(9.dp),
        shape = CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp),
        colors = ButtonDefaults.buttonColors(containerColor = tint, contentColor = Panel)) {
        Text(text, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
internal fun KeyPad(text: String, modifier: Modifier, active: Boolean, tint: Color, detail: String? = null,
                    click: () -> Unit) {
    Surface(onClick = click, modifier = modifier.heightIn(min = 52.dp).semantics {
        selected = active
        role = Role.Button
    }, color = if (active) tint else Panel, border = BorderStroke(if (active) 2.dp else 1.dp, if (active) tint else Line),
        shape = CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp)) {
        Column(Modifier.padding(horizontal = 4.dp, vertical = 6.dp), verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text, color = if (active) Panel else Paper,
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (detail != null) Text(detail, color = if (active) Panel else Muted, style = MaterialTheme.typography.labelMedium)
        }
    }
}
