package ph.mabinay.mabigo.core.model.format

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/** Philippine peso formatting: ₱45, ₱1,250, ₱45.50, range ₱40–₱55. */
object Peso {
    private const val SIGN = "₱"
    private val symbols = DecimalFormatSymbols(Locale.US)

    fun format(amount: Double): String {
        val whole = amount % 1.0 == 0.0
        val pattern = if (whole) "#,##0" else "#,##0.00"
        return SIGN + DecimalFormat(pattern, symbols).format(amount)
    }

    /** "₱40–₱55", or a single amount when both ends round to the same value. */
    fun range(low: Double?, high: Double?): String? = when {
        low == null && high == null -> null
        low == null -> format(high!!)
        high == null || format(low) == format(high) -> format(low)
        else -> "${format(minOf(low, high))}–${format(maxOf(low, high))}"
    }
}

/** Philippine mobile numbers, same rules as the API (App\Support\PhoneNumber). */
object PhPhone {
    private val patterns = listOf(
        Regex("^\\+639(\\d{9})$"),
        Regex("^639(\\d{9})$"),
        Regex("^09(\\d{9})$"),
        Regex("^9(\\d{9})$"),
    )

    /** "0917 123 4567" -> "+639171234567", or null when invalid. */
    fun normalize(input: String): String? {
        val digits = input.trim().replace(Regex("[\\s\\-.()]"), "")
        return patterns.firstNotNullOfOrNull { it.find(digits)?.groupValues?.get(1) }?.let { "+639$it" }
    }

    fun isValid(input: String) = normalize(input) != null

    /** "+639171234567" -> "0917 123 4567" (anything else is returned unchanged). */
    fun display(number: String?): String {
        val e164 = number?.let { normalize(it) } ?: return number.orEmpty()
        val local = "0" + e164.removePrefix("+63")
        return "${local.substring(0, 4)} ${local.substring(4, 7)} ${local.substring(7)}"
    }

    /**
     * Formats while typing: keeps up to 11 digits, grouped 4-3-4 ("0917 123 4567").
     * Pasted or autofilled "+63 917..." numbers become "0917...".
     */
    fun formatAsTyped(input: String): String {
        val all = input.filter { it.isDigit() }
        val international = all.startsWith("63") && (input.trim().startsWith("+") || all.length >= 12)
        val digits = (if (international) "0" + all.drop(2) else all).take(11)
        return buildString {
            digits.forEachIndexed { i, c ->
                if (i == 4 || i == 7) append(' ')
                append(c)
            }
        }
    }
}

/** API timestamps (ISO 8601) shown in the phone's time zone. */
object Dates {
    private val display = DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm a", Locale.US)

    fun parseMillis(iso: String?): Long? = try {
        iso?.let { OffsetDateTime.parse(it).toInstant().toEpochMilli() }
    } catch (_: DateTimeParseException) {
        null
    }

    fun display(iso: String?, zone: ZoneId = ZoneId.systemDefault()): String? = try {
        iso?.let { OffsetDateTime.parse(it).atZoneSameInstant(zone).format(display) }
    } catch (_: DateTimeParseException) {
        null
    }
}
