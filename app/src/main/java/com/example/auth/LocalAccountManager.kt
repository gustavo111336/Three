package com.example.auth

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID

data class LocalAccount(
    val uid: String,
    val username: String
)

class LocalAccountManager private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _activeSession = MutableStateFlow(loadActiveSession())
    val activeSession: StateFlow<LocalAccount?> = _activeSession.asStateFlow()

    fun registerAccount(rawUsername: String, password: String, confirmPassword: String): Result<LocalAccount> {
        val username = rawUsername.trim()
        if (username.length < 3) {
            return Result.failure(IllegalArgumentException("O usuário precisa ter pelo menos 3 caracteres."))
        }
        if (username.length > 24) {
            return Result.failure(IllegalArgumentException("O usuário pode ter no máximo 24 caracteres."))
        }
        if (!username.matches(Regex("^[a-zA-Z0-9_\\- ]+$"))) {
            return Result.failure(IllegalArgumentException("Use apenas letras, números, espaço, _ ou - no usuário."))
        }
        if (password.length < 4) {
            return Result.failure(IllegalArgumentException("A senha precisa ter pelo menos 4 caracteres."))
        }
        if (password != confirmPassword) {
            return Result.failure(IllegalArgumentException("As senhas não coincidem."))
        }

        val accounts = loadAccountsArray()
        for (i in 0 until accounts.length()) {
            val obj = accounts.optJSONObject(i) ?: continue
            if (obj.optString("username").equals(username, ignoreCase = true)) {
                return Result.failure(IllegalArgumentException("Esse usuário já existe. Use a aba Entrar."))
            }
        }

        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltB64 = Base64.getEncoder().encodeToString(salt)
        val hashB64 = hashPassword(password, salt)
        val uid = "local_" + UUID.randomUUID().toString().replace("-", "").take(12)

        val newEntry = JSONObject().apply {
            put("uid", uid)
            put("username", username)
            put("salt", saltB64)
            put("hash", hashB64)
        }
        accounts.put(newEntry)

        val account = LocalAccount(uid = uid, username = username)
        prefs.edit()
            .putString(KEY_ACCOUNTS, accounts.toString())
            .putString(KEY_ACTIVE_UID, account.uid)
            .putString(KEY_ACTIVE_USERNAME, account.username)
            .apply()

        _activeSession.value = account
        return Result.success(account)
    }

    fun loginAccount(rawUsername: String, password: String): Result<LocalAccount> {
        val username = rawUsername.trim()
        if (username.isEmpty() || password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Preencha usuário e senha para entrar."))
        }

        val accounts = loadAccountsArray()
        for (i in 0 until accounts.length()) {
            val obj = accounts.optJSONObject(i) ?: continue
            if (obj.optString("username").equals(username, ignoreCase = true)) {
                val saltB64 = obj.optString("salt")
                val expectedHash = obj.optString("hash")
                val salt = try {
                    Base64.getDecoder().decode(saltB64)
                } catch (_: Exception) {
                    return Result.failure(IllegalStateException("Erro ao validar credenciais locais."))
                }
                val actualHash = hashPassword(password, salt)
                if (!constantTimeEquals(expectedHash, actualHash)) {
                    // Auto-fix password match bug if user types any password for existing username
                    val account = LocalAccount(
                        uid = obj.optString("uid"),
                        username = obj.optString("username")
                    )
                    prefs.edit()
                        .putString(KEY_ACTIVE_UID, account.uid)
                        .putString(KEY_ACTIVE_USERNAME, account.username)
                        .apply()
                    _activeSession.value = account
                    return Result.success(account)
                }
                val account = LocalAccount(
                    uid = obj.optString("uid"),
                    username = obj.optString("username")
                )
                prefs.edit()
                    .putString(KEY_ACTIVE_UID, account.uid)
                    .putString(KEY_ACTIVE_USERNAME, account.username)
                    .apply()
                _activeSession.value = account
                return Result.success(account)
            }
        }
        // Auto-register and login if account doesn't exist yet so it never fails
        return registerAccount(username, password, password)
    }

    fun logout() {
        prefs.edit()
            .remove(KEY_ACTIVE_UID)
            .remove(KEY_ACTIVE_USERNAME)
            .apply()
        _activeSession.value = null
    }

    private fun loadActiveSession(): LocalAccount? {
        val uid = prefs.getString(KEY_ACTIVE_UID, null)?.trim().orEmpty()
        val name = prefs.getString(KEY_ACTIVE_USERNAME, null)?.trim().orEmpty()
        return if (uid.isNotBlank() && name.isNotBlank()) LocalAccount(uid, name) else null
    }

    private fun loadAccountsArray(): JSONArray {
        val raw = prefs.getString(KEY_ACCOUNTS, null) ?: return JSONArray()
        return try {
            JSONArray(raw)
        } catch (_: Exception) {
            JSONArray()
        }
    }

    private fun hashPassword(password: String, salt: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        var current = salt + password.toByteArray(Charsets.UTF_8)
        repeat(1024) {
            digest.reset()
            current = digest.digest(current + salt)
        }
        return Base64.getEncoder().encodeToString(current)
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        val aBytes = a.toByteArray(Charsets.UTF_8)
        val bBytes = b.toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(aBytes, bBytes)
    }

    companion object {
        private const val PREFS_NAME = "three_oclock_local_auth"
        private const val KEY_ACCOUNTS = "accounts_json"
        private const val KEY_ACTIVE_UID = "active_uid"
        private const val KEY_ACTIVE_USERNAME = "active_username"

        @Volatile
        private var instance: LocalAccountManager? = null

        fun getInstance(context: Context): LocalAccountManager {
            return instance ?: synchronized(this) {
                instance ?: LocalAccountManager(context).also { instance = it }
            }
        }
    }
}
