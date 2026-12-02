package ph.mabinay.mabigo.driver.ui.register

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ph.mabinay.mabigo.core.ui.AutoOfflineBanner
import ph.mabinay.mabigo.core.designsystem.R as DsR
import ph.mabinay.mabigo.core.designsystem.component.MabiButton
import ph.mabinay.mabigo.core.designsystem.component.MabiButtonStyle
import ph.mabinay.mabigo.core.designsystem.component.MabiTextField
import ph.mabinay.mabigo.core.designsystem.component.StatusChip
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.model.VehicleType
import ph.mabinay.mabigo.core.ui.ScreenHeader
import ph.mabinay.mabigo.driver.R
import ph.mabinay.mabigo.driver.data.DriverSelfDto
import ph.mabinay.mabigo.driver.domain.GateDestination
import ph.mabinay.mabigo.driver.domain.WizardStep
import ph.mabinay.mabigo.driver.ui.common.documentTone
import ph.mabinay.mabigo.driver.ui.common.documentStatusRes
import ph.mabinay.mabigo.driver.ui.common.documentLabelRes
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import ph.mabinay.mabigo.core.model.format.PhPhone

@Composable
fun WizardRoute(onBack: () -> Unit, onOpenPhoto: (String) -> Unit, onDone: (GateDestination) -> Unit, viewModel: WizardViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.load() }
    LaunchedEffect(state.destination) { state.destination?.let(onDone) }
    WizardScreen(state, onBack = { if (state.step == WizardStep.Personal) onBack() else viewModel.back() }, viewModel::edit, viewModel::goTo, { viewModel.next() }, onOpenPhoto)
    if (state.confirmSensitive) {
        AlertDialog(
            onDismissRequest = viewModel::dismissSensitive,
            title = { Text(stringResource(R.string.wizard_sensitive_title)) },
            text = { Text(stringResource(R.string.wizard_sensitive_body)) },
            confirmButton = { TextButton(onClick = viewModel::confirmSensitive) { Text(stringResource(R.string.wizard_sensitive_confirm), color = MabiColors.Danger) } },
            dismissButton = { TextButton(onClick = viewModel::dismissSensitive) { Text(stringResource(ph.mabinay.mabigo.core.ui.R.string.action_cancel)) } },
        )
    }
}

