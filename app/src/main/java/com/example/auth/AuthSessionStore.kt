package com.example.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.liskovsoft.mediaserviceinterfaces.data.AccountInfo
import com.liskovsoft.mediaserviceinterfaces.data.AuthSession
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface AuthSessionStore {
  fun load(): AuthSession?
  fun save(session: AuthSession)
  fun clear()
}

/**
 * Persists OAuth sessions in MODE_PRIVATE SharedPreferences encrypted with Android Keystore AES/GCM.
 * Never logs token values. Excluded from cloud backup via backup_rules.xml and data_extraction_rules.xml.
 */
class AndroidAuthSessionStore(context: Context) : AuthSessionStore {
  private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  override fun load(): AuthSession? {
    val encoded = prefs.getString(KEY_SESSION_BLOB, null) ?: return null
    val json = decrypt(encoded) ?: return null
    return decodeSession(json)
  }

  override fun save(session: AuthSession) {
    val json = encodeSession(session)
    val encrypted = encrypt(json) ?: return
    prefs.edit().putString(KEY_SESSION_BLOB, encrypted).apply()
  }

  override fun clear() {
    prefs.edit().remove(KEY_SESSION_BLOB).apply()
  }

  private fun getOrCreateKey(): SecretKey? {
    return runCatching {
      val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
      val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
      if (existing != null) return existing
      val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
      val spec = KeyGenParameterSpec.Builder(
        KEY_ALIAS,
        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
      )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .build()
      keyGen.init(spec)
      keyGen.generateKey()
    }.getOrNull()
  }

  private fun encrypt(plainText: String): String? {
    val key = getOrCreateKey() ?: return null
    return runCatching {
      val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
      cipher.init(Cipher.ENCRYPT_MODE, key)
      val iv = cipher.iv
      val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
      val combined = ByteArray(1 + iv.size + cipherBytes.size)
      combined[0] = iv.size.toByte()
      System.arraycopy(iv, 0, combined, 1, iv.size)
      System.arraycopy(cipherBytes, 0, combined, 1 + iv.size, cipherBytes.size)
      Base64.encodeToString(combined, Base64.NO_WRAP)
    }.getOrNull()
  }

  private fun decrypt(encoded: String): String? {
    val key = getOrCreateKey() ?: return null
    return runCatching {
      val combined = Base64.decode(encoded, Base64.NO_WRAP)
      if (combined.size < 2) return null
      val ivLen = combined[0].toInt() and 0xFF
      if (combined.size <= 1 + ivLen) return null
      val iv = combined.copyOfRange(1, 1 + ivLen)
      val cipherBytes = combined.copyOfRange(1 + ivLen, combined.size)
      val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
      cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
      String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
    }.getOrNull()
  }

  companion object {
    const val PREFS_NAME = "newtube_auth_session"
    private const val KEY_SESSION_BLOB = "session_blob_v1"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "newtube_oauth_session_key_v1"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    internal fun encodeSession(session: AuthSession): String {
      val obj = JSONObject()
      obj.put("accessToken", session.accessToken)
      obj.put("refreshToken", session.refreshToken)
      obj.put("expiresAtMs", session.expiresAtMs)
      obj.put("grantedScope", session.grantedScope)
      obj.put("reauthRequired", session.isReauthRequired)
      session.accountInfo?.let { info ->
        val acct = JSONObject()
        acct.put("id", info.accountId)
        acct.put("name", info.displayName)
        acct.put("email", info.email)
        acct.put("avatar", info.avatarUrl)
        obj.put("account", acct)
      }
      return obj.toString()
    }

    internal fun decodeSession(json: String): AuthSession? {
      return runCatching {
        val obj = JSONObject(json)
        val accessToken = obj.optString("accessToken", "")
        val refreshToken = obj.optString("refreshToken", "")
        val grantedScope = obj.optString("grantedScope", "")
        val reauthRequired = obj.optBoolean("reauthRequired", false)
        val expiresAtMs = obj.optLong("expiresAtMs", 0L)
        val acctObj = obj.optJSONObject("account")
        val account = acctObj?.let {
          AccountInfo(
            it.optString("id", ""),
            it.optString("name", ""),
            it.optString("email", ""),
            it.optString("avatar", ""),
          )
        }
        val hasTokens = accessToken.isNotEmpty() || refreshToken.isNotEmpty()
        if (!hasTokens && !(reauthRequired && account != null)) {
          return null
        }
        AuthSession(accessToken, refreshToken, expiresAtMs, account, grantedScope, reauthRequired)
      }.getOrNull()
    }
  }
}
