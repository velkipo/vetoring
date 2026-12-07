package dev.velkipo.vetoring.core.screening

import dev.velkipo.vetoring.core.data.db.FilterListEntryEntity
import dev.velkipo.vetoring.core.data.db.ListType
import dev.velkipo.vetoring.core.data.db.PatternMatchType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNumberMatcherTest {

    @Test
    fun normalizePattern_stripsFormattingAndConvertsDoubleZero() {
        assertEquals("+34912345678", PhoneNumberMatcher.normalizePattern("00 34 912-345-678", PatternMatchType.EXACT))
        assertEquals("+3491*", PhoneNumberMatcher.normalizePattern("+34 91 *", PatternMatchType.WILDCARD))
        assertEquals("+34910????", PhoneNumberMatcher.normalizePattern("+34-910-????", PatternMatchType.WILDCARD))
        assertEquals("902123456", PhoneNumberMatcher.normalizePattern("tel:902*123*456", PatternMatchType.EXACT))
    }

    @Test
    fun areNumbersEquivalent_matchesNationalAndInternationalVariants() {
        assertTrue(PhoneNumberMatcher.areNumbersEquivalent("+34987654321", "987654321"))
        assertTrue(PhoneNumberMatcher.areNumbersEquivalent("987654321", "+34987654321"))
        assertTrue(PhoneNumberMatcher.areNumbersEquivalent("0034987654321", "987654321"))
        assertFalse(PhoneNumberMatcher.areNumbersEquivalent("+34987654321", "+33987654321"))
        assertFalse(PhoneNumberMatcher.areNumbersEquivalent("+34987654321", "910000000"))
    }

    @Test
    fun matches_supportsAllPatternMatchTypes() {
        assertTrue(PhoneNumberMatcher.matches("+34910123456", "910123456", PatternMatchType.EXACT))
        assertTrue(PhoneNumberMatcher.matches("+34910123456", "+3491", PatternMatchType.PREFIX))
        assertTrue(PhoneNumberMatcher.matches("+34910123456", "910", PatternMatchType.PREFIX))
        assertTrue(PhoneNumberMatcher.matches("+34910123456", "3456", PatternMatchType.SUFFIX))
        assertTrue(PhoneNumberMatcher.matches("+34910123456", "10123", PatternMatchType.CONTAINS))
        assertTrue(PhoneNumberMatcher.matches("+34910123456", "+34910*", PatternMatchType.WILDCARD))
        assertTrue(PhoneNumberMatcher.matches("+34910123456", "910??????", PatternMatchType.WILDCARD))
        assertFalse(PhoneNumberMatcher.matches("+34910123456", "910?????", PatternMatchType.WILDCARD))
    }

    @Test
    fun findMatchingEntry_returnsMatchingRule() {
        val entries = listOf(
            FilterListEntryEntity(id = 1, scopeId = "GLOBAL", listType = ListType.BLACKLIST, pattern = "902", matchType = PatternMatchType.PREFIX),
            FilterListEntryEntity(id = 2, scopeId = "GLOBAL", listType = ListType.BLACKLIST, pattern = "*9999", matchType = PatternMatchType.WILDCARD)
        )
        val found = PhoneNumberMatcher.findMatchingEntry("+34902112233", entries)
        assertNotNull(found)
        assertEquals(1L, found?.id)

        assertNull(PhoneNumberMatcher.findMatchingEntry("+34666111222", entries))
    }

    @Test
    fun hasConflict_detectsEquivalentExactAndMatchingPatterns() {
        val exactEntry = FilterListEntryEntity(
            id = 1,
            scopeId = "SIM_1",
            listType = ListType.BLACKLIST,
            pattern = "+34987654321",
            matchType = PatternMatchType.EXACT
        )
        assertTrue(PhoneNumberMatcher.hasConflict("987654321", PatternMatchType.EXACT, exactEntry))
        assertTrue(PhoneNumberMatcher.hasConflict("0034987654321", PatternMatchType.EXACT, exactEntry))
        assertFalse(PhoneNumberMatcher.hasConflict("987654321", PatternMatchType.PREFIX, exactEntry))
        assertFalse(PhoneNumberMatcher.hasConflict("+34910000000", PatternMatchType.EXACT, exactEntry))

        val prefixEntry = FilterListEntryEntity(
            id = 2,
            scopeId = "SIM_1",
            listType = ListType.BLACKLIST,
            pattern = "902",
            matchType = PatternMatchType.PREFIX
        )
        assertTrue(PhoneNumberMatcher.hasConflict("902", PatternMatchType.PREFIX, prefixEntry))
        assertFalse(PhoneNumberMatcher.hasConflict("902", PatternMatchType.SUFFIX, prefixEntry))

        val wildcardEntry = FilterListEntryEntity(
            id = 3,
            scopeId = "GLOBAL",
            listType = ListType.WHITELIST,
            pattern = "+3491*",
            matchType = PatternMatchType.WILDCARD
        )
        assertTrue(PhoneNumberMatcher.hasConflict("+34 91-*", PatternMatchType.WILDCARD, wildcardEntry))
        assertFalse(PhoneNumberMatcher.hasConflict("   ", PatternMatchType.WILDCARD, wildcardEntry))
    }

    @Test
    fun edgeCases_shortCodesMultipleCountryCodesAndBlankInputs() {
        // Short 00 code (<= 6 chars) keeps "00", longer 00 converts to "+"
        assertEquals("001122", PhoneNumberMatcher.normalizePattern("001122", PatternMatchType.EXACT))
        assertEquals("+3491234", PhoneNumberMatcher.normalizePattern("003491234", PatternMatchType.EXACT))

        // Plus only allowed at leading position
        assertEquals("+34611223344", PhoneNumberMatcher.normalizePattern("+34+611223344", PatternMatchType.EXACT))

        // Short national numbers (< 7 digits) must NOT match arbitrary country-prefixed numbers
        assertFalse(PhoneNumberMatcher.areNumbersEquivalent("+3498765", "98765"))
        // 1-, 2-, and 3-digit country codes work cleanly for 7+ digit national numbers
        assertTrue(PhoneNumberMatcher.areNumbersEquivalent("+12025550143", "2025550143"))
        assertTrue(PhoneNumberMatcher.areNumbersEquivalent("+351912345678", "912345678"))
        assertFalse(PhoneNumberMatcher.areNumbersEquivalent(null, "912345678"))
        assertFalse(PhoneNumberMatcher.areNumbersEquivalent("   ", "912345678"))

        // Blank or punctuation-only patterns never match
        assertEquals("", PhoneNumberMatcher.normalizePattern("+", PatternMatchType.EXACT))
        assertFalse(PhoneNumberMatcher.matches("+34611223344", "---", PatternMatchType.CONTAINS))
        assertFalse(PhoneNumberMatcher.matches("+34611223344", "+", PatternMatchType.PREFIX))
        assertFalse(PhoneNumberMatcher.matches(null, "611", PatternMatchType.PREFIX))
        assertFalse(PhoneNumberMatcher.matches("   ", "611", PatternMatchType.PREFIX))

        // Wildcard without '+' matches internationalized incoming via national candidates; with '+' requires '+'
        assertTrue(PhoneNumberMatcher.matches("0034910998877", "910*", PatternMatchType.WILDCARD))
        assertTrue(PhoneNumberMatcher.matches("+34910998877", "+34910??????", PatternMatchType.WILDCARD))
        assertFalse(PhoneNumberMatcher.matches("910998877", "+34910*", PatternMatchType.WILDCARD))
    }
}
