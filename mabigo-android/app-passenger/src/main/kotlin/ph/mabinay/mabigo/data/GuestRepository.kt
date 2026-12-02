package ph.mabinay.mabigo.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import ph.mabinay.mabigo.core.database.dao.BarangayDao
import ph.mabinay.mabigo.core.database.dao.PlaceDao
import ph.mabinay.mabigo.core.datastore.GuestProfileStore
import ph.mabinay.mabigo.core.datastore.SettingsStore
import ph.mabinay.mabigo.core.datastore.TokenStore
import ph.mabinay.mabigo.core.model.GuestProfile
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.MabiGoApi
import ph.mabinay.mabigo.core.network.map
import ph.mabinay.mabigo.core.network.model.FcmTokenRequest
import ph.mabinay.mabigo.core.network.model.GoogleProfileDto
import ph.mabinay.mabigo.core.network.model.GoogleTokenRequest
import ph.mabinay.mabigo.core.network.model.GuestProfileRequest
import ph.mabinay.mabigo.core.network.model.GuestSessionRequest
import ph.mabinay.mabigo.core.network.model.OtpRequestResponse
import ph.mabinay.mabigo.core.network.model.PhoneRequest
import ph.mabinay.mabigo.core.network.safeApiCall
import ph.mabinay.mabigo.push.PushSupport
import ph.mabinay.mabigo.core.model.format.PhPhone
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The passenger has no account (brief 3.1): name + mobile saved on the phone and an anonymous
 * guest session (`POST /guest/session`) bound to this device's UUID.
 */
interface GuestRepository {
    val profile: Flow<GuestProfile?>

    suspend fun hasSession(): Boolean

    /** Creates/refreshes the guest session. `otpCode` only when the API answered OTP_REQUIRED. */
    suspend fun startSession(name: String, phone: String, otpCode: String? = null, googleIdToken: String? = null): ApiResult<GuestProfile>

    /** Name and number to fill in for a Google account (optional, the passenger still has no account). */
    suspend fun googleProfile(idToken: String): ApiResult<GoogleProfileDto>

    suspend fun requestOtp(phone: String): ApiResult<OtpRequestResponse>

    suspend fun updateProfile(name: String, phone: String, otpCode: String? = null): ApiResult<GuestProfile>

    /** Silent re-login with the saved profile after a 401 (token revoked / server reset). */
    suspend fun refreshSession(): Boolean

    /** Sends the FCM token when Firebase is configured (no-op otherwise). */
    suspend fun registerPushToken(token: String? = null)

    /** "Clear data": token, profile, cached lists. The device UUID stays (anti-abuse limits). */
    suspend fun clearAll()
}

@Singleton
class DefaultGuestRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: MabiGoApi,
    private val tokenStore: TokenStore,
    private val profileStore: GuestProfileStore,
    private val settingsStore: SettingsStore,
    private val barangayDao: BarangayDao,
    private val placeDao: PlaceDao,
) : GuestRepository {

    override val profile: Flow<GuestProfile?> = profileStore.profile

    override suspend fun hasSession(): Boolean =
        !tokenStore.token.first().isNullOrBlank() && profileStore.profile.first() != null

    override suspend fun googleProfile(idToken: String): ApiResult<GoogleProfileDto> =
        safeApiCall { api.guestGoogle(GoogleTokenRequest(idToken)) }

    override suspend fun startSession(name: String, phone: String, otpCode: String?, googleIdToken: String?): ApiResult<GuestProfile> {
        val normalized = PhPhone.normalize(phone) ?: phone
        val request = GuestSessionRequest(profileStore.deviceUuid(), name.trim(), normalized, otpCode, googleIdToken)
        return safeApiCall { api.guestSession(request) }
            .map { response ->
                tokenStore.save(response.token)
                GuestProfile(response.guest.name, response.guest.phone, privacyAccepted = true).also {
                    profileStore.save(it)
                    settingsStore.setOnboardingComplete(true)
                }
            }
            .also { if (it is ApiResult.Success) registerPushToken() }
    }

    override suspend fun requestOtp(phone: String): ApiResult<OtpRequestResponse> =
        safeApiCall { api.guestOtpRequest(PhoneRequest(PhPhone.normalize(phone) ?: phone)) }

    override suspend fun updateProfile(name: String, phone: String, otpCode: String?): ApiResult<GuestProfile> =
        safeApiCall { api.guestProfile(GuestProfileRequest(name.trim(), PhPhone.normalize(phone) ?: phone, otpCode)).data }
            .map { guest -> GuestProfile(guest.name, guest.phone, privacyAccepted = true).also { profileStore.save(it) } }

    override suspend fun refreshSession(): Boolean {
        val saved = profileStore.profile.first() ?: return false
        return startSession(saved.name, saved.mobile) is ApiResult.Success
    }

    override suspend fun registerPushToken(token: String?) {
        if (tokenStore.currentToken().isNullOrBlank()) return
        val fcm = token ?: PushSupport.token(context) ?: return
        safeApiCall { api.guestFcmToken(FcmTokenRequest(fcm)) }
    }

    override suspend fun clearAll() {
        tokenStore.clear()
        profileStore.clearProfile()
        settingsStore.setOnboardingComplete(false)
        barangayDao.clear()
        placeDao.clear()
    }
}
