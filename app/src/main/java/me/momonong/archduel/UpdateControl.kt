package me.momonong.archduel

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.util.Locale
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy

@Composable
internal fun UpdateControl(model: UpdateViewModel, vibration: Boolean, setVibration: (Boolean) -> Unit,
    sounds: Boolean, setSounds: (Boolean) -> Unit,
    highlightSettings: Boolean, onSettingsOpened: () -> Unit, startDrill: () -> Unit, replayTutorial: () -> Unit) {
    val state = model.state
    LifecycleEventEffect(Lifecycle.Event.ON_START) { model.onForeground() }
    val ctx = LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }
    var installNote by rememberSaveable { mutableStateOf<String?>(null) }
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
        if (!model.updater.mayInstall()) installNote = "尚未允許從 ArchDuel 安裝更新。"
        else if (model.state is UpdateState.Ready) openInstaller()
        else model.open()
    }
    if (model.showing) {
        UpdateDialog(model, installNote) {
            installNote = null
            if (model.updater.mayInstall()) openInstaller() else try {
                permission.launch(model.updater.permissionIntent())
            } catch (_: ActivityNotFoundException) {
                installNote = "此裝置無法開啟安裝來源設定。"
            } catch (_: SecurityException) {
                installNote = "系統政策限制變更安裝來源。"
            }
        }
    }
    Box {
        IconButton(onClick = { open = true; onSettingsOpened() }, modifier = Modifier.size(48.dp).semantics {
                if (model.hasUpdate) stateDescription = "有新版"
            },
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = if (highlightSettings) Mint else Color.Transparent,
                contentColor = if (highlightSettings) Panel else Paper,
            )) {
            Icon(painterResource(R.drawable.ic_settings), contentDescription = "設定")
        }
        if (model.hasUpdate) Badge(Modifier.align(Alignment.TopEnd).padding(6.dp).size(10.dp), containerColor = Coral)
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
                if (model.hasUpdate) Text("有新版可安裝", color = Mint, fontWeight = FontWeight.Bold)
                Button(onClick = {
                    open = false
                    installNote = null
                    model.open()
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(when (state) {
                        is UpdateState.Ready -> "繼續安裝 ${state.version}"
                        is UpdateState.Fetching -> "查看下載進度"
                        else -> model.updater.pendingVersion?.let { "繼續安裝 ${it.name}" } ?: "檢查更新"
                    })
                }
                if (model.remembered) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .toggleable(model.automatic, role = Role.Switch, onValueChange = model::setAutomatic),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("自動檢查新版", Modifier.weight(1f), color = Paper)
                        Switch(checked = model.automatic, onCheckedChange = null)
                    }
                    TextButton(onClick = model::forget, enabled = !model.busy) { Text("清除更新登入") }
                }
            }
        }
    }
}

