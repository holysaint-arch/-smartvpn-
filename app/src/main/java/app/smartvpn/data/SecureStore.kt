package app.smartvpn.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts small texts (the saved servers, the hotspot password) with a key that lives in the Android Keystore.
 * The key never leaves the phone's secure hardware or system keystore, so the stored text is unreadable
 * if someone copies the app's files.
 *
 * Both functions return null instead of throwing when something is wrong, and callers then keep working with
 * the data they already have, so a Keystore problem can never lose a user's servers.
 */
object SecureStore {
    private const val ALIAS = "eternal_data_key_v1"
    private const val PREFIX = "enc1:"
    private const val PROVIDER = "AndroidKeyStore"

    private fun key(): SecretKey? = try {
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey) ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
        }.generateKey()
    } catch (e: Exception) {
        null
    }

    /** "enc1:<iv>:<ciphertext>" (Base64), or null when encryption is not possible right now. */
    fun encrypt(plain: String): String? {
        val k = key() ?: return null
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, k)
            val iv = cipher.iv
            val data = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            PREFIX + Base64.encodeToString(iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(data, Base64.NO_WRAP)
        } catch (e: Exception) {
            null
        }
    }

    /** The original text, or null when [stored] is not ours, was changed, or the key is gone. */
    fun decrypt(stored: String): String? {
        if (!stored.startsWith(PREFIX)) return null
        val k = key() ?: return null
        return try {
            val parts = stored.removePrefix(PREFIX).split(":")
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val data = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, k, GCMParameterSpec(128, iv))
            String(cipher.doFinal(data), Charsets.UTF_8)
        } catch (e: Exception) {
            null
        }
    }
}
