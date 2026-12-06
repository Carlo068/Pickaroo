package com.example.pikaroo.ui.auth.data

import android.content.Context
import com.example.pikaroo.common.preferences.KeystoreStringStore
import com.example.pikaroo.common.preferences.PreferencesStringStore
import com.example.pikaroo.common.preferences.StringStore
import com.example.pikaroo.common.preferences.DurableStringStore
import com.example.pikaroo.ui.auth.model.LoginResponse
import com.example.pikaroo.ui.auth.model.RoleAssignment
import com.example.pikaroo.ui.auth.model.RoleMode
import com.example.pikaroo.ui.auth.model.UserDto
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

data class Session(
    val accessToken: String,
    val refreshToken: String,
    val user: UserDto,
    val roles: List<RoleAssignment>,
    val permissions: Set<String>,
    val biometricGated: Boolean = false
)

/**
 * Sesión del usuario: tokens, datos, roles, permisos y modo activo. Se guarda en [StringStore]
 * (SharedPreferences cifrado con una clave no exportable de Android Keystore).
 */
class SessionRepository(private val storage: StringStore) {

    private val gson = Gson()
    private var cached: Session? = null
    private var biometricRevocationToken: String? = null
    private var cacheLoaded = false

    @Synchronized
    fun save(response: LoginResponse) {
        storage.put(KEY_ACCESS, response.access)
        storage.put(KEY_REFRESH, response.refresh)
        removeDurably(KEY_BIOMETRIC_MODE)
        storage.put(KEY_USER, gson.toJson(response.user))
        storage.put(KEY_ROLES, gson.toJson(response.roles))
        storage.put(KEY_PERMISSIONS, gson.toJson(response.permissions))
        storage.remove(KEY_MODE)
        biometricRevocationToken = null
        cached = Session(
            response.access,
            response.refresh,
            response.user,
            response.roles,
            response.permissions.toSet(),
            biometricGated = false
        )
        cacheLoaded = true
    }

    /** Persists an authenticated session without a refresh-token copy outside the biometric vault. */
    @Synchronized
    fun saveBiometricSession(response: LoginResponse) {
        storage.put(KEY_ACCESS, response.access)
        removeDurably(KEY_REFRESH)
        putDurably(KEY_BIOMETRIC_MODE, "true")
        storage.put(KEY_USER, gson.toJson(response.user))
        storage.put(KEY_ROLES, gson.toJson(response.roles))
        storage.put(KEY_PERMISSIONS, gson.toJson(response.permissions))
        storage.remove(KEY_MODE)
        biometricRevocationToken = response.refresh
        cached = Session(
            response.access,
            "",
            response.user,
            response.roles,
            response.permissions.toSet(),
            biometricGated = true
        )
        cacheLoaded = true
    }

    /** Removes the ordinary refresh-token copy only after biometric ciphertext has been persisted. */
    @Synchronized
    fun protectCurrentRefreshToken() {
        val current = session() ?: return
        require(current.refreshToken.isNotBlank()) { "The current session has no refresh token to protect" }
        biometricRevocationToken = current.refreshToken
        removeDurably(KEY_REFRESH)
        putDurably(KEY_BIOMETRIC_MODE, "true")
        cached = current.copy(refreshToken = "", biometricGated = true)
        cacheLoaded = true
    }

    /** Moves a biometric-gated refresh token back into the encrypted session store when biometrics are disabled. */
    @Synchronized
    fun restoreRefreshTokenAfterBiometricDisable(refresh: String) {
        require(refresh.isNotBlank()) { "Refresh token must not be blank" }
        val current = session() ?: error("There is no active session to update")
        require(current.biometricGated) { "The active session is not protected by biometrics" }

        // Persist the replacement before removing the gate. A failed write leaves the original
        // biometric session usable and never leaves the session without a refresh credential.
        putDurably(KEY_REFRESH, refresh)
        removeDurably(KEY_BIOMETRIC_MODE)
        biometricRevocationToken = null
        cached = current.copy(refreshToken = refresh, biometricGated = false)
        cacheLoaded = true
    }

    @Synchronized
    fun updateTokens(access: String, refresh: String) {
        val current = session() ?: return
        storage.put(KEY_ACCESS, access)
        if (current.biometricGated || current.refreshToken.isBlank()) {
            storage.remove(KEY_REFRESH)
        } else {
            storage.put(KEY_REFRESH, refresh)
        }
        cacheLoaded = false
    }

