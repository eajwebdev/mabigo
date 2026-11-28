package ph.mabinay.mabigo.driver.domain

import ph.mabinay.mabigo.core.model.DriverStatus
import ph.mabinay.mabigo.core.model.RideStatus
import ph.mabinay.mabigo.core.model.VehicleType
import ph.mabinay.mabigo.core.model.format.Dates
import ph.mabinay.mabigo.core.network.model.RideDto
import ph.mabinay.mabigo.driver.data.DriverSelfDto
import ph.mabinay.mabigo.driver.data.OfferDto
import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlin.math.ceil

/** Where a driver may be (prompt 08: the Home screen is unreachable until approved). */
enum class GateDestination { Login, Registration, Waiting, Suspended, Home }

object ApprovalGate {
    fun destination(loggedIn: Boolean, self: DriverSelfDto?): GateDestination = when {
        !loggedIn || self == null -> GateDestination.Login
        self.status == DriverStatus.Draft -> GateDestination.Registration
        self.status == DriverStatus.Suspended || self.license.expired -> GateDestination.Suspended
        self.status == DriverStatus.Approved && self.canGoOnline -> GateDestination.Home
        else -> GateDestination.Waiting // pending, rejected, resubmit
    }
}

/** License expiry banner on Home: 30-day warning, 7-day urgent. */
enum class LicenseBanner { None, Warning30, Urgent7, Expired }

fun licenseBanner(daysLeft: Int?): LicenseBanner = when {
    daysLeft == null -> LicenseBanner.None
    daysLeft <= 0 -> LicenseBanner.Expired
    daysLeft <= 7 -> LicenseBanner.Urgent7
    daysLeft <= 30 -> LicenseBanner.Warning30
    else -> LicenseBanner.None
}

/** Seconds left on an offer (20 s by default), from expires_at or the time it was received. */
object OfferCountdown {
    fun secondsLeft(offer: OfferDto, receivedAtMillis: Long, now: Long): Int {
        val expiresAt = Dates.parseMillis(offer.expiresAt)
            ?.let { minOf(it, receivedAtMillis + offer.timeoutSeconds * 1_000L) } // phone clock may be off
            ?: (receivedAtMillis + offer.timeoutSeconds * 1_000L)
        return ceil((expiresAt - now) / 1_000.0).toInt().coerceAtLeast(0)
    }
}

/** Which trip buttons are allowed (mirrors the API state machine). */
data class TripActions(
    val canArrive: Boolean,
    val canStart: Boolean,
    val canComplete: Boolean,
    val canCancel: Boolean,
    val noShowVisible: Boolean,
    val noShowEnabled: Boolean,
    val noShowInSeconds: Long?,
    val navigateToPickup: Boolean,
)

object TripRules {
    const val DEFAULT_NO_SHOW_WAIT_MS = 5 * 60_000L

    fun actions(ride: RideDto, now: Long): TripActions {
        val s = ride.status
        val allowedAt = Dates.parseMillis(ride.noShowAllowedAt)
            ?: Dates.parseMillis(ride.arrivedAt)?.plus(DEFAULT_NO_SHOW_WAIT_MS)
        val wait = allowedAt?.let { ((it - now) / 1_000).coerceAtLeast(0) }
        return TripActions(
            canArrive = s == RideStatus.Accepted,
            canStart = s == RideStatus.Arrived,
            canComplete = s == RideStatus.OnTrip,
            canCancel = s == RideStatus.Accepted || s == RideStatus.Arrived,
            noShowVisible = s == RideStatus.Arrived,
            noShowEnabled = s == RideStatus.Arrived && allowedAt != null && now >= allowedAt,
            noShowInSeconds = if (s == RideStatus.Arrived) wait else null,
            navigateToPickup = s == RideStatus.Accepted || s == RideStatus.Arrived,
        )
    }
}

/** Registration wizard steps (prompt 08, step 2). */
enum class WizardStep { Personal, Vehicle, License, Photos, Consent, Review }

/** Client-side checks that mirror DriverProfileRequest (the server is still the judge). */
object WizardValidation {
    fun isAdult(birthdate: String?, today: LocalDate): Boolean =
        parse(birthdate)?.let { !it.isAfter(today.minusYears(18)) } ?: false

    fun isFutureDate(date: String?, today: LocalDate): Boolean = parse(date)?.isAfter(today) ?: false

    fun parse(date: String?): LocalDate? = try {
        date?.takeIf { it.isNotBlank() }?.let(LocalDate::parse)
    } catch (_: DateTimeParseException) {
        null
    }

    /** First step that still needs input, so the wizard resumes where the driver left off. */
    fun resumeStep(self: DriverSelfDto): WizardStep {
        val p = self.profile
        val v = self.vehicle
        val l = self.license
        return when {
            p.fullName.isNullOrBlank() || p.birthdate == null || p.barangayId == null || p.address.isNullOrBlank() ||
                p.emergencyContactName.isNullOrBlank() || p.emergencyContactPhone.isNullOrBlank() -> WizardStep.Personal
            v.type == null || (v.type == VehicleType.HabalHabal && v.plateNo.isNullOrBlank()) ||
                (v.type == VehicleType.Pedicab && v.bodyNo.isNullOrBlank() && v.plateNo.isNullOrBlank()) -> WizardStep.Vehicle
            l.licenseNo.isNullOrBlank() || l.expiresAt == null -> WizardStep.License
            self.missingDocuments.isNotEmpty() || self.rejectedDocuments.isNotEmpty() -> WizardStep.Photos
            !p.consentTracking || !p.consentPrivacy -> WizardStep.Consent
            else -> WizardStep.Review
        }
    }

    /** PROFILE_INCOMPLETE `errors` keys -> step to jump to (and which photo). */
    fun stepForError(key: String): WizardStep = when {
        key.startsWith("documents.") -> WizardStep.Photos
        key in setOf("full_name", "birthdate", "barangay_id", "address", "emergency_contact_name", "emergency_contact_phone") -> WizardStep.Personal
        key in setOf("vehicle_type", "plate_no", "body_no", "vehicle_make", "vehicle_color") -> WizardStep.Vehicle
        key in setOf("license_no", "license_expires_at", "license_restriction_codes", "lgu_permit_no") -> WizardStep.License
        key.startsWith("consent") -> WizardStep.Consent
        else -> WizardStep.Review
    }

    /** Fields that send an approved driver back to "pending" (warn first). */
    val SENSITIVE_FIELDS = setOf("license_no", "license_expires_at", "plate_no", "body_no", "vehicle_type")
}

/** Photo compression math: longest side at most [max] px, power-of-two decoding first. */
object PhotoSizing {
    const val MAX_SIDE = 1600
    const val JPEG_QUALITY = 80

    fun sampleSize(width: Int, height: Int, max: Int = MAX_SIDE): Int {
        var sample = 1
        while (maxOf(width, height) / (sample * 2) >= max) sample *= 2
        return sample
    }

    fun target(width: Int, height: Int, max: Int = MAX_SIDE): Pair<Int, Int> {
        val longest = maxOf(width, height)
        if (longest <= max) return width to height
        val scale = max.toDouble() / longest
        return (width * scale).toInt().coerceAtLeast(1) to (height * scale).toInt().coerceAtLeast(1)
    }
}
