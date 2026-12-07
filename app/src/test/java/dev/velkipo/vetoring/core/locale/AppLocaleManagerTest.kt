package dev.velkipo.vetoring.core.locale

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class AppLocaleManagerTest {

    @Test
    fun `matches exact and base language tags against available locales`() {
        val available = listOf("en", "es-ES")
        assertEquals("es-ES", AppLocaleManager.matchTag("es-ES", available))
        assertEquals("es-ES", AppLocaleManager.matchTag("es", available))
        assertEquals("en", AppLocaleManager.matchTag("en-US", available))
        assertNull(AppLocaleManager.matchTag("fr-FR", available))
        assertNull(AppLocaleManager.matchTag(null, available))
    }

    @Test
    fun `formats native locale display names with capitalized first letter`() {
        val en = AppLocaleManager.formatNativeDisplayName(Locale.forLanguageTag("en"))
        val es = AppLocaleManager.formatNativeDisplayName(Locale.forLanguageTag("es-ES"))
        assertTrue(en.first().isUpperCase())
        assertTrue(es.first().isUpperCase())
        assertTrue(en.contains("English", ignoreCase = true))
        assertTrue(es.contains("Español", ignoreCase = true))
    }
}
