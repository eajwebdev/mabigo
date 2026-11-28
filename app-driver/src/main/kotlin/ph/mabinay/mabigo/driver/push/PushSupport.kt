package ph.mabinay.mabigo.driver.push

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await

/**
 * Firebase Cloud Messaging is optional until `app-driver/google-services.json` exists.
 * Every FCM call must go through here so the app runs without Firebase.
 */
object PushSupport {
    fun isConfigured(context: Context): Boolean = FirebaseApp.getApps(context).isNotEmpty()

    /** FCM registration token, or null when Firebase is not configured / unavailable. */
    // TODO(push phase): getToken() is deprecated in firebase-messaging 25; switch to its replacement.
    @Suppress("DEPRECATION")
    suspend fun token(context: Context): String? {
        if (!isConfigured(context)) return null
        return runCatching { FirebaseMessaging.getInstance().token.await() }.getOrNull()
    }
}