@Composable
fun WizardScreen(
    state: WizardUiState,
    onBack: () -> Unit,
    onEdit: ((WizardForm) -> WizardForm) -> Unit,
    onGoTo: (WizardStep) -> Unit,
    onNext: () -> Unit,
    onOpenPhoto: (String) -> Unit,
) {
    Column(Modifier.fillMaxSize().background(MabiColors.Background)) {
        ScreenHeader(stringResource(R.string.wizard_title), onBack)
        AutoOfflineBanner(modifier = Modifier.padding(horizontal = 16.dp))
        LinearProgressIndicator(
            progress = { (state.step.ordinal + 1) / WizardStep.entries.size.toFloat() },
            color = MabiColors.Pink,
            trackColor = MabiColors.Line,
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = MabiColors.Pink) }
            return@Column
        }
        Column(
            Modifier.weight(1f).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                stringResource(R.string.wizard_step_of, state.step.ordinal + 1, WizardStep.entries.size, stringResource(state.step.titleRes())),
                style = MaterialTheme.typography.titleLarge,
                color = MabiColors.Navy,
            )
            val f = state.form
            fun err(k: String) = state.errors[k]
            when (state.step) {
                WizardStep.Personal -> {
                    MabiTextField(f.fullName, { v -> onEdit { it.copy(fullName = v) } }, stringResource(R.string.field_full_name), error = err("full_name")?.asString(),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
                    DateField(stringResource(R.string.field_birthdate), f.birthdate, err("birthdate")?.asString()) { v -> onEdit { it.copy(birthdate = v) } }
                    BarangayField(state, err("barangay_id")?.asString()) { id, name -> onEdit { it.copy(barangayId = id, barangayName = name) } }
                    MabiTextField(f.address, { v -> onEdit { it.copy(address = v) } }, stringResource(R.string.field_address), error = err("address")?.asString())
                    MabiTextField(f.emergencyName, { v -> onEdit { it.copy(emergencyName = v) } }, stringResource(R.string.field_emergency_name), error = err("emergency_contact_name")?.asString())
                    MabiTextField(f.emergencyPhone, { v -> onEdit { it.copy(emergencyPhone = v) } }, stringResource(R.string.field_emergency_phone), format = PhPhone::formatAsTyped,
                        placeholder = "09XX XXX XXXX", error = err("emergency_contact_phone")?.asString(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                }
                WizardStep.Vehicle -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        VehicleType.entries.forEach { type ->
                            val active = f.vehicleType == type
                            Text(
                                stringResource(if (type == VehicleType.HabalHabal) R.string.vehicle_habal_habal else R.string.vehicle_pedicab),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (active) MabiColors.Pink else MabiColors.Navy,
                                modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                                    .background(if (active) MabiColors.PinkTint else MabiColors.White, RoundedCornerShape(14.dp))
                                    .border(BorderStroke(2.dp, if (active) MabiColors.Pink else MabiColors.Line), RoundedCornerShape(14.dp))
                                    .clickable(role = Role.RadioButton) { onEdit { it.copy(vehicleType = type) } }
                                    .padding(16.dp),
                            )
                        }
                    }
                    err("vehicle_type")?.let { Text(it.asString(), color = MabiColors.Danger, style = MaterialTheme.typography.bodySmall) }
                    MabiTextField(f.plateNo, { v -> onEdit { it.copy(plateNo = v.uppercase()) } }, stringResource(R.string.field_plate), error = err("plate_no")?.asString(),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
                    if (f.vehicleType == VehicleType.Pedicab) {
                        MabiTextField(f.bodyNo, { v -> onEdit { it.copy(bodyNo = v.uppercase()) } }, stringResource(R.string.field_body_no), error = err("body_no")?.asString())
                    }
                    MabiTextField(f.make, { v -> onEdit { it.copy(make = v) } }, stringResource(R.string.field_make))
                    MabiTextField(f.color, { v -> onEdit { it.copy(color = v) } }, stringResource(R.string.field_color))
                }
                WizardStep.License -> {
                    MabiTextField(f.licenseNo, { v -> onEdit { it.copy(licenseNo = v.uppercase()) } }, stringResource(R.string.field_license_no), error = err("license_no")?.asString(),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
                    DateField(stringResource(R.string.field_license_expiry), f.licenseExpiresAt, err("license_expires_at")?.asString(), future = true) { v -> onEdit { it.copy(licenseExpiresAt = v) } }
                    MabiTextField(f.restrictionCodes, { v -> onEdit { it.copy(restrictionCodes = v.uppercase()) } }, stringResource(R.string.field_restrictions), placeholder = "A, A1, B")
                    if (state.requireLguPermit) {
                        MabiTextField(f.lguPermitNo, { v -> onEdit { it.copy(lguPermitNo = v.uppercase()) } }, stringResource(R.string.field_lgu_permit), error = err("lgu_permit_no")?.asString())
                    }
                }
                WizardStep.Photos -> PhotosStep(state.self, state.highlightDocuments, onOpenPhoto)
                WizardStep.Consent -> {
                    ConsentRow(f.consentTracking, stringResource(R.string.consent_tracking), err("consent_tracking") != null) { v -> onEdit { it.copy(consentTracking = v) } }
                    ConsentRow(f.consentPrivacy, stringResource(R.string.consent_privacy), err("consent_privacy") != null) { v -> onEdit { it.copy(consentPrivacy = v) } }
                }
                WizardStep.Review -> ReviewStep(state, onGoTo)
            }
            state.message?.let {
                Text(it.asString(), style = MaterialTheme.typography.bodyMedium, color = MabiColors.Navy,
                    modifier = Modifier.fillMaxWidth().background(MabiColors.AmberTint, RoundedCornerShape(12.dp)).padding(12.dp))
            }
        }
        MabiButton(
            text = stringResource(if (state.step == WizardStep.Review) R.string.wizard_submit else R.string.wizard_next),
            onClick = onNext,
            loading = state.saving,
            modifier = Modifier.fillMaxWidth().padding(16.dp).navigationBarsPadding(),
        )
    }
}

fun WizardStep.titleRes() = when (this) {
    WizardStep.Personal -> R.string.step_personal
    WizardStep.Vehicle -> R.string.step_vehicle
    WizardStep.License -> R.string.step_license
    WizardStep.Photos -> R.string.step_photos
    WizardStep.Consent -> R.string.step_consent
    WizardStep.Review -> R.string.step_review
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(label: String, value: String, error: String?, future: Boolean = false, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().clickable(role = Role.Button) { open = true }) {
        MabiTextField(value, {}, label, placeholder = "YYYY-MM-DD", error = error, enabled = false,
            supportingText = stringResource(if (future) R.string.field_date_future_hint else R.string.field_date_hint))
    }
    if (open) {
        // Open near the likely year (birthdate: adults; license: the coming years), not on today.
        val year = LocalDate.now().year
        val current = remember(value) { runCatching { LocalDate.parse(value) }.getOrNull() }
        val shown = current ?: if (future) LocalDate.now() else LocalDate.of(year - 30, 1, 1)
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = current?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
            initialDisplayedMonthMillis = shown.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            yearRange = if (future) year..(year + 12) else (year - 90)..(year - 18),
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()) }
                    open = false
                }) { Text(stringResource(ph.mabinay.mabigo.core.ui.R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(ph.mabinay.mabigo.core.ui.R.string.action_cancel)) } },
        ) { DatePicker(state = picker) }
    }
}

