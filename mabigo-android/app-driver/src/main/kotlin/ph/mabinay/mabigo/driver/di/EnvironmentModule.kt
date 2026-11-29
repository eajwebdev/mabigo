package ph.mabinay.mabigo.driver.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import ph.mabinay.mabigo.driver.BuildConfig
import ph.mabinay.mabigo.core.model.AppVariant
import ph.mabinay.mabigo.core.model.MabiGoEnvironment
import ph.mabinay.mabigo.core.model.ReverbConfig
import javax.inject.Singleton

/**
 * Debug: local Laravel (10.0.2.2) from local.properties.
 * Release: production placeholders from local.defaults.properties (TLS on 443).
 */
@Module
@InstallIn(SingletonComponent::class)
object EnvironmentModule {
    @Provides
    @Singleton
    fun provideEnvironment(): MabiGoEnvironment = if (BuildConfig.DEBUG) {
        MabiGoEnvironment(
            app = AppVariant.Driver,
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            isDebug = true,
            apiBaseUrl = BuildConfig.MABIGO_API_BASE_URL.withTrailingSlash(),
            reverb = ReverbConfig(
                host = BuildConfig.REVERB_HOST,
                port = BuildConfig.REVERB_PORT.toIntOrNull() ?: 8080,
                useTls = BuildConfig.REVERB_USE_TLS.toBoolean(),
                appKey = BuildConfig.REVERB_APP_KEY,
            ),
        )
    } else {
        MabiGoEnvironment(
            app = AppVariant.Driver,
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            isDebug = false,
            // TODO(release): real production URL + Reverb host/key (MABIGO_RELEASE_* / REVERB_RELEASE_* keys).
            apiBaseUrl = BuildConfig.MABIGO_RELEASE_API_BASE_URL.withTrailingSlash(),
            reverb = ReverbConfig(
                host = BuildConfig.REVERB_RELEASE_HOST,
                port = 443,
                useTls = true,
                appKey = BuildConfig.REVERB_RELEASE_APP_KEY,
            ),
        )
    }

    private fun String.withTrailingSlash() = if (endsWith("/")) this else "$this/"
}
