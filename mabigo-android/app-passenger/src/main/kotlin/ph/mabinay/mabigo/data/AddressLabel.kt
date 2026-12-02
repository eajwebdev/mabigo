package ph.mabinay.mabigo.data

/**
 * Shortens a geocoder line to what a Mabinay passenger recognises:
 * "PWHG+RH8, Kabankalan - Mabinay - Bais Rd, Mabinay, 6207 Negros Oriental, Philippines"
 * becomes "Kabankalan - Mabinay - Bais Rd, Mabinay".
 * Drops Plus Codes, the postcode, the province and the country; keeps at most two parts.
 */
object AddressLabel {
    private val plusCode = Regex("^[23456789CFGHJMPQRVWX]{2,8}\\+[23456789CFGHJMPQRVWX]{0,3}$", RegexOption.IGNORE_CASE)
    private val postcode = Regex("^\\d{4}\\s+")
    private val dropped = setOf("philippines", "pilipinas", "negros oriental", "central visayas", "negros island region")

    fun clean(line: String?): String? {
        if (line.isNullOrBlank()) return null
        val parts = line.split(",")
            .map { it.trim().replace(postcode, "") }
            .filter { it.isNotBlank() && !plusCode.matches(it) && it.lowercase() !in dropped }
            .distinct()
        return parts.take(2).joinToString(", ").ifBlank { null }
    }
}