@Composable
private fun BarangayField(state: WizardUiState, error: String?, onPick: (Long, String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().clickable(role = Role.Button) { open = true }) {
        MabiTextField(state.form.barangayName, {}, stringResource(R.string.field_barangay), error = error, enabled = false, leadingIcon = DsR.drawable.ic_mabi_place)
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(R.string.field_barangay)) },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(state.barangays, key = { it.id }) { b ->
                        Text(b.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .clickable { onPick(b.id, b.name); open = false }.padding(12.dp))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(ph.mabinay.mabigo.core.ui.R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun ConsentRow(checked: Boolean, text: String, error: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(MabiColors.White, RoundedCornerShape(14.dp)).toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked, onCheckedChange = null, colors = CheckboxDefaults.colors(checkedColor = MabiColors.Pink, uncheckedColor = if (error) MabiColors.Danger else MabiColors.Slate))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = if (error) MabiColors.Danger else MabiColors.Ink)
    }
}

@Composable
fun PhotosStep(self: DriverSelfDto?, highlight: Set<String>, onOpenPhoto: (String) -> Unit) {
    self ?: return
    Text(stringResource(R.string.wizard_photos_intro), style = MaterialTheme.typography.bodyMedium, color = MabiColors.Slate)
    self.requiredDocuments.forEach { type ->
        val doc = self.document(type)
        val highlighted = type in highlight
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp)
                .background(MabiColors.White, RoundedCornerShape(14.dp))
                .border(BorderStroke(if (highlighted) 2.dp else 1.dp, if (highlighted) MabiColors.Danger else MabiColors.Line), RoundedCornerShape(14.dp))
                .clickable(role = Role.Button) { onOpenPhoto(type) }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(DsR.drawable.ic_mabi_check_circle), null, tint = if (doc != null && doc.status != "rejected") MabiColors.Success else MabiColors.Disabled, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(documentLabelRes(type)), style = MaterialTheme.typography.titleSmall, color = MabiColors.Navy)
                doc?.rejectReason?.let { Text(stringResource(R.string.doc_reject_reason, it), style = MaterialTheme.typography.bodySmall, color = MabiColors.Danger) }
            }
            StatusChip(stringResource(documentStatusRes(doc?.status)), documentTone(doc?.status))
        }
    }
}

@Composable
private fun ReviewStep(state: WizardUiState, onGoTo: (WizardStep) -> Unit) {
    val f = state.form
    @Composable
    fun section(step: WizardStep, lines: List<String>) {
        Column(Modifier.fillMaxWidth().background(MabiColors.White, RoundedCornerShape(14.dp)).padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(step.titleRes()), style = MaterialTheme.typography.titleSmall, color = MabiColors.Navy, modifier = Modifier.weight(1f))
                TextButton(onClick = { onGoTo(step) }) { Text(stringResource(R.string.wizard_edit)) }
            }
            lines.filter { it.isNotBlank() }.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MabiColors.Ink) }
        }
    }
    Text(stringResource(R.string.wizard_review_intro), style = MaterialTheme.typography.bodyMedium, color = MabiColors.Slate)
    section(WizardStep.Personal, listOf(f.fullName, f.birthdate, f.barangayName, f.address, "${f.emergencyName} ${f.emergencyPhone}"))
    section(WizardStep.Vehicle, listOf(f.vehicleType?.let { stringResource(if (it == ph.mabinay.mabigo.core.model.VehicleType.HabalHabal) R.string.vehicle_habal_habal else R.string.vehicle_pedicab) }.orEmpty(), f.plateNo, f.bodyNo, "${f.make} ${f.color}"))
    section(WizardStep.License, listOf(f.licenseNo, f.licenseExpiresAt, f.restrictionCodes, f.lguPermitNo))
    section(WizardStep.Photos, listOf(stringResource(R.string.wizard_photos_count, state.self?.documents?.size ?: 0, state.self?.requiredDocuments?.size ?: 0)))
}

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun WizardPreview() {
    MabiGoTheme {
        WizardScreen(WizardUiState(loading = false, form = WizardForm(fullName = "Pedro Santos", birthdate = "1990-05-01")), {}, {}, {}, {}, {})
    }
}