    @Synchronized
    fun clear() {
        ALL_KEYS.forEach { key ->
            runCatching { removeDurably(key) }
                .onFailure { runCatching { storage.remove(key) } }
        }
        biometricRevocationToken = null
        cached = null
        cacheLoaded = true
    }

    @Synchronized
    fun session(): Session? {
        if (!cacheLoaded) {
            cached = read()
            cacheLoaded = true
        }
        return cached
    }

    fun isLoggedIn(): Boolean = session() != null

    fun accessToken(): String = session()?.accessToken.orEmpty()
    fun refreshToken(): String = session()?.takeUnless { it.biometricGated }?.refreshToken.orEmpty()
    @Synchronized
    fun revocationRefreshToken(): String = session()?.let { current ->
        if (current.biometricGated) biometricRevocationToken.orEmpty() else current.refreshToken
    }.orEmpty()
    fun userId(): String = session()?.user?.id.orEmpty()
    fun roles(): List<RoleAssignment> = session()?.roles.orEmpty()

    fun can(permission: String): Boolean = session()?.permissions?.contains(permission) == true

    /** Solo lee el contenido del token; la firma la verifica el servidor. Sin token válido cuenta como vencido. */
    fun isAccessTokenExpired(nowSeconds: Long = System.currentTimeMillis() / 1000): Boolean =
        JwtPayload.decode(accessToken())?.isExpired(nowSeconds) ?: true

    fun availableModes(): List<RoleMode> =
        roles().mapNotNull { RoleMode.of(it.role) }.distinct().sortedBy { it.ordinal }

    fun activeMode(): RoleMode? {
        val available = availableModes()
        val saved = storage.get(KEY_MODE)?.let { name -> RoleMode.entries.firstOrNull { it.name == name } }
        return saved?.takeIf { it in available } ?: available.firstOrNull()
    }

    @Synchronized
    fun setActiveMode(mode: RoleMode) {
        require(mode in availableModes()) { "The user has no role for mode $mode" }
        storage.put(KEY_MODE, mode.name)
    }

    private fun read(): Session? {
        val access = storage.get(KEY_ACCESS) ?: return null
        val biometricMode = storage.get(KEY_BIOMETRIC_MODE) == "true"
        val refresh = storage.get(KEY_REFRESH).orEmpty()
        if (refresh.isBlank() && !biometricMode) return null
        return try {
            Session(
                accessToken = access,
                refreshToken = refresh,
                user = gson.fromJson(storage.get(KEY_USER), UserDto::class.java)!!,
                roles = gson.fromJson<List<RoleAssignment>>(storage.get(KEY_ROLES), rolesType)!!,
                permissions = gson.fromJson<List<String>>(storage.get(KEY_PERMISSIONS), permissionsType)!!.toSet(),
                biometricGated = biometricMode
            )
        } catch (_: Exception) {
            ALL_KEYS.forEach(::removeDurably)
            null
        }
    }

    private fun putDurably(key: String, value: String) {
        (storage as? DurableStringStore)?.putDurably(key, value) ?: storage.put(key, value)
    }

    private fun removeDurably(key: String) {
        (storage as? DurableStringStore)?.removeDurably(key) ?: storage.remove(key)
    }

    companion object {
        private const val KEY_ACCESS = "session_access"
        private const val KEY_REFRESH = "session_refresh"
        private const val KEY_BIOMETRIC_MODE = "session_biometric_mode"
        private const val KEY_USER = "session_user"
        private const val KEY_ROLES = "session_roles"
        private const val KEY_PERMISSIONS = "session_permissions"
        private const val KEY_MODE = "session_mode"
        private val ALL_KEYS = listOf(KEY_ACCESS, KEY_REFRESH, KEY_BIOMETRIC_MODE, KEY_USER, KEY_ROLES, KEY_PERMISSIONS, KEY_MODE)

        private val rolesType = object : TypeToken<List<RoleAssignment>>() {}.type
        private val permissionsType = object : TypeToken<List<String>>() {}.type

        fun create(context: Context): SessionRepository {
            val secure = KeystoreStringStore(context)
            val legacy = PreferencesStringStore(context)
            if (secure.get(KEY_ACCESS) == null) {
                ALL_KEYS.forEach { key -> legacy.get(key)?.let { secure.put(key, it) } }
            }
            ALL_KEYS.forEach(legacy::remove)
            return SessionRepository(secure)
        }
    }
}
