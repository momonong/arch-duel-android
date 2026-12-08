package me.momonong.archduel.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import javax.net.ssl.HttpsURLConnection

data class AppVersion(val code: Long, val name: String)
data class Release(val version: AppVersion, val apk: URI, val sha256: String)

sealed interface UpdateCheck {
    data object ChannelOff : UpdateCheck
    data object Current : UpdateCheck
    data class Available(val release: Release) : UpdateCheck
}

/** Only check and download perform network I/O. Call them off the main thread. */
class Updater(context: Context, private val feedUrl: String) {
    private val app = context.applicationContext
    @Suppress("DEPRECATION")
    val installed: AppVersion = app.packageManager.getPackageInfo(app.packageName, 0).let {
        AppVersion(it.longVersionCode, it.versionName.orEmpty())
    }

    fun check(): UpdateCheck {
        if (feedUrl.isBlank()) return UpdateCheck.ChannelOff
        val feed = checkedHttps(URI.create(feedUrl))
        val json = read(feed) { input ->
            val buffer = ByteArrayOutputStream()
            copyLimited(input, buffer, 32 * 1024L)
            JSONObject(buffer.toString("UTF-8"))
        }
        val code = json.get("versionCode")
        require((code is Int || code is Long) && (code as Number).toLong() > 0) { "版本代碼無效" }
        val version = AppVersion((code as Number).toLong(), json.getString("versionName").trim())
        require(version.name.isNotEmpty()) { "缺少版本名稱" }
        if (version.code <= installed.code) return UpdateCheck.Current
        val hash = json.getString("sha256")
        require(hash.matches(Regex("[a-fA-F0-9]{64}"))) { "版本資訊缺少有效的 SHA-256" }
        return UpdateCheck.Available(Release(version, resolveApk(feed, json.getString("apkUrl")), hash))
    }

    @Suppress("DEPRECATION")
    fun download(release: Release): File {
        val directory = File(app.cacheDir, "updates")
        val verified = File(directory, "verified")
        if (!verified.isDirectory && !verified.mkdirs()) throw IOException("無法建立下載目錄")
        val temp = File.createTempFile("fetch-", ".apk", directory)
        try {
            read(release.apk) { input ->
                temp.outputStream().use { copyVerified(input, it, release.sha256, 128L * 1024 * 1024) }
            }
            val info = app.packageManager.getPackageArchiveInfo(temp.absolutePath, 0)
            require(info != null && info.packageName == app.packageName
                && info.longVersionCode == release.version.code && info.longVersionCode > installed.code) {
                "APK 套件或版本不符"
            }
            val file = File(verified, "archduel-${release.version.code}.apk")
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            return file
        } finally {
            temp.delete()
        }
    }

    fun mayInstall(): Boolean = app.packageManager.canRequestPackageInstalls()

    fun permissionIntent(): Intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.fromParts("package", app.packageName, null))

    fun installIntent(apk: File): Intent {
        require(apk.isFile) { "下載檔已失效，請重新檢查更新" }
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.updates", apk)
        return Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    private fun <T> read(uri: URI, consume: (InputStream) -> T): T {
        val connection = checkedHttps(uri).toURL().openConnection() as HttpsURLConnection
        try {
            connection.connectTimeout = 8_000
            connection.readTimeout = 15_000
            connection.instanceFollowRedirects = false
            if (connection.responseCode != 200) throw IOException("更新來源回應 HTTP ${connection.responseCode}")
            return connection.inputStream.use(consume)
        } finally {
            connection.disconnect()
        }
    }
}
