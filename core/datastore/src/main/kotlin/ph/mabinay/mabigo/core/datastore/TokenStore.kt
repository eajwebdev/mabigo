package ph.mabinay.mabigo.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sanctum bearer token (guest token in the passenger app, driver token in the driver app).
 *
 * [currentToken] is safe to call from OkHttp threads: the value is cached in memory after
 * the first read and kept in sync by [save] / [clear].
 */
@Singleton
class TokenStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    private val key = stringPreferencesKey("auth_token")

    @Volatile private var cache: CachedToken? = null

    val token: Flow<String?> = dataStore.data.map { it[key] }.distinctUntilChanged()

    val isSignedIn: Flow<Boolean> = token.map { !it.isNullOrBlank() }

    suspend fun save(token: String) {
        dataStore.edit { it[key] = token }
        cache = CachedToken(token)
    }

    suspend fun clear() {
        dataStore.edit { it.remove(key) }
        cache = CachedToken(null)
    }

    /** Blocking read for interceptors / authorizers (never call on the main thread). */
    fun currentToken(): String? {
        cache?.let { return it.value }
        val value = runBlocking { dataStore.data.first()[key] }
        cache = CachedToken(value)
        return value
    }

    private data class CachedToken(val value: String?)
}
