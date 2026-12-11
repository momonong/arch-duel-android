package me.momonong.archduel.updater

import java.net.URI
import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test

class UpdatePolicyTest {
    private val feed = URI("https://momonong.me/archduel/version.json")
    @Test fun resolvesSameOriginApkAndRejectsUnsafeLinks() {
        assertEquals("https://momonong.me/archduel/build.apk", resolveApk(feed, "build.apk").toString())
        listOf("http://momonong.me/app.apk", "https://elsewhere.example/app.apk",
            "https://momonong.me:8443/app.apk", "https://u@momonong.me/app.apk").forEach {
            assertThrows(IllegalArgumentException::class.java) { resolveApk(feed, it) }
        }
    }

    @Test fun protectedOfficialFeedOrApkOpensKnownLoginPage() {
        requireUpdateResponse(200, feed.toString())
        for (code in listOf(401, 403)) {
            val failure = assertThrows(WebsiteAccessRequired::class.java) { requireUpdateResponse(code, feed.toString()) }
            assertEquals(code, failure.status)
        }
        for ((status, url) in listOf(503 to feed.toString(), 401 to "https://example.org/feed")) {
            val failure = assertThrows(java.io.IOException::class.java) { requireUpdateResponse(status, url) }
            assertFalse(failure is WebsiteAccessRequired)
        }
    }

    @Test fun streamingVerifierChecksExpectedDigestAndSizeLimit() {
        val body = "abc".toByteArray()
        val hash = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        val output = ByteArrayOutputStream()
        copyVerified(body.inputStream(), output, hash, 3)
        assertArrayEquals(body, output.toByteArray())
        assertThrows(java.io.IOException::class.java) {
            copyVerified(body.inputStream(), ByteArrayOutputStream(), "0".repeat(64), 4)
        }
        assertThrows(java.io.IOException::class.java) {
            copyVerified(body.inputStream(), ByteArrayOutputStream(), hash, 2)
        }
    }
}
