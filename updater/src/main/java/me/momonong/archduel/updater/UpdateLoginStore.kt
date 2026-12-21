package me.momonong.archduel.updater

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.core.content.edit
import java.net.URI
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Opt-in only. No backup, plaintext preferences, or shared cookie jar. */
class UpdateLoginStore(context: Context) {
    private val prefs = context.getSharedPreferences("archduel_update_access", Context.MODE_PRIVATE)
    val saved get() = prefs.contains(ENTRY)

    fun forget() = prefs.edit { remove(ENTRY) }

    // Both methods that use Android Keystore run on the updater's I/O dispatcher.
    fun save(login: UpdateLogin) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, existingKey() ?: newKey())
        cipher.updateAAD(OFFICIAL_FEED.toByteArray())
        val bytes = login.headerFor(OFFICIAL_FEED, URI.create(OFFICIAL_FEED)).toByteArray()
        try {
            val data = cipher.iv + cipher.doFinal(bytes)
            prefs.edit { putString(ENTRY, Base64.getEncoder().encodeToString(data)) }
        } finally {
            bytes.fill(0)
        }
    }

    fun load(): UpdateLogin? {
        val encoded = prefs.getString(ENTRY, null) ?: return null
        val data = Base64.getDecoder().decode(encoded)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, requireNotNull(existingKey()), GCMParameterSpec(128, data, 0, IV_SIZE))
        cipher.updateAAD(OFFICIAL_FEED.toByteArray())
        val clear = cipher.doFinal(data, IV_SIZE, data.size - IV_SIZE)
        return try { UpdateLogin(String(clear, Charsets.UTF_8)) } finally { clear.fill(0) }
    }

    private fun existingKey(): SecretKey? = KeyStore.getInstance(PROVIDER).run {
        load(null)
        getKey(ALIAS, null) as? SecretKey
    }

    private fun newKey(): SecretKey {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
        val purposes = KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        generator.init(KeyGenParameterSpec.Builder(ALIAS, purposes)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build())
        return generator.generateKey()
    }

    private companion object {
        const val ENTRY = "login_v1"
        const val PROVIDER = "AndroidKeyStore"
        const val ALIAS = "archduel.update.login.1"
        const val IV_SIZE = 12
    }
}
