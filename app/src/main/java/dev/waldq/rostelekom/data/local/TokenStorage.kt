package dev.waldq.rostelekom.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore

import java.io.IOException
import java.util.Base64

import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private val Context.tokenDataStore by preferencesDataStore(name = "tokens")

class TokenStorage(private val context: Context) {

    private companion object {
        val ACCESS = stringPreferencesKey("access_token")
        val REFRESH = stringPreferencesKey("refresh_token")
    }

    suspend fun save(accessToken: String, refreshToken: String) {
        context.tokenDataStore.edit { prefs ->
            prefs[ACCESS] = accessToken
            prefs[REFRESH] = refreshToken
        }
    }

    suspend fun getAccessToken(): String? = context.tokenDataStore.data.first()[ACCESS]

    internal val accessTokenClaims = context.tokenDataStore.data
        .map { prefs -> parseAccessTokenClaims(prefs[ACCESS]) }
        .catch { err ->
            if (err !is IOException) throw err
            emit(AccessTokenClaims())
        }
        .distinctUntilChanged()


    suspend fun clear() {
        context.tokenDataStore.edit { it.clear() }
    }

    suspend fun getRefreshToken(): String? {
        return context.tokenDataStore.data.first()[REFRESH]
    }
}

@Serializable
internal data class AccessTokenClaims(
    val sub: String? = null,
    val roles: Set<String> = emptySet(),
) {
    val isRoot: Boolean
        get() = "ROOT" in roles

    val canOpenAdmin: Boolean
        get() = !sub.isNullOrBlank() && (isRoot || "ADMIN" in roles)
}

private val claimsJson = Json { ignoreUnknownKeys = true }

// Эти данные управляют отображением UI. Доступ подтверждает сервер.
private fun parseAccessTokenClaims(token: String?): AccessTokenClaims {
    val parts = token?.split('.', limit = 4) ?: return AccessTokenClaims()
    if (parts.size != 3 || parts.any { it.isBlank() }) return AccessTokenClaims()

    return try {
        val payload = Base64.getUrlDecoder().decode(parts[1]).toString(Charsets.UTF_8)
        val claims = claimsJson.decodeFromString<AccessTokenClaims>(payload)
        claims.copy(roles = claims.roles.map { it.removePrefix("ROLE_") }.toSet())
    } catch (_: SerializationException) {
        AccessTokenClaims()
    } catch (_: IllegalArgumentException) {
        AccessTokenClaims()
    }
}
