package ph.mabinay.mabigo.core.model

/**
 * Runtime configuration of one MabiGo app build. Each app module provides it through Hilt
 * from its BuildConfig (filled by the Secrets Gradle Plugin from local.properties).
 */
data class MabiGoEnvironment(
    val app: AppVariant,
    val versionName: String,
    val versionCode: Int,
    val isDebug: Boolean,
    /** Base URL of the Laravel API, always ending with `/api/v1/`. */
    val apiBaseUrl: String,
    val reverb: ReverbConfig,
) {
    init {
        require(apiBaseUrl.endsWith("/")) { "apiBaseUrl must end with '/': $apiBaseUrl" }
    }
}

/** Laravel Reverb (Pusher protocol) connection settings. */
data class ReverbConfig(
    val host: String,
    val port: Int,
    val useTls: Boolean,
    val appKey: String,
) {
    val isConfigured: Boolean get() = appKey.isNotBlank() && host.isNotBlank()

    /** Human readable endpoint for diagnostics, e.g. `ws://10.0.2.2:8080`. */
    val endpointLabel: String get() = "${if (useTls) "wss" else "ws"}://$host:$port"
}

enum class AppVariant(val wireName: String) {
    Passenger("passenger"),
    Driver("driver"),
}
