package dev.velkipo.vetoring.core.telephony

object PhoneNumberNormalizer {
    /**
     * Normalizes a raw tel: URI or user-typed phone string into compact digits with optional leading '+'.
     * Strips formatting spaces, dashes, parentheses, and 'tel:' scheme.
     */
    fun normalize(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val withoutScheme = raw.removePrefix("tel:").substringBefore(';').trim()
        if (withoutScheme.isBlank()) return null

        val sb = StringBuilder(withoutScheme.length)
        withoutScheme.forEachIndexed { index, ch ->
            when {
                ch == '+' && sb.isEmpty() -> sb.append(ch)
                ch.isDigit() -> sb.append(ch)
                index == 0 && ch == '0' && withoutScheme.startsWith("00") -> {
                    // Keep digits; caller or country helper can interpret 00 prefix later
                    sb.append(ch)
                }
            }
        }
        val result = sb.toString()
        return if (result.none { it.isDigit() }) null else result
    }
}
