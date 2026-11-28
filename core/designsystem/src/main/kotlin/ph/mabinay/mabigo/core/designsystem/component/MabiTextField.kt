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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ph.mabinay.mabigo.core.designsystem.R
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme

/**
 * MabiGo text field: label above the value, light input background, pink focus border,
 * [error] shown under the field (and announced by TalkBack).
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
) {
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
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MabiColors.Pink,
            unfocusedBorderColor = MabiColors.Line,
            focusedLabelColor = MabiColors.Pink,
            unfocusedLabelColor = MabiColors.Slate,
            cursorColor = MabiColors.Pink,
            focusedContainerColor = MabiColors.White,
            unfocusedContainerColor = MabiColors.InputBackground,
            disabledContainerColor = MabiColors.InputBackground,
            focusedLeadingIconColor = MabiColors.Pink,
            unfocusedLeadingIconColor = MabiColors.Slate,
        ),
    )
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
