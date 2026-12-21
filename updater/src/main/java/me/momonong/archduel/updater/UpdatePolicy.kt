package me.momonong.archduel.updater

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import java.security.DigestOutputStream
import java.security.MessageDigest

internal fun releaseSize(value: Any?): Long? {
    if (value == null) return null
    require(value is Int || value is Long) { "更新檔案大小無效" }
    return (value as Number).toLong().also {
        require(it in 1..APK_LIMIT) { "更新檔案大小無效" }
    }
}

internal fun releaseNotes(value: Any?): String = (value as? String).orEmpty()
    .lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.take(6)
    .joinToString("\n").take(480)

data class DownloadProgress(val received: Long, val total: Long?) {
    val percent: Int? get() = total?.takeIf { it > 0 }?.let {
        (received.coerceIn(0, it) * 100 / it).toInt()
    }
}

internal fun checkedHttps(uri: URI): URI {
    require(uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
        && uri.userInfo == null && uri.fragment == null && (uri.port == -1 || uri.port in 1..65535)) {
        "更新網址必須使用有效的 HTTPS 來源"
    }
    return uri
}

internal fun resolveApk(feed: URI, link: String): URI {
    checkedHttps(feed)
    require(link.isNotBlank()) { "缺少 APK 位置" }
    val apk = checkedHttps(feed.resolve(link))
    fun port(uri: URI) = if (uri.port == -1) 443 else uri.port
    require(feed.host.equals(apk.host, ignoreCase = true) && port(feed) == port(apk)) {
        "APK 必須與版本資訊同源"
    }
    if (feed.toString() == OFFICIAL_FEED) require(isOfficialApk(apk)) { "更新檔不在 ArchDuel 下載目錄" }
    return apk
}

internal fun copyLimited(input: InputStream, output: OutputStream, limit: Long, copied: (Long) -> Unit = {}) {
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var total = 0L
    while (true) {
        val n = input.read(buffer)
        if (n < 0) break
        total += n
        if (total > limit) throw IOException("更新檔案超過大小限制")
        output.write(buffer, 0, n)
        copied(total)
    }
}

internal fun copyVerified(input: InputStream, output: OutputStream, expected: String, limit: Long, copied: (Long) -> Unit = {}) {
    val digest = MessageDigest.getInstance("SHA-256")
    copyLimited(input, DigestOutputStream(output, digest), limit, copied)
    val actual = digest.digest().joinToString("") { "%02x".format(it) }
    if (!actual.equals(expected, ignoreCase = true)) throw IOException("APK 雜湊不符，請重新檢查更新")
}

internal const val APK_LIMIT = 128L * 1024 * 1024

internal fun requireResumable(file: java.io.File, sha256: String, installed: Long, candidate: Long) {
    require(candidate > installed && file.isFile) { "下載檔已失效，請重新檢查更新。" }
    val discard = object : OutputStream() {
        override fun write(b: Int) = Unit
        override fun write(b: ByteArray, off: Int, len: Int) = Unit
    }
    file.inputStream().use { copyVerified(it, discard, sha256, APK_LIMIT) }
}

internal const val OFFICIAL_FEED = "https://momonong.me/archduel/version.json"
private val apkName = Regex("[a-zA-Z0-9][a-zA-Z0-9_-]*\\.apk")

// Other services share this host. Never forward credentials to subdirectories,
// query strings, other ports, encoded paths or a user-specified update channel.
private fun isOfficialApk(uri: URI): Boolean {
    val name = uri.rawPath?.substringAfterLast('/') ?: return false
    return apkName.matches(name) && uri.toString() == OFFICIAL_FEED.substringBeforeLast('/') + "/" + name
}

class UpdateLoginRequired : IOException()

internal fun requireUpdateResponse(status: Int, feed: String, challenge: String? = null) {
    if (status == 200) return
    if (status == 401 && feed == OFFICIAL_FEED && challenge?.trim() == "Basic realm=\"ArchDuel\"") {
        throw UpdateLoginRequired()
    }
    if (status == 403) throw IOException("下載站拒絕存取，請確認帳號權限。")
    throw IOException("更新來源回應 HTTP $status")
}

// A regular class avoids copying the header into state logs via a generated toString().
class UpdateLogin internal constructor(private val header: String) {
    internal fun headerFor(feed: String, uri: URI): String {
        require(feed == OFFICIAL_FEED && (uri.toString() == OFFICIAL_FEED || isOfficialApk(uri))) {
            "無法向這個來源提供更新登入資料。"
        }
        return header
    }

    companion object {
        fun from(username: String, password: String): UpdateLogin {
            require(username.isNotBlank() && ':' !in username && username.none(Char::isISOControl)) { "請確認帳號格式。" }
            require(password.isNotEmpty() && password.none(Char::isISOControl)) { "請確認密碼格式。" }
            val bytes = "$username:$password".toByteArray(Charsets.UTF_8)
            return try {
                UpdateLogin("Basic " + java.util.Base64.getEncoder().encodeToString(bytes))
            } finally {
                bytes.fill(0)
            }
        }
    }
}
