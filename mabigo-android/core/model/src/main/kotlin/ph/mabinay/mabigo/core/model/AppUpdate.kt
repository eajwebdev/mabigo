package ph.mabinay.mabigo.core.model

/** Newest published APK of one app (Admin > App Updates), from `GET /config` `app_versions`. */
data class AppUpdateInfo(
    val latestVersionCode: Int,
    val latestVersionName: String,
    /** Apps below this versionCode must update before they can be used (0 = none). */
    val minVersionCode: Int,
    val downloadUrl: String,
    val notes: String? = null,
)

sealed interface AppUpdateStatus {
    data object UpToDate : AppUpdateStatus

    /** A newer version exists; the user may continue. */
    data class Available(val info: AppUpdateInfo) : AppUpdateStatus

    /** The app may not be used until it is updated. */
    data class Required(val versionName: String?, val downloadUrl: String, val notes: String?) : AppUpdateStatus
}

object AppUpdateCheck {
    /**
     * @param forcedDownloadUrl set when the API answered 426 UPDATE_REQUIRED (the server's own
     *   check, in case the config was not refreshed yet); "" when that answer had no link.
     * @param fallbackDownloadUrl the public download page, used when nothing better is known.
     */
    fun status(
        info: AppUpdateInfo?,
        currentVersionCode: Int,
        forcedDownloadUrl: String? = null,
        fallbackDownloadUrl: String = "",
    ): AppUpdateStatus = when {
        info != null && currentVersionCode < info.minVersionCode ->
            AppUpdateStatus.Required(info.latestVersionName, info.downloadUrl, info.notes)
        forcedDownloadUrl != null ->
            AppUpdateStatus.Required(info?.latestVersionName, forcedDownloadUrl.ifBlank { info?.downloadUrl ?: fallbackDownloadUrl }, info?.notes)
        info != null && currentVersionCode < info.latestVersionCode -> AppUpdateStatus.Available(info)
        else -> AppUpdateStatus.UpToDate
    }

    /** `https://site/api/v1/` -> `https://site/download/driver` */
    fun downloadPage(apiBaseUrl: String, app: AppVariant): String =
        apiBaseUrl.substringBefore("/api/v1").trimEnd('/') + "/download/" + app.wireName
}
