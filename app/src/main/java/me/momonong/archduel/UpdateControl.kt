package me.momonong.archduel

import android.content.Intent
import android.app.Application
import android.net.Uri
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.input.pointer.pointerInput
import me.momonong.archduel.updater.WebsiteAccessRequired
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.momonong.archduel.updater.Release
import me.momonong.archduel.updater.UpdateCheck
import me.momonong.archduel.updater.Updater
import java.io.File

internal sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object ChannelOff : UpdateState
    data object Current : UpdateState
    data class WebsiteLogin(val status: Int) : UpdateState
    data class Found(val release: Release) : UpdateState
    data class Fetching(val release: Release) : UpdateState
    data class Ready(val file: File, val version: String) : UpdateState
    data class Error(val reason: String) : UpdateState
}

class UpdateViewModel(application: Application) : AndroidViewModel(application) {
    internal val updater = Updater(application, application.getString(R.string.archduel_update_feed))
    internal var state by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set

    internal fun check() {
        if (state is UpdateState.Checking || state is UpdateState.Fetching) return
        perform(UpdateState.Checking) {
            when (val result = updater.check()) {
                UpdateCheck.ChannelOff -> UpdateState.ChannelOff
                UpdateCheck.Current -> UpdateState.Current
                is UpdateCheck.Available -> UpdateState.Found(result.release)
            }
        }
    }

    internal fun download() {
        val release = (state as? UpdateState.Found)?.release ?: return
        perform(UpdateState.Fetching(release)) {
            UpdateState.Ready(updater.download(release), release.version.name)
        }
    }

    private fun perform(pending: UpdateState, work: () -> UpdateState) {
        state = pending
        viewModelScope.launch {
            state = try {
                withContext(Dispatchers.IO) { work() }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (auth: WebsiteAccessRequired) {
                UpdateState.WebsiteLogin(auth.status)
            } catch (failure: Exception) {
                UpdateState.Error(failure.localizedMessage ?: "無法讀取更新資料")
            }
        }
    }
}

@Composable
internal fun UpdateControl(model: UpdateViewModel, vibration: Boolean, setVibration: (Boolean) -> Unit,
    sounds: Boolean, setSounds: (Boolean) -> Unit,
    highlightSettings: Boolean, onSettingsOpened: () -> Unit, startDrill: () -> Unit, replayTutorial: () -> Unit) {
    val state = model.state
    val ctx = LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }
    var installNote by rememberSaveable { mutableStateOf<String?>(null) }
    var browserUnavailable by rememberSaveable { mutableStateOf(false) }
    fun openInstaller() {
        val ready = model.state as? UpdateState.Ready ?: return
        try {
            ctx.startActivity(model.updater.installIntent(ready.file))
            installNote = "請在 Android 安裝畫面確認。"
        } catch (_: ActivityNotFoundException) {
            installNote = "此裝置無法開啟 APK 安裝程式。"
        } catch (error: IllegalArgumentException) {
            installNote = error.message
        } catch (_: SecurityException) {
            installNote = "系統政策限制安裝此更新。"
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (model.updater.mayInstall()) openInstaller() else installNote = "尚未允許從 ArchDuel 安裝更新。"
    }
    Box {
        IconButton(onClick = { open = true; onSettingsOpened() }, modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = if (highlightSettings) Mint else Color.Transparent,
                contentColor = if (highlightSettings) Panel else Paper,
            )) {
            Icon(painterResource(R.drawable.ic_settings), contentDescription = "設定")
        }
        DropdownMenu(open, { open = false }, modifier = Modifier.width(264.dp).pointerInput(Unit) { detectTapGestures { open = false } }, containerColor = PanelRaised) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("設定", color = Paper, style = MaterialTheme.typography.titleLarge)
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .toggleable(vibration, role = Role.Switch, onValueChange = setVibration),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("操作震動", Modifier.weight(1f), color = Paper)
                    Switch(checked = vibration, onCheckedChange = null)
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .toggleable(sounds, role = Role.Switch, onValueChange = setSounds),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("副本音效", Modifier.weight(1f), color = Paper)
                    Switch(checked = sounds, onCheckedChange = null)
                }
                OutlinedButton(onClick = { open = false; startDrill() }, modifier = Modifier.fillMaxWidth()) {
                    Text("第 0 關・新手帶跑")
                }
                TextButton(onClick = { open = false; replayTutorial() }, modifier = Modifier.fillMaxWidth()) {
                    Text("進階操作教學")
                }
                HorizontalDivider(color = Line)
                Text("版本更新", color = Paper, style = MaterialTheme.typography.titleMedium)
                Text("已安裝 ${model.updater.installed.name}", color = Muted,
                    style = MaterialTheme.typography.labelLarge)
                val message = when (state) {
                    UpdateState.Idle -> ""
                    UpdateState.Checking -> "正在檢查更新…"
                    UpdateState.ChannelOff -> "更新通道尚未啟用，可繼續離線遊玩。"
                    UpdateState.Current -> "目前已是最新版本。"
                    is UpdateState.WebsiteLogin -> if (state.status == 401) "下載站需要登入。請在瀏覽器登入後，點下載頁上的 APK 更新。" else "下載站拒絕存取。請用有權限的帳號開啟下載頁。"
                    is UpdateState.Found -> "發現新版本 ${state.release.version.name}。"
                    is UpdateState.Fetching -> "正在下載並驗證 ${state.release.version.name}…"
                    is UpdateState.Ready -> installNote ?: "${state.version} 已驗證，可交由 Android 安裝。"
                    is UpdateState.Error -> "更新失敗：${state.reason}"
                }
                if (message.isNotEmpty()) Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = Paper,
                    style = MaterialTheme.typography.bodyMedium)
                if (state is UpdateState.Checking || state is UpdateState.Fetching) LinearProgressIndicator(Modifier.fillMaxWidth())
                when (state) {
                    UpdateState.Idle, UpdateState.Current, UpdateState.ChannelOff ->
                        Button(onClick = model::check) { Text("檢查更新") }
                    is UpdateState.Found -> Button(onClick = { installNote = null; model.download() }) { Text("下載 APK") }
                    is UpdateState.Ready -> {
                        Button(onClick = {
                            if (model.updater.mayInstall()) openInstaller() else try {
                                permission.launch(model.updater.permissionIntent())
                            } catch (_: ActivityNotFoundException) {
                                installNote = "此裝置無法開啟安裝來源設定。"
                            } catch (_: SecurityException) {
                                installNote = "系統政策限制變更安裝來源。"
                            }
                        }) { Text("安裝更新") }
                        TextButton(onClick = { installNote = null; model.check() }) { Text("重新檢查") }
                    }
                    is UpdateState.WebsiteLogin -> {
                        Button(onClick = {
                            browserUnavailable = try {
                                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(WebsiteAccessRequired.DOWNLOAD_PAGE)))
                                false
                            } catch (_: ActivityNotFoundException) { true }
                              catch (_: SecurityException) { true }
                        }) { Text("開啟登入下載頁") }
                        if (browserUnavailable) SelectionContainer {
                            Text("請複製網址並用瀏覽器開啟 " + WebsiteAccessRequired.DOWNLOAD_PAGE)
                        }
                    }
                    is UpdateState.Error -> TextButton(onClick = model::check) { Text("重試檢查") }
                    else -> Unit
                }
            }
        }
    }
}
