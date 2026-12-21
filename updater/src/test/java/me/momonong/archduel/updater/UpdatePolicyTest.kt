package me.momonong.archduel.updater

import java.net.URI
import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test

class UpdatePolicyTest {
    private val feed = URI("https://momonong.me/archduel/version.json")
    @Test fun optionalReleaseDetailsSupportTheOldManifestAndBoundUntrustedText() {
        assertNull(releaseSize(null))
        assertEquals(32L, releaseSize(32))
        assertEquals(APK_LIMIT, releaseSize(APK_LIMIT))
        listOf(0, -1, APK_LIMIT + 1, 2.4, "13").forEach {
            assertThrows(IllegalArgumentException::class.java) { releaseSize(it) }
        }
        assertEquals("", releaseNotes(null))
        assertEquals("查表\n出貨", releaseNotes("  查表\n\n 出貨 "))
        assertTrue(releaseNotes("長".repeat(900)).length <= 480)
    }

    @Test fun progressUsesBytesAndNeverInventsAPercentage() {
        assertNull(DownloadProgress(32000, null).percent)
        assertEquals(0, DownloadProgress(0, 1024).percent)
        assertEquals(50, DownloadProgress(512, 1024).percent)
        assertEquals(100, DownloadProgress(APK_LIMIT, APK_LIMIT).percent)
        assertTrue(DownloadProgress(1023, 1024).percent!! < 100)
    }

    @Test fun resolvesSameOriginApkAndRejectsUnsafeLinks() {
        assertEquals("https://momonong.me/archduel/build.apk", resolveApk(feed, "build.apk").toString())
        listOf("http://momonong.me/app.apk", "https://elsewhere.example/app.apk",
            "https://momonong.me:8443/app.apk", "https://u@momonong.me/app.apk").forEach {
            assertThrows(IllegalArgumentException::class.java) { resolveApk(feed, it) }
        }
    }

    @Test fun officialFeedNeverSendsUpdateAccessToAnotherApplicationOnTheSharedHost() {
        assertEquals("/archduel/ArchDuel-13.apk", resolveApk(feed, "ArchDuel-13.apk").path)
        listOf("../other/ArchDuel-13.apk", "/archduel-other/ArchDuel-13.apk",
            "/archduel/%2e%2e/other.apk", "sub/app.apk", "app.apk?next=/", "version.json",
            "/archduel/other%2fapp.apk", "https://momonong.me/notes/app.apk").forEach {
            assertThrows(IllegalArgumentException::class.java) { resolveApk(feed, it) }
        }
    }

    @Test fun onlyTheOfficialAuthenticationChallengeRequestsLogin() {
        requireUpdateResponse(200, feed.toString())
        assertThrows(UpdateLoginRequired::class.java) {
            requireUpdateResponse(401, feed.toString(), "Basic realm=\"ArchDuel\"")
        }
        for (realm in listOf(null, "Bearer", "Basic realm=\"another\"")) {
            val error = assertThrows(java.io.IOException::class.java) { requireUpdateResponse(401, feed.toString(), realm) }
            assertFalse(error is UpdateLoginRequired)
        }
        for ((status, url) in listOf(403 to feed.toString(), 302 to feed.toString(),
            503 to feed.toString(), 401 to "https://example.org/feed")) {
            val failure = assertThrows(java.io.IOException::class.java) { requireUpdateResponse(status, url, "Basic realm=\"ArchDuel\"") }
            assertFalse(failure is UpdateLoginRequired)
        }
    }

    @Test fun accessIsBoundToTheConfiguredFeedAndItsApkEvenWhenSentDirectly() {
        val login = UpdateLogin.from("讀者", "測試:字元")
        val encoded = login.headerFor(feed.toString(), feed)
        assertTrue(encoded.startsWith("Basic "))
        assertEquals("讀者:測試:字元", String(java.util.Base64.getDecoder().decode(encoded.substring(6)), Charsets.UTF_8))
        assertTrue(encoded == login.headerFor(feed.toString(), feed.resolve("ArchDuel-13.apk")))
        assertFalse(login.toString().contains(encoded))
        for (target in listOf(feed.resolve("/other/a.apk"), URI("https://example.com/archduel/a.apk"),
                URI("http://momonong.me/archduel/version.json"), feed.resolve("a.apk?q=1"))) {
            assertThrows(IllegalArgumentException::class.java) { login.headerFor(feed.toString(), target) }
        }
        assertThrows(IllegalArgumentException::class.java) { login.headerFor("https://example.com/feed", feed) }
    }

    @Test fun invalidCredentialsNeverBecomeRequestHeaders() {
        for (user in listOf("", " ", "wrong:name", "u\rn")) {
            assertThrows(IllegalArgumentException::class.java) { UpdateLogin.from(user, "x") }
        }
        for (value in listOf("", "x\ny", "x\u0000")) {
            assertThrows(IllegalArgumentException::class.java) { UpdateLogin.from("u", value) }
        }
    }

    @Test fun staleOrTamperedLocalCopiesDoNotQualifyForResume() {
        val file = java.io.File.createTempFile("archduel-verified-", ".apk")
        val hash = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        try {
            file.writeText("abc")
            requireResumable(file, hash, 12, 13)
            assertThrows(IllegalArgumentException::class.java) { requireResumable(file, hash, 13, 13) }
            file.appendText("x")
            assertThrows(java.io.IOException::class.java) { requireResumable(file, hash, 12, 13) }
        } finally {
            file.delete()
        }
    }

    @Test fun streamingVerifierChecksExpectedDigestAndSizeLimit() {
        val body = "abc".toByteArray()
        val hash = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        val output = ByteArrayOutputStream()
        val copied = mutableListOf<Long>()
        copyVerified(body.inputStream(), output, hash, 3) { copied.add(it) }
        assertEquals(listOf(3L), copied)
        assertArrayEquals(body, output.toByteArray())
        assertThrows(java.io.IOException::class.java) {
            copyVerified(body.inputStream(), ByteArrayOutputStream(), "0".repeat(64), 4)
        }
        assertThrows(java.io.IOException::class.java) {
            copyVerified(body.inputStream(), ByteArrayOutputStream(), hash, 2)
        }
    }
}
