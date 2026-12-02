package ph.mabinay.mabigo.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ph.mabinay.mabigo.core.designsystem.R
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme

/**
 * MabiGo text field: label above the value, light input background, pink focus border,
 * [error] shown under the field (and announced by TalkBack).
 *
 * @param format regroups the text while typing (e.g. "0917 123 4567") and keeps the cursor in place.
 *   Formatting in the view model instead leaves the cursor behind the new separator, so the next
 *   digits land in the wrong order.
 */
@Composable
fun MabiTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    supportingText: String? = null,
    error: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    @DrawableRes leadingIcon: Int? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    format: ((String) -> String)? = null,
) {
    if (format != null) {
        FormattedTextField(value, onValueChange, label, format, modifier, placeholder, supportingText, error, enabled, leadingIcon, keyboardOptions, keyboardActions)
        return
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        supportingText = (error ?: supportingText)?.let { { Text(it) } },
        isError = error != null,
        enabled = enabled,
        singleLine = singleLine,
        minLines = minLines,
        leadingIcon = leadingIcon?.let { { Icon(painterResource(it), contentDescription = null) } },
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = MaterialTheme.shapes.small,
        textStyle = MaterialTheme.typography.bodyLarge,
        colors = fieldColors(),
    )
}

@Composable
private fun FormattedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    format: (String) -> String,
    modifier: Modifier,
    placeholder: String?,
    supportingText: String?,
    error: String?,
    enabled: Boolean,
    @DrawableRes leadingIcon: Int?,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
) {
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    val sent = remember { ArrayDeque<String>() }
    LaunchedEffect(value) {
        // Set from outside (restored, cleared). Echoes of what was just typed may arrive late: ignore those.
        if (value != field.text && value !in sent) field = TextFieldValue(value, TextRange(value.length))
    }
    OutlinedTextField(
        value = field,
        onValueChange = { typed ->
            val text = format(typed.text)
            val changed = text != field.text
            field = if (text == typed.text) typed else TextFieldValue(text, TextRange(cursorAfterFormat(typed.text, typed.selection.end, text)))
            if (changed) {
                sent.addLast(text)
                if (sent.size > MAX_ECHOES) sent.removeFirst()
                onValueChange(text)
            }
        },
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        supportingText = (error ?: supportingText)?.let { { Text(it) } },
        isError = error != null,
        enabled = enabled,
        singleLine = true,
        leadingIcon = leadingIcon?.let { { Icon(painterResource(it), contentDescription = null) } },
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = MaterialTheme.shapes.small,
        textStyle = MaterialTheme.typography.bodyLarge,
        colors = fieldColors(),
    )
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MabiColors.Pink,
    unfocusedBorderColor = MabiColors.Line,
    focusedLabelColor = MabiColors.Pink,
    unfocusedLabelColor = MabiColors.Slate,
    cursorColor = MabiColors.Pink,
    focusedContainerColor = MabiColors.White,
    unfocusedContainerColor = MabiColors.InputBackground,
    disabledContainerColor = MabiColors.InputBackground,
    // "Disabled" fields are either pickers (tap to choose) or locked values: both must stay readable.
    disabledTextColor = MabiColors.Ink,
    disabledBorderColor = MabiColors.Line,
    disabledLabelColor = MabiColors.Slate,
    disabledPlaceholderColor = MabiColors.Slate,
    disabledSupportingTextColor = MabiColors.Slate,
    disabledLeadingIconColor = MabiColors.Slate,
    focusedLeadingIconColor = MabiColors.Pink,
    unfocusedLeadingIconColor = MabiColors.Slate,
)

private const val MAX_ECHOES = 16

/** Cursor position in [formatted] that has the same letters and digits before it as [cursor] has in [typed]. */
internal fun cursorAfterFormat(typed: String, cursor: Int, formatted: String): Int {
    if (cursor >= typed.length) return formatted.length
    var left = typed.take(cursor).count(Char::isLetterOrDigit)
    var i = 0
    while (i < formatted.length && left > 0) if (formatted[i++].isLetterOrDigit()) left--
    return i
}

@Preview(showBackground = true, backgroundColor = 0xFFF4F5FA)
@Composable
private fun MabiTextFieldPreview() {
    MabiGoTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MabiTextField(value = "Juan Dela Cruz", onValueChange = {}, label = "Your name")
            MabiTextField(
                value = "0917",
                onValueChange = {},
                label = "Mobile number",
                placeholder = "09XX XXX XXXX",
                error = "Enter an 11-digit number",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            )
            MabiTextField(value = "", onValueChange = {}, label = "Pickup details", leadingIcon = R.drawable.ic_mabi_place, supportingText = "Landmark, e.g. near the plaza")
        }
    }
}
