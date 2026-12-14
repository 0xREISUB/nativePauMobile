package com.kampus.pau.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.suspendCancellableCoroutine
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.coroutines.resume

/**
 * Kullanıcı adı + şifreyi Android Keystore'daki bir AES anahtarıyla şifreler.
 * Anahtar her kullanımda parmak izi (BIOMETRIC_STRONG) ister; yeni parmak izi
 * eklenirse anahtar geçersizleşir ve şifre yeniden istenir.
 */
class CredentialVault(ctx: Context) {
    private val prefs = ctx.applicationContext.getSharedPreferences("vault", Context.MODE_PRIVATE)
    private val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    val hasCredentials: Boolean get() = prefs.contains("ct") && prefs.contains("iv") && keyStore.containsAlias(ALIAS)
    val username: String? get() = prefs.getString("user", null)

    private fun key(): SecretKey {
        (keyStore.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
            .setInvalidatedByBiometricEnrollment(true)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(spec); generateKey()
        }
    }

    fun encryptCipher(): Cipher? = try {
        Cipher.getInstance(TRANSFORM).apply { init(Cipher.ENCRYPT_MODE, key()) }
    } catch (e: KeyPermanentlyInvalidatedException) {
        keyStore.deleteEntry(ALIAS)
        Cipher.getInstance(TRANSFORM).apply { init(Cipher.ENCRYPT_MODE, key()) }
    }

    /** null: kayıt yok ya da parmak izleri değiştiği için anahtar geçersiz (kayıt silinir). */
    fun decryptCipher(): Cipher? {
        val iv = prefs.getString("iv", null)?.let { Base64.decode(it, Base64.NO_WRAP) } ?: return null
        return try {
            Cipher.getInstance(TRANSFORM).apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv)) }
        } catch (e: KeyPermanentlyInvalidatedException) {
            clear(); null
        }
    }

    fun save(cipher: Cipher, user: String, password: String) {
        val ct = cipher.doFinal(password.toByteArray(Charsets.UTF_8))
        prefs.edit()
            .putString("user", user)
            .putString("ct", Base64.encodeToString(ct, Base64.NO_WRAP))
            .putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .apply()
    }

    fun decrypt(cipher: Cipher): String? {
        val ct = prefs.getString("ct", null)?.let { Base64.decode(it, Base64.NO_WRAP) } ?: return null
        return runCatching { String(cipher.doFinal(ct), Charsets.UTF_8) }.getOrNull()
    }

    fun clear() {
        prefs.edit().clear().apply()
        runCatching { keyStore.deleteEntry(ALIAS) }
    }

    companion object {
        private const val ALIAS = "kampus_credentials"
        private const val TRANSFORM = "AES/GCM/NoPadding"

        fun canUseBiometric(ctx: Context): Boolean =
            BiometricManager.from(ctx).canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS
    }
}

sealed interface BioResult {
    data class Ok(val cipher: Cipher) : BioResult
    data object Cancelled : BioResult
    data class Failed(val message: String) : BioResult
}

suspend fun FragmentActivity.authenticate(cipher: Cipher, title: String, subtitle: String? = null): BioResult =
    suspendCancellableCoroutine { cont ->
        val prompt = BiometricPrompt(this, mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                val c = result.cryptoObject?.cipher
                if (cont.isActive) cont.resume(if (c != null) BioResult.Ok(c) else BioResult.Failed("Şifreleme nesnesi alınamadı"))
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (!cont.isActive) return
                val cancelled = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    errorCode == BiometricPrompt.ERROR_CANCELED
                cont.resume(if (cancelled) BioResult.Cancelled else BioResult.Failed(errString.toString()))
            }
        })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .apply { if (subtitle != null) setSubtitle(subtitle) }
            .setNegativeButtonText("İptal")
            .setAllowedAuthenticators(BIOMETRIC_STRONG)
            .build()
        prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
        cont.invokeOnCancellation { runCatching { prompt.cancelAuthentication() } }
    }
