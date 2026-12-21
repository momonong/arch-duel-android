package me.momonong.archduel

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import me.momonong.archduel.updater.DownloadProgress
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.momonong.archduel.updater.Release
import me.momonong.archduel.updater.UpdateCheck
import me.momonong.archduel.updater.UpdateLogin
import me.momonong.archduel.updater.UpdateLoginRequired
import me.momonong.archduel.updater.UpdateLoginStore
import me.momonong.archduel.updater.Updater
import java.io.File
import java.io.IOException

internal sealed interface UpdateState {
    data object Idle : UpdateState
    data object Updated : UpdateState
    data object Checking : UpdateState
    data object Verifying : UpdateState
    data object ChannelOff : UpdateState
    data object Current : UpdateState
    data class Login(val pending: Release?, val message: String? = null) : UpdateState
    data class Found(val release: Release) : UpdateState
    data class Fetching(val release: Release, val progress: DownloadProgress? = null) : UpdateState
    data class Ready(val file: File, val version: String) : UpdateState
    data class Error(val reason: String) : UpdateState
}

class UpdateViewModel(application: Application) : AndroidViewModel(application) {
    internal val updater = Updater(application, application.getString(R.string.archduel_update_feed))
    private val store = UpdateLoginStore(application)
    private var session: UpdateLogin? = null
    private val info = application.getSharedPreferences("archduel_update_info", Context.MODE_PRIVATE)
    private val current = updater.installed.code
    private val welcome = updater.wasUpdated && info.getLong("seen", 0) < current
    internal var hasUpdate by mutableStateOf(updater.pendingVersion != null ||
        (updater.supportsLogin && info.getLong("available", 0) > current))
        private set
    internal var automatic by mutableStateOf(info.getBoolean("automatic", false))
        private set
    internal var state by mutableStateOf<UpdateState>(if (welcome) UpdateState.Updated else UpdateState.Idle)
        private set
    internal var showing by mutableStateOf(welcome)
        private set
    internal var remembered by mutableStateOf(updater.supportsLogin && store.saved)
        private set
    internal var notice by mutableStateOf<String?>(null)
        private set
    internal val busy get() = state is UpdateState.Checking || state is UpdateState.Fetching || state is UpdateState.Verifying

    internal fun setAutomatic(enabled: Boolean) {
        automatic = enabled && remembered
        info.edit { putBoolean("automatic", automatic) }
    }

    // Only check on foreground after opting in. Never interrupt a game or download automatically.
    internal fun onForeground() {
        if (!remembered || !automatic || showing || busy || state is UpdateState.Ready || updater.pendingVersion != null) return
        val now = System.currentTimeMillis()
        if (now - info.getLong("checked", 0) in 0 until 6 * 60 * 60 * 1000L) return
        info.edit { putLong("checked", now) }
        request(null)
    }

    internal fun open() {
        showing = true
        if (busy || state is UpdateState.Ready) return
        val version = updater.pendingVersion ?: return check()
        state = UpdateState.Verifying
        viewModelScope.launch {
            state = try {
                val file = withContext(Dispatchers.IO) { updater.resume(version) }
                UpdateState.Ready(file, version.name)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                updater.discardPending()
                UpdateState.Error("下載檔已失效，請重新檢查更新。")
            }
        }
    }

    internal fun dismiss() {
        if (state == UpdateState.Updated) info.edit { putLong("seen", current) }
        showing = false
        session = null
        if (!busy && state !is UpdateState.Ready) state = UpdateState.Idle
    }

    internal fun forget() {
        if (busy) return
        store.forget()
        remembered = false
        setAutomatic(false)
        session = null
        notice = null
        if (state !is UpdateState.Ready) state = UpdateState.Idle
    }

    internal fun check() {
        if (busy) return
        updater.discardPending()
        request(null)
    }

    internal fun download() {
        val found = state as? UpdateState.Found ?: return
        request(found.release)
    }

    internal fun login(username: String, password: String, save: Boolean) {
        val login = state as? UpdateState.Login ?: return
        val credentials = try {
            UpdateLogin.from(username.trim(), password)
        } catch (invalid: IllegalArgumentException) {
            state = login.copy(message = invalid.message)
            return
        }
        request(login.pending, credentials, save)
    }

    // A challenge can arrive on either GET. Continue the exact operation the player chose.
    private fun request(release: Release?, supplied: UpdateLogin? = null, save: Boolean = false) {
        if (busy) return
        notice = null
        state = if (release == null) UpdateState.Checking else UpdateState.Fetching(release)
        viewModelScope.launch {
            var login = supplied ?: session
            session = null
            if (login == null && remembered) {
                login = try {
                    withContext(Dispatchers.IO) { store.load() }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    store.forget()
                    remembered = false
                    setAutomatic(false)
                    state = UpdateState.Login(release, "手機無法讀取先前的登入，請重新輸入。")
                    return@launch
                }
            }
            val result = try {
                withContext(Dispatchers.IO) {
                    if (release == null) {
                        when (val check = updater.check(login)) {
                            UpdateCheck.ChannelOff -> UpdateState.ChannelOff
                            UpdateCheck.Current -> UpdateState.Current
                            is UpdateCheck.Available -> UpdateState.Found(check.release)
                        }
                    } else {
                        val file = updater.download(release, login) { progress ->
                            viewModelScope.launch {
                                if (state is UpdateState.Fetching) state = UpdateState.Fetching(release, progress)
                            }
                        }
                        UpdateState.Ready(file, release.version.name)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: UpdateLoginRequired) {
                if (remembered) store.forget()
                remembered = false
                setAutomatic(false)
                state = UpdateState.Login(release, if (login == null) null else "登入未通過，請確認帳號和密碼。")
                return@launch
            } catch (error: Exception) {
                val message = when (error) {
                    is java.net.UnknownHostException, is java.net.ConnectException -> "連不上下載站，請確認網路後再試。"
                    is java.net.SocketTimeoutException -> "連線逾時，請稍後再試。"
                    is IOException, is IllegalArgumentException -> error.message
                    else -> null
                }
                state = UpdateState.Error(message ?: "無法讀取更新資料，請稍後重試。")
                return@launch
            }
            if (save && supplied != null) {
                try {
                    withContext(Dispatchers.IO) { store.save(supplied) }
                    remembered = true
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    notice = "這支手機無法保存登入，下次更新請重新登入。"
                }
            }
            if (result is UpdateState.Found || result == UpdateState.Current) {
                val available = (result as? UpdateState.Found)?.release?.version?.code ?: 0L
                hasUpdate = available > current
                info.edit {
                    putLong("available", available)
                    putLong("checked", System.currentTimeMillis())
                }
            }
            if (showing && result is UpdateState.Found) session = login
            state = if (showing || result is UpdateState.Ready) result else UpdateState.Idle
        }
    }
}
