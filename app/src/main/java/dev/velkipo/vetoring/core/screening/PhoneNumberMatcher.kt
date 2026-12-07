package dev.velkipo.vetoring.core.screening

import dev.velkipo.vetoring.core.data.db.FilterListEntryEntity
import dev.velkipo.vetoring.core.data.db.PatternMatchType

object PhoneNumberMatcher {

    /**
     * Normalizes an entry pattern while preserving '*' and '?' for WILDCARD mode.
     */
    fun normalizePattern(raw: String, matchType: PatternMatchType): String {
        val trimmed = raw.removePrefix("tel:").substringBefore(';').trim()
        val sb = StringBuilder(trimmed.length)
        trimmed.forEach { ch ->
            when {
                ch == '+' && sb.isEmpty() -> sb.append(ch)
                ch.isDigit() -> sb.append(ch)
                matchType == PatternMatchType.WILDCARD && (ch == '*' || ch == '?') -> sb.append(ch)
            }
        }
        val result = sb.toString()
        return if (result == "+") "" else normalizeDoubleZero(result)
    }

    /**
     * Converts leading "00" international prefix to "+" when length looks like an international number.
     */
    fun normalizeDoubleZero(number: String): String =
        if (number.startsWith("00") && number.length > 6) {
            "+" + number.drop(2)
        } else {
            number
        }

    fun areNumbersEquivalent(aRaw: String?, bRaw: String?): Boolean {
        val a = aRaw?.let { normalizeDoubleZero(it) }?.ifBlank { null } ?: return false
        val b = bRaw?.let { normalizeDoubleZero(it) }?.ifBlank { null } ?: return false

        if (a == b) return true

        val aIntl = a.startsWith("+")
        val bIntl = b.startsWith("+")
        if (aIntl && bIntl) return false

        val intlDigits = (if (aIntl) a else b).removePrefix("+")
        val natDigits = if (aIntl) b else a
        if (aIntl == bIntl) return false

        // Compare national number against international number with 1..3 digit country code
        val ccLen = intlDigits.length - natDigits.length
        return natDigits.length >= 7 && ccLen in 1..3 && intlDigits.endsWith(natDigits)
    }

    /**
     * Checks whether [normalizedPattern] + [matchType] conflicts with an [existing] entry in the same scope
     * (either the same list or the opposite Blacklist/Whitelist).
     */
    fun hasConflict(
        normalizedPattern: String,
        matchType: PatternMatchType,
        existing: FilterListEntryEntity
    ): Boolean {
        val pattern = normalizePattern(normalizedPattern, matchType).ifBlank { return false }
        return if (matchType == PatternMatchType.EXACT && existing.matchType == PatternMatchType.EXACT) {
            areNumbersEquivalent(pattern, existing.pattern)
        } else {
            pattern == existing.pattern && matchType == existing.matchType
        }
    }

    fun findMatchingEntry(
        incomingNormalized: String?,
        entries: List<FilterListEntryEntity>
    ): FilterListEntryEntity? {
        val incoming = incomingNormalized?.let { normalizeDoubleZero(it) }?.ifBlank { null } ?: return null
        return entries.firstOrNull { matches(incoming, it.pattern, it.matchType) }
    }

    fun matches(
        incomingNormalized: String?,
        rawPattern: String,
        matchType: PatternMatchType
    ): Boolean {
        val incoming = incomingNormalized?.let { normalizeDoubleZero(it) }?.ifBlank { null } ?: return false
        val pattern = normalizePattern(rawPattern, matchType).ifBlank { return false }

        val incomingDigits = incoming.removePrefix("+")
        val nationalCandidates = buildNationalCandidates(incoming)

        return when (matchType) {
            PatternMatchType.EXACT -> areNumbersEquivalent(incoming, pattern)

            PatternMatchType.PREFIX -> {
                if (pattern.startsWith("+")) {
                    incoming.startsWith(pattern)
                } else {
                    incomingDigits.startsWith(pattern) || nationalCandidates.any { it.startsWith(pattern) }
                }
            }

            PatternMatchType.SUFFIX -> {
                val pDigits = pattern.removePrefix("+")
                incomingDigits.endsWith(pDigits)
            }

            PatternMatchType.CONTAINS -> {
                if (pattern.startsWith("+")) {
                    incoming.contains(pattern)
                } else {
                    incomingDigits.contains(pattern)
                }
            }

            PatternMatchType.WILDCARD -> {
                val regex = wildcardToRegex(pattern)
                if (pattern.startsWith("+")) {
                    regex.matches(incoming)
                } else {
                    regex.matches(incoming) ||
                        regex.matches(incomingDigits) ||
                        nationalCandidates.any { regex.matches(it) }
                }
            }
        }
    }

    private fun buildNationalCandidates(normalized: String): List<String> {
        if (!normalized.startsWith("+")) return emptyList()
        val digits = normalized.removePrefix("+")
        val out = mutableListOf<String>()
        for (ccLen in 1..3) {
            if (digits.length - ccLen >= 6) {
                out.add(digits.substring(ccLen))
            }
        }
        return out
    }

    private fun wildcardToRegex(pattern: String): Regex {
        val sb = StringBuilder("^")
        pattern.forEach { ch ->
            when (ch) {
                '*' -> sb.append(".*")
                '?' -> sb.append('.')
                '+' -> sb.append("\\+")
                else -> sb.append(Regex.escape(ch.toString()))
            }
        }
        sb.append("$")
        return Regex(sb.toString())
    }
}
