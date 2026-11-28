package ph.mabinay.mabigo.driver.ui.register

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import ph.mabinay.mabigo.core.database.repository.LookupRepository
import ph.mabinay.mabigo.core.model.Barangay
import ph.mabinay.mabigo.core.model.DriverStatus
import ph.mabinay.mabigo.core.model.VehicleType
import ph.mabinay.mabigo.core.model.format.PhPhone
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.error.ApiError
import ph.mabinay.mabigo.core.network.model.wireName
import ph.mabinay.mabigo.core.ui.UiText
import ph.mabinay.mabigo.core.ui.toUiText
import ph.mabinay.mabigo.driver.R
import ph.mabinay.mabigo.driver.data.DriverAccount
import ph.mabinay.mabigo.driver.data.DriverSelfDto
import ph.mabinay.mabigo.driver.domain.ApprovalGate
import ph.mabinay.mabigo.driver.domain.GateDestination
import ph.mabinay.mabigo.driver.domain.WizardStep
import ph.mabinay.mabigo.driver.domain.WizardValidation
import java.time.LocalDate
import javax.inject.Inject

data class WizardForm(
    val fullName: String = "",
    val birthdate: String = "",
    val barangayId: Long? = null,
    val barangayName: String = "",
    val address: String = "",
    val emergencyName: String = "",
    val emergencyPhone: String = "",
    val vehicleType: VehicleType? = null,
    val plateNo: String = "",
    val bodyNo: String = "",
    val make: String = "",
    val color: String = "",
    val licenseNo: String = "",
    val licenseExpiresAt: String = "",
    val restrictionCodes: String = "",
    val lguPermitNo: String = "",
    val consentTracking: Boolean = false,
    val consentPrivacy: Boolean = false,
) {
    companion object {
        fun from(s: DriverSelfDto) = WizardForm(
            fullName = s.profile.fullName.orEmpty(),
            birthdate = s.profile.birthdate.orEmpty(),
            barangayId = s.profile.barangayId,
            barangayName = s.profile.barangay.orEmpty(),
            address = s.profile.address.orEmpty(),
            emergencyName = s.profile.emergencyContactName.orEmpty(),
            emergencyPhone = s.profile.emergencyContactPhone?.let(PhPhone::display).orEmpty(),
            vehicleType = s.vehicle.type,
            plateNo = s.vehicle.plateNo.orEmpty(),
            bodyNo = s.vehicle.bodyNo.orEmpty(),
            make = s.vehicle.make.orEmpty(),
            color = s.vehicle.color.orEmpty(),
            licenseNo = s.license.licenseNo.orEmpty(),
            licenseExpiresAt = s.license.expiresAt.orEmpty(),
            restrictionCodes = s.license.restrictionCodes.orEmpty(),
            lguPermitNo = s.lguPermitNo.orEmpty(),
            consentTracking = s.profile.consentTracking,
            consentPrivacy = s.profile.consentPrivacy,
        )
    }
}

data class WizardUiState(
    val step: WizardStep = WizardStep.Personal,
    val form: WizardForm = WizardForm(),
    val saved: WizardForm = WizardForm(),
    val self: DriverSelfDto? = null,
    val barangays: List<Barangay> = emptyList(),
    val errors: Map<String, UiText> = emptyMap(),
    val loading: Boolean = true,
    val saving: Boolean = false,
    val message: UiText? = null,
    /** Approved driver is about to change license / plate / vehicle: confirm first. */
    val confirmSensitive: Boolean = false,
    val highlightDocuments: Set<String> = emptySet(),
    val destination: GateDestination? = null,
) {
    val requireLguPermit: Boolean get() = self?.settings?.requireLguPermit == true
    val isApproved: Boolean get() = self?.status == DriverStatus.Approved
}

