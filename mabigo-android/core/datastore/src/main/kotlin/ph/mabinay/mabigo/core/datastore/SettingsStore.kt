package ph.mabinay.mabigo.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ph.mabinay.mabigo.core.model.AppSettings
import javax.inject.Inject
import javax.inject.Singleton

/** Small local preferences shared by both apps. */
@Singleton
class SettingsStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    private object Keys {
        val onboardingComplete = booleanPreferencesKey("onboarding_complete")
        val batteryGuideShown = booleanPreferencesKey("battery_guide_shown")
        val keepScreenOn = booleanPreferencesKey("keep_screen_on_trip")
    }

    val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            onboardingComplete = prefs[Keys.onboardingComplete] ?: false,
            batteryGuideShown = prefs[Keys.batteryGuideShown] ?: false,
            keepScreenOnDuringTrip = prefs[Keys.keepScreenOn] ?: true,
        )
    }

    suspend fun setOnboardingComplete(done: Boolean) = dataStore.edit { it[Keys.onboardingComplete] = done }

    suspend fun setBatteryGuideShown(shown: Boolean) = dataStore.edit { it[Keys.batteryGuideShown] = shown }

    suspend fun setKeepScreenOnDuringTrip(enabled: Boolean) = dataStore.edit { it[Keys.keepScreenOn] = enabled }
}
