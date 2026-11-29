package ph.mabinay.mabigo.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import ph.mabinay.mabigo.core.model.GuestProfile
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Passenger name + mobile (asked once, editable later) and the device UUID sent to
 * `POST /guest/session`. The UUID survives "clear profile" so anti-abuse limits keep working.
 */
@Singleton
class GuestProfileStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    private object Keys {
        val name = stringPreferencesKey("guest_name")
        val mobile = stringPreferencesKey("guest_mobile")
        val privacy = booleanPreferencesKey("guest_privacy_accepted")
        val deviceUuid = stringPreferencesKey("device_uuid")
    }

    /** Null until the passenger has completed the welcome screen. */
    val profile: Flow<GuestProfile?> = dataStore.data.map { prefs ->
        val name = prefs[Keys.name]
        val mobile = prefs[Keys.mobile]
        if (name.isNullOrBlank() || mobile.isNullOrBlank()) {
            null
        } else {
            GuestProfile(name, mobile, prefs[Keys.privacy] ?: false)
        }
    }

    suspend fun save(profile: GuestProfile) {
        dataStore.edit {
            it[Keys.name] = profile.name.trim()
            it[Keys.mobile] = profile.mobile.trim()
            it[Keys.privacy] = profile.privacyAccepted
        }
    }

    suspend fun clearProfile() {
        dataStore.edit {
            it.remove(Keys.name)
            it.remove(Keys.mobile)
            it.remove(Keys.privacy)
        }
    }

    /** Stable random id for this installation; generated on first use. */
    suspend fun deviceUuid(): String {
        dataStore.data.first()[Keys.deviceUuid]?.let { return it }
        var result = ""
        dataStore.edit { prefs ->
            result = prefs[Keys.deviceUuid] ?: UUID.randomUUID().toString().also { prefs[Keys.deviceUuid] = it }
        }
        return result
    }
}
