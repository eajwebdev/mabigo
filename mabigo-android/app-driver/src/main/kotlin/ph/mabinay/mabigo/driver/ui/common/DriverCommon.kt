package ph.mabinay.mabigo.driver.ui.common

import ph.mabinay.mabigo.core.designsystem.component.StatusTone
import ph.mabinay.mabigo.driver.R

/** Document types of the API (App\Enums\DocumentType). */
object DocType {
    const val LICENSE_FRONT = "license_front"
    const val LICENSE_BACK = "license_back"
    const val SELFIE = "selfie_with_license"
    const val VEHICLE = "vehicle_photo"
    const val OR_CR = "or_cr"
    const val LGU_PERMIT = "lgu_permit"
    const val PROFILE = "profile_photo"
}

fun documentLabelRes(type: String) = when (type) {
    DocType.LICENSE_FRONT -> R.string.doc_license_front
    DocType.LICENSE_BACK -> R.string.doc_license_back
    DocType.SELFIE -> R.string.doc_selfie
    DocType.VEHICLE -> R.string.doc_vehicle
    DocType.OR_CR -> R.string.doc_or_cr
    DocType.LGU_PERMIT -> R.string.doc_lgu_permit
    DocType.PROFILE -> R.string.doc_profile
    else -> R.string.doc_other
}

fun documentGuideRes(type: String) = when (type) {
    DocType.LICENSE_FRONT -> R.string.guide_license_front
    DocType.LICENSE_BACK -> R.string.guide_license_back
    DocType.SELFIE -> R.string.guide_selfie
    DocType.VEHICLE -> R.string.guide_vehicle
    DocType.OR_CR -> R.string.guide_or_cr
    DocType.LGU_PERMIT -> R.string.guide_lgu_permit
    DocType.PROFILE -> R.string.guide_profile
    else -> R.string.guide_generic
}

/** Card-shaped frame for documents, portrait frame for people / vehicles. */
fun documentFrameRatio(type: String): Float = when (type) {
    DocType.SELFIE, DocType.PROFILE -> 0.78f
    DocType.VEHICLE -> 1.33f
    else -> 1.58f // ID card
}

fun documentStatusRes(status: String?) = when (status) {
    null -> R.string.doc_status_missing
    "accepted" -> R.string.doc_status_accepted
    "rejected" -> R.string.doc_status_rejected
    else -> R.string.doc_status_pending
}

fun documentTone(status: String?) = when (status) {
    null -> StatusTone.Neutral
    "accepted" -> StatusTone.Success
    "rejected" -> StatusTone.Danger
    else -> StatusTone.Warning
}
