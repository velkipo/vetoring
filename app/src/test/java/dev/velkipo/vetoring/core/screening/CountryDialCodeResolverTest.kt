package dev.velkipo.vetoring.core.screening

import org.junit.Assert.assertEquals
import org.junit.Test

class CountryDialCodeResolverTest {

    @Test
    fun `resolves common country ISO codes to E164 calling prefixes`() {
        assertEquals("+34", CountryDialCodeResolver.callingCodeForIso("es"))
        assertEquals("+44", CountryDialCodeResolver.callingCodeForIso("GB"))
        assertEquals("+1", CountryDialCodeResolver.callingCodeForIso("US"))
        assertEquals("+351", CountryDialCodeResolver.callingCodeForIso("PT"))
        assertEquals("+52", CountryDialCodeResolver.callingCodeForIso("MX"))
    }

    @Test
    fun `falls back cleanly by language when country ISO is unknown`() {
        assertEquals("+34", CountryDialCodeResolver.callingCodeForIso(null, "es"))
        assertEquals("+1", CountryDialCodeResolver.callingCodeForIso("", "en"))
        assertEquals("+33", CountryDialCodeResolver.callingCodeForIso("ZZ", "fr"))
    }
}
