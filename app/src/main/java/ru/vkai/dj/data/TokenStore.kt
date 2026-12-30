package ru.vkai.dj.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class TemporaryPlaylistRef(val ownerId: Long, val playlistId: Long)

class TokenStore(context: Context) {
    private val prefs = context.getSharedPreferences("vk_ai_dj_secure", Context.MODE_PRIVATE)
    private val alias = "vk_ai_dj_token_key"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    fun save(token: String) {
        require(token.isNotBlank())
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(token.trim().toByteArray(Charsets.UTF_8))
        prefs.edit().putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString("data", Base64.encodeToString(encrypted, Base64.NO_WRAP)).apply()
    }

    fun read(): String? {
        val iv = prefs.getString("iv", null) ?: return null
        val data = prefs.getString("data", null) ?: return null
        return runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
            String(cipher.doFinal(Base64.decode(data, Base64.NO_WRAP)), Charsets.UTF_8)
        }.getOrNull()
    }

    fun saveTemporaryPlaylist(ownerId: Long, playlistId: Long) {
        prefs.edit().putLong("temporary_playlist_owner", ownerId).putLong("temporary_playlist_id", playlistId).apply()
    }

    fun readTemporaryPlaylist(): TemporaryPlaylistRef? {
        val owner = prefs.getLong("temporary_playlist_owner", 0L)
        val playlist = prefs.getLong("temporary_playlist_id", 0L)
        return if (owner > 0 && playlist > 0) TemporaryPlaylistRef(owner, playlist) else null
    }

    fun clearTemporaryPlaylist() {
        prefs.edit().remove("temporary_playlist_owner").remove("temporary_playlist_id").apply()
    }

    fun clear() {
        // Preserve the temporary playlist reference so it can still be cleaned up after reconnecting.
        prefs.edit().remove("iv").remove("data").apply()
    }
}