@Composable
private fun UpdateDialog(model: UpdateViewModel, installNote: String?, install: () -> Unit) {
    val state = model.state
    val secure = if (state is UpdateState.Login) SecureFlagPolicy.SecureOn else SecureFlagPolicy.Inherit
    Dialog(onDismissRequest = model::dismiss, properties = DialogProperties(
        usePlatformDefaultWidth = false, securePolicy = secure
    )) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { model.dismiss() } })
            // Keep the action and input fields on the right half of an unfolded screen.
            val inset = if (maxWidth >= 600.dp) maxWidth / 2 + 12.dp else 0.dp
            Box(Modifier.fillMaxSize().padding(start = inset).padding(16.dp), contentAlignment = Alignment.Center) {
                Surface(Modifier.widthIn(max = 400.dp).fillMaxWidth(), shape = MaterialTheme.shapes.large, color = Panel) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(if (state == UpdateState.Updated) "更新完成" else "ArchDuel 更新", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                        Text("已安裝 ${model.updater.installed.name}", color = Muted)
                        HorizontalDivider(color = Line)
                        if (state is UpdateState.Login) {
                            LoginFields(state, model::login)
                        } else {
                            val message = when (state) {
                                UpdateState.Updated -> "這次更新了什麼？"
                                UpdateState.Idle -> "已清除更新登入。"
                                UpdateState.Checking -> "正在檢查更新…"
                                UpdateState.Verifying -> "正在重新驗證下載檔…"
                                UpdateState.ChannelOff -> "更新通道尚未啟用，可繼續離線遊玩。"
                                UpdateState.Current -> "目前已是最新版本。"
                                is UpdateState.Found -> "有新版本 ${state.release.version.name} 可以下載。"
                                is UpdateState.Fetching -> when (val percent = state.progress?.percent) {
                                    100 -> "正在驗證更新檔…"
                                    null -> "正在下載 ${state.release.version.name}…"
                                    else -> "下載 ${state.release.version.name}　$percent%"
                                }
                                is UpdateState.Ready -> installNote ?: "${state.version} 已通過驗證。請在 Android 系統畫面確認安裝。"
                                is UpdateState.Error -> state.reason
                                is UpdateState.Login -> ""
                            }
                            Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                color = if (state is UpdateState.Error) Coral else Paper)
                            when (state) {
                                UpdateState.Updated, UpdateState.Current -> Notes(stringResource(R.string.release_notes))
                                is UpdateState.Found -> {
                                    state.release.sizeBytes?.let { Text("下載大小　${fileSize(it)}", color = Mint) }
                                    Notes(state.release.notes)
                                }
                                else -> Unit
                            }
                            val progress = (state as? UpdateState.Fetching)?.progress
                            val percent = progress?.percent
                            if (percent != null) {
                                LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth())
                            } else if (model.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                            if (progress != null) {
                                val total = progress.total?.let { " / ${fileSize(it)}" }.orEmpty()
                                Text("已下載 ${fileSize(progress.received)}$total", color = Muted)
                            }
                            model.notice?.let { Text(it, color = Coral, style = MaterialTheme.typography.bodyMedium) }
                            when (state) {
                                is UpdateState.Found -> Button(model::download, Modifier.fillMaxWidth()) { Text("下載更新") }
                                is UpdateState.Ready -> {
                                    Button(install, Modifier.fillMaxWidth()) { Text("安裝更新") }
                                    TextButton(model::check, Modifier.fillMaxWidth()) { Text("重新檢查") }
                                }
                                is UpdateState.Error -> Button(model::check, Modifier.fillMaxWidth()) { Text("重試檢查") }
                                else -> Unit
                            }
                        }
                        if (state == UpdateState.Updated) {
                            Button(model::dismiss, Modifier.fillMaxWidth()) { Text("繼續遊戲") }
                        } else TextButton(onClick = model::dismiss, modifier = Modifier.align(Alignment.End)) {
                            Text(if (state == UpdateState.Current || state == UpdateState.ChannelOff) "完成" else "稍後再說")
                        }
                    }
                }
            }
        }
    }
}

private fun fileSize(bytes: Long) = String.format(Locale.ROOT, "%.1f MB", bytes / 1_000_000.0)

@Composable
private fun Notes(notes: String) {
    for (line in notes.lines().filter { it.isNotBlank() }) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("•", color = Mint)
            Text(line, color = Paper, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun LoginFields(state: UpdateState.Login, submit: (String, String, Boolean) -> Unit) {
    // Never put the form into a saved-instance-state Bundle.
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var save by remember { mutableStateOf(false) }
    val enabled = username.isNotBlank() && password.isNotEmpty()
    val login = {
        submit(username, password, save)
        password = ""
    }
    Text("登入 ArchDuel 下載站", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Text("使用 momonong.me 的 ArchDuel 網站帳號與密碼。", style = MaterialTheme.typography.bodyMedium, color = Muted)
    state.message?.let {
        Text(it, color = Coral, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
    OutlinedTextField(username, { username = it }, modifier = Modifier.fillMaxWidth(),
        label = { Text("網站帳號") }, singleLine = true,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next))
    OutlinedTextField(password, { password = it }, modifier = Modifier.fillMaxWidth(),
        label = { Text("網站密碼") }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (enabled) login() }))
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(save, role = Role.Checkbox, onValueChange = { save = it }),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Checkbox(save, onCheckedChange = null)
        Text("在這支手機記住登入", style = MaterialTheme.typography.bodyMedium)
    }
    Button(login, Modifier.fillMaxWidth(), enabled = enabled) {
        Text(if (state.pending == null) "登入並檢查" else "登入並下載 ${state.pending.version.name}")
    }
}
