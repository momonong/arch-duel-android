package me.momonong.archduel.updater

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import java.security.DigestOutputStream
import java.security.MessageDigest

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
    return apk
}

internal fun copyLimited(input: InputStream, output: OutputStream, limit: Long) {
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var total = 0L
    while (true) {
        val n = input.read(buffer)
        if (n < 0) break
        total += n
        if (total > limit) throw IOException("更新檔案超過大小限制")
        output.write(buffer, 0, n)
    }
}

internal fun copyVerified(input: InputStream, output: OutputStream, expected: String, limit: Long) {
    val digest = MessageDigest.getInstance("SHA-256")
    copyLimited(input, DigestOutputStream(output, digest), limit)
    val actual = digest.digest().joinToString("") { "%02x".format(it) }
    if (!actual.equals(expected, ignoreCase = true)) throw IOException("APK 雜湊不符，請重新檢查更新")
}