/** Registration wizard (prompt 08 screen 2): saved on the server after every step, resumable. */
@HiltViewModel
class WizardViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val account: DriverAccount,
    private val lookups: LookupRepository,
) : ViewModel() {
    internal var today: () -> LocalDate = { LocalDate.now() }

    private val startStep: WizardStep? = savedStateHandle.get<String>(ARG_STEP)?.let { runCatching { WizardStep.valueOf(it) }.getOrNull() }

    private val _uiState = MutableStateFlow(WizardUiState())
    val uiState: StateFlow<WizardUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { lookups.barangays().collect { b -> _uiState.update { it.copy(barangays = b) } } }
        viewModelScope.launch { lookups.refreshLists() }
        load(resume = true)
    }

    /** Also called when coming back from the photo screen. */
    fun load(resume: Boolean = false) {
        viewModelScope.launch {
            when (val r = account.refresh()) {
                is ApiResult.Success -> _uiState.update { s ->
                    val form = if (resume || s.self == null) WizardForm.from(r.data) else s.form
                    s.copy(
                        self = r.data,
                        form = form,
                        saved = WizardForm.from(r.data),
                        loading = false,
                        step = if (resume) startStep ?: WizardValidation.resumeStep(r.data) else s.step,
                    )
                }
                is ApiResult.Failure -> _uiState.update { it.copy(loading = false, message = r.error.toUiText()) }
            }
        }
    }

    fun edit(transform: (WizardForm) -> WizardForm) = _uiState.update { it.copy(form = transform(it.form), message = null) }

    fun goTo(step: WizardStep) = _uiState.update { it.copy(step = step, errors = emptyMap(), message = null) }

    fun back() {
        val s = _uiState.value.step
        if (s.ordinal > 0) goTo(WizardStep.entries[s.ordinal - 1])
    }

    fun next(confirmed: Boolean = false) {
        val s = _uiState.value
        val errors = validate(s.step, s.form, s)
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(errors = errors) }
            return
        }
        when (s.step) {
            WizardStep.Photos -> {
                val self = s.self
                if (self != null && (self.missingDocuments.isNotEmpty() || self.rejectedDocuments.isNotEmpty())) {
                    _uiState.update { it.copy(message = UiText.Res(R.string.wizard_photos_missing), highlightDocuments = (self.missingDocuments + self.rejectedDocuments).toSet()) }
                } else {
                    goTo(WizardStep.Consent)
                }
            }
            WizardStep.Review -> submit()
            else -> {
                val fields = fieldsFor(s.step, s.form)
                val sensitive = s.isApproved && fields.keys.any { it in WizardValidation.SENSITIVE_FIELDS && changed(it, s) }
                if (sensitive && !confirmed) {
                    _uiState.update { it.copy(confirmSensitive = true) }
                    return
                }
                save(fields) { goTo(WizardStep.entries[s.step.ordinal + 1]) }
            }
        }
    }

    fun dismissSensitive() = _uiState.update { it.copy(confirmSensitive = false) }

    fun confirmSensitive() {
        _uiState.update { it.copy(confirmSensitive = false) }
        next(confirmed = true)
    }

    private fun changed(field: String, s: WizardUiState): Boolean = when (field) {
        "license_no" -> s.form.licenseNo.trim() != s.saved.licenseNo
        "license_expires_at" -> s.form.licenseExpiresAt != s.saved.licenseExpiresAt
        "plate_no" -> s.form.plateNo.trim().uppercase() != s.saved.plateNo
        "body_no" -> s.form.bodyNo.trim().uppercase() != s.saved.bodyNo
        "vehicle_type" -> s.form.vehicleType != s.saved.vehicleType
        else -> false
    }

    private fun save(fields: Map<String, JsonPrimitive>, onDone: () -> Unit) {
        _uiState.update { it.copy(saving = true, message = null, errors = emptyMap()) }
        viewModelScope.launch {
            when (val r = account.updateProfile(fields)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(saving = false, self = r.data, saved = WizardForm.from(r.data)) }
                    onDone()
                }
                is ApiResult.Failure -> _uiState.update {
                    it.copy(saving = false, errors = r.error.fieldErrors.mapValues { (_, v) -> UiText.Raw(v.first()) }, message = r.error.toUiText())
                }
            }
        }
    }

    private fun submit() {
        _uiState.update { it.copy(saving = true, message = null) }
        viewModelScope.launch {
            when (val r = account.submit()) {
                is ApiResult.Success -> _uiState.update { it.copy(saving = false, destination = ApprovalGate.destination(true, r.data)) }
                is ApiResult.Failure -> onSubmitFailed(r.error)
            }
        }
    }

    /** PROFILE_INCOMPLETE: jump to the first incomplete step (photo errors highlight that photo). */
    private fun onSubmitFailed(error: ApiError) {
        val keys = error.fieldErrors.keys
        if (keys.isEmpty()) {
            _uiState.update { it.copy(saving = false, message = error.toUiText()) }
            return
        }
        val step = keys.map(WizardValidation::stepForError).minBy { it.ordinal }
        _uiState.update {
            it.copy(
                saving = false,
                step = step,
                errors = error.fieldErrors.mapValues { (_, v) -> UiText.Raw(v.first()) },
                highlightDocuments = keys.filter { k -> k.startsWith("documents.") }.map { k -> k.removePrefix("documents.") }.toSet(),
                message = error.toUiText(),
            )
        }
    }

    internal fun validate(step: WizardStep, f: WizardForm, s: WizardUiState): Map<String, UiText> {
        val e = mutableMapOf<String, UiText>()
        fun need(ok: Boolean, field: String, res: Int) { if (!ok) e[field] = UiText.Res(res) }
        when (step) {
            WizardStep.Personal -> {
                need(f.fullName.trim().length >= 3, "full_name", R.string.wizard_err_name)
                need(WizardValidation.isAdult(f.birthdate, today()), "birthdate", R.string.wizard_err_age)
                need(f.barangayId != null, "barangay_id", R.string.wizard_err_barangay)
                need(f.address.isNotBlank(), "address", R.string.wizard_err_required)
                need(f.emergencyName.isNotBlank(), "emergency_contact_name", R.string.wizard_err_required)
                need(PhPhone.isValid(f.emergencyPhone), "emergency_contact_phone", R.string.wizard_err_phone)
            }
            WizardStep.Vehicle -> {
                need(f.vehicleType != null, "vehicle_type", R.string.wizard_err_vehicle)
                if (f.vehicleType == VehicleType.HabalHabal) need(f.plateNo.isNotBlank(), "plate_no", R.string.wizard_err_plate)
                if (f.vehicleType == VehicleType.Pedicab) need(f.bodyNo.isNotBlank() || f.plateNo.isNotBlank(), "body_no", R.string.wizard_err_body)
            }
            WizardStep.License -> {
                need(f.licenseNo.isNotBlank(), "license_no", R.string.wizard_err_required)
                need(WizardValidation.isFutureDate(f.licenseExpiresAt, today()), "license_expires_at", R.string.wizard_err_license_expired)
                if (s.requireLguPermit) need(f.lguPermitNo.isNotBlank(), "lgu_permit_no", R.string.wizard_err_required)
            }
            WizardStep.Consent -> {
                need(f.consentTracking, "consent_tracking", R.string.wizard_err_consent)
                need(f.consentPrivacy, "consent_privacy", R.string.wizard_err_consent)
            }
            else -> Unit
        }
        return e
    }

    internal fun fieldsFor(step: WizardStep, f: WizardForm): Map<String, JsonPrimitive> = buildMap {
        fun put(k: String, v: String?) { put(k, JsonPrimitive(v?.trim()?.takeIf { it.isNotEmpty() })) }
        when (step) {
            WizardStep.Personal -> {
                put("full_name", f.fullName)
                put("birthdate", f.birthdate)
                put("barangay_id", JsonPrimitive(f.barangayId))
                put("address", f.address)
                put("emergency_contact_name", f.emergencyName)
                put("emergency_contact_phone", f.emergencyPhone)
            }
            WizardStep.Vehicle -> {
                put("vehicle_type", f.vehicleType?.wireName())
                put("plate_no", f.plateNo)
                put("body_no", f.bodyNo)
                put("vehicle_make", f.make)
                put("vehicle_color", f.color)
            }
            WizardStep.License -> {
                put("license_no", f.licenseNo)
                put("license_expires_at", f.licenseExpiresAt)
                put("license_restriction_codes", f.restrictionCodes)
                if (f.lguPermitNo.isNotBlank()) put("lgu_permit_no", f.lguPermitNo)
            }
            WizardStep.Consent -> {
                put("consent_tracking", JsonPrimitive(true))
                put("consent_privacy", JsonPrimitive(true))
            }
            else -> Unit
        }
    }.filterValues { it.content != "null" || it.isString }

    companion object {
        const val ARG_STEP = "step"
    }
}
