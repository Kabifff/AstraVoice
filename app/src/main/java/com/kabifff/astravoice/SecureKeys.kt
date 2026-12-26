package com.kabifff.astravoice
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SecureKeys(context: Context) {
 private val prefs = context.getSharedPreferences("secrets", Context.MODE_PRIVATE)
 private val alias = "astravoice_aes_v1"
 private fun key(): SecretKey {
  val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
  (ks.getKey(alias, null) as? SecretKey)?.let { return it }
  return KeyGenerator.getInstance("AES", "AndroidKeyStore").apply {
   init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
  }.generateKey()
 }
 fun put(provider: String, secret: String) {
  if (secret.isBlank()) { prefs.edit().remove(provider).apply(); return }
  val cipher = Cipher.getInstance("AES/GCM/NoPadding")
  cipher.init(Cipher.ENCRYPT_MODE, key())
  prefs.edit().putString(provider, Base64.encodeToString(cipher.iv + cipher.doFinal(secret.toByteArray()), Base64.NO_WRAP)).apply()
 }
 fun get(provider: String): String? {
  return try {
   val raw = Base64.decode(prefs.getString(provider, null) ?: return null, Base64.NO_WRAP)
   val cipher = Cipher.getInstance("AES/GCM/NoPadding")
   cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, raw.copyOfRange(0, 12)))
   String(cipher.doFinal(raw.copyOfRange(12, raw.size)))
  } catch (_: Exception) { null }
 }
 fun exists(provider: String) = prefs.contains(provider)
}
