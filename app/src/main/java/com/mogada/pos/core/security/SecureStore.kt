package com.mogada.pos.core.security

import android.annotation.SuppressLint
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SecureStore(context: Context) {
    private val preferences = context.getSharedPreferences("pos_vault", Context.MODE_PRIVATE)
    private val key: SecretKey by lazy {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)
            ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                .apply {
                    init(
                        KeyGenParameterSpec.Builder(
                                ALIAS,
                                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                            )
                            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                            .build()
                    )
                }
                .generateKey()
    }

    fun read(name: String): String? {
        val saved = preferences.getString(name, null) ?: return null
        val parts = saved.split(":")
        check(parts.size == 2) {
            "Encrypted storage is damaged. Contact support before clearing application data."
        }
        return Cipher.getInstance("AES/GCM/NoPadding").run {
            init(
                Cipher.DECRYPT_MODE,
                key,
                GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)),
            )
            String(doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), Charsets.UTF_8)
        }
    }

    @SuppressLint("UseKtx") // commit() must report durability before any financial request is sent.
    fun write(name: String, value: String?) {
        val editor = preferences.edit()
        if (value == null) editor.remove(name)
        else {
            val encrypted =
                Cipher.getInstance("AES/GCM/NoPadding").run {
                    init(Cipher.ENCRYPT_MODE, key)
                    Base64.encodeToString(iv, Base64.NO_WRAP) +
                        ":" +
                        Base64.encodeToString(
                            doFinal(value.toByteArray(Charsets.UTF_8)),
                            Base64.NO_WRAP,
                        )
                }
            editor.putString(name, encrypted)
        }
        check(editor.commit()) {
            "Could not persist secure request recovery. No new request was sent."
        }
    }

    private companion object {
        const val ALIAS = "mogada.pos.vault.v1"
    }
}
