package me.momonong.archduel.updater

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.edit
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
data class Release(
    val version: AppVersion,
    val apk: URI,
    val sha256: String,
    val sizeBytes: Long? = null,
    val notes: String = "",
)

sealed interface UpdateCheck {
    data object ChannelOff : UpdateCheck
    data object Current : UpdateCheck
    data class Available(val release: Release) : UpdateCheck
}

/** Only check and download perform network I/O. Call them off the main thread. */
class Updater(context: Context, private val feedUrl: String) {
    private val app = context.applicationContext
    @Suppress("DEPRECATION")
    private val packageInfo = app.packageManager.getPackageInfo(app.packageName, 0)
    val installed = packageInfo.let {
        AppVersion(it.longVersionCode, it.versionName.orEmpty())
    }

    val wasUpdated get() = packageInfo.lastUpdateTime > packageInfo.firstInstallTime ||
        pending.getLong("code", 0) == installed.code
    val supportsLogin get() = feedUrl == OFFICIAL_FEED

    fun check(login: UpdateLogin? = null): UpdateCheck {
        if (feedUrl.isBlank()) return UpdateCheck.ChannelOff
        val feed = checkedHttps(URI.create(feedUrl))
        val json = read(feed, login) { input, _ ->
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
        return UpdateCheck.Available(Release(
            version, resolveApk(feed, json.getString("apkUrl")), hash,
            releaseSize(json.opt("sizeBytes")), releaseNotes(json.opt("releaseNotes"))
        ))
    }

    private val pending = app.getSharedPreferences("archduel_pending_update", Context.MODE_PRIVATE)
    private fun verifiedFile(code: Long) = File(app.cacheDir, "updates/verified/archduel-$code.apk")

    // Going to Android's install-source settings can outlive our process. Only the
    // signed file and its expected metadata are needed to resume, never the login.
    val pendingVersion: AppVersion?
        get() {
            val code = pending.getLong("code", 0)
            if (feedUrl.isBlank() || code <= installed.code || !verifiedFile(code).isFile) return null
            return AppVersion(code, pending.getString("name", null) ?: return null)
        }

    fun discardPending() = pending.edit { clear() }

    fun resume(version: AppVersion): File {
        val file = verifiedFile(version.code)
        requireResumable(file, pending.getString("sha256", null).orEmpty(), installed.code, version.code)
        verifyPackage(file, version)
        return file
    }

    @Suppress("DEPRECATION")
    private fun verifyPackage(file: File, version: AppVersion) {
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val info = app.packageManager.getPackageArchiveInfo(file.absolutePath, flags)
        require(info != null && info.packageName == app.packageName
            && info.longVersionCode == version.code && info.longVersionCode > installed.code
            && info.versionName == version.name) { "APK 套件或版本不符" }
        val signers = app.packageManager.getPackageInfo(app.packageName, flags).signingInfo?.apkContentsSigners
        require(!signers.isNullOrEmpty() && info.signingInfo?.apkContentsSigners?.toSet() == signers.toSet()) {
            "更新檔的簽章與目前安裝的 ArchDuel 不符。"
        }
    }

    fun download(release: Release, login: UpdateLogin? = null, progress: (DownloadProgress) -> Unit = {}): File {
        val directory = File(app.cacheDir, "updates")
        val verified = File(directory, "verified")
        if (!verified.isDirectory && !verified.mkdirs()) throw IOException("無法建立下載目錄")
        val temp = File.createTempFile("fetch-", ".apk", directory)
        try {
            val target = resolveApk(URI.create(feedUrl), release.apk.toString())
            read(target, login) { input, size ->
                require(size <= APK_LIMIT) { "更新檔案超過大小限制" }
                val total = release.sizeBytes ?: size.takeIf { it > 0 }
                var last = -1
                temp.outputStream().use { out ->
                    copyVerified(input, out, release.sha256, APK_LIMIT) { bytes ->
                        val update = DownloadProgress(bytes, total)
                        val step = update.percent ?: (bytes / (256 * 1024)).toInt()
                        if (step != last) progress(update)
                        last = step
                    }
                }
            }
            require(release.sizeBytes == null || temp.length() == release.sizeBytes) { "更新檔案大小不符，請重新檢查更新。" }
            verifyPackage(temp, release.version)
            val file = verifiedFile(release.version.code)
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            pending.edit(commit = true) {
                putLong("code", release.version.code)
                putString("name", release.version.name)
                putString("sha256", release.sha256)
            }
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

    private fun <T> read(uri: URI, login: UpdateLogin?, consume: (InputStream, Long) -> T): T {
        val connection = checkedHttps(uri).toURL().openConnection() as HttpsURLConnection
        try {
            connection.connectTimeout = 8_000
            connection.readTimeout = 15_000
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            login?.let { connection.setRequestProperty("Authorization", it.headerFor(feedUrl, uri)) }
            val status = connection.responseCode
            requireUpdateResponse(status, feedUrl, connection.getHeaderField("WWW-Authenticate"))
            return connection.inputStream.use { consume(it, connection.contentLengthLong) }
        } finally {
            connection.disconnect()
        }
    }
}
