package ai.cosmic.toolkit.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** AES-GCM credentials encrypted with a non-exportable Android Keystore key. */
class SecretStore(context: Context) {
    private val prefs = context.getSharedPreferences("provider-secrets", Context.MODE_PRIVATE)
    private val alias = "cosmic-provider-key-v1"

    fun save(providerId: String, secret: String) {
        require(secret.isNotBlank()) { "API key is required." }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val ciphertext = cipher.doFinal(secret.toByteArray(Charsets.UTF_8))
        val packed = cipher.iv + ciphertext
        check(prefs.edit().putString(providerId, Base64.encodeToString(packed, Base64.NO_WRAP)).commit()) {
            "Could not save the encrypted provider credential."
        }
    }

    fun read(providerId: String): String? {
        val packed = prefs.getString(providerId, null)?.let { Base64.decode(it, Base64.NO_WRAP) } ?: return null
        require(packed.size > 12) { "Stored credential is damaged. Reconnect the provider." }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, packed.copyOfRange(0, 12)))
        return cipher.doFinal(packed.copyOfRange(12, packed.size)).toString(Charsets.UTF_8)
    }

    fun delete(providerId: String) { prefs.edit().remove(providerId).commit() }
    fun has(providerId: String): Boolean = prefs.contains(providerId)

    private fun getOrCreateKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(
            alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return generator.generateKey()
    }
}
