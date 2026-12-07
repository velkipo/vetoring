package dev.velkipo.vetoring.core.telephony

import dev.velkipo.vetoring.core.data.db.FilterMode
import dev.velkipo.vetoring.core.data.db.RulePriorityHelper
import dev.velkipo.vetoring.core.data.db.RulePrioritySource
import dev.velkipo.vetoring.core.data.db.ScopeIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNumberNormalizerTest {

    @Test
    fun `normalizes tel uri with formatting characters`() {
        assertEquals("+34612345678", PhoneNumberNormalizer.normalize("tel:+34 612-34 56 78"))
    }

    @Test
    fun `strips tel parameters spaces parentheses and extra plus signs`() {
        assertEquals("910123456", PhoneNumberNormalizer.normalize("tel:(910) 12.34.56;phone-context=es"))
        assertEquals("+34600112233", PhoneNumberNormalizer.normalize("+34+600112233"))
        assertEquals("0034600112233", PhoneNumberNormalizer.normalize("0034 600 112 233"))
    }

    @Test
    fun `returns null for blank or non digit values`() {
        assertNull(PhoneNumberNormalizer.normalize(null))
        assertNull(PhoneNumberNormalizer.normalize("   "))
        assertNull(PhoneNumberNormalizer.normalize("tel:"))
        assertNull(PhoneNumberNormalizer.normalize("anonymous"))
        assertNull(PhoneNumberNormalizer.normalize("+"))
    }

    @Test
    fun `scope ids map slots and subscriptions consistently`() {
        assertEquals(ScopeIds.SIM_1, ScopeIds.forSlot(0))
        assertEquals(ScopeIds.SIM_2, ScopeIds.forSlot(1))
        assertEquals("SIM_3", ScopeIds.forSlot(2))
        assertEquals("SUB_42", ScopeIds.forSubscription(42))
        assertTrue(ScopeIds.isSubscriptionScope("SUB_42"))
        assertFalse(ScopeIds.isSubscriptionScope(ScopeIds.SIM_1))
    }

    @Test
    fun `rule priority helper resolves defaults partial strings and serialization`() {
        assertEquals(
            listOf(RulePrioritySource.WHITELIST, RulePrioritySource.CONTACTS, RulePrioritySource.BLACKLIST),
            RulePriorityHelper.defaultForMode(FilterMode.BLACKLIST_ALLOW_CONTACTS)
        )
        assertEquals(
            RulePriorityHelper.ALL_DEFAULT,
            RulePriorityHelper.effectiveOrder(FilterMode.CUSTOM, null)
        )
        assertEquals(
            listOf(RulePrioritySource.BLACKLIST, RulePrioritySource.WHITELIST, RulePrioritySource.CONTACTS),
            RulePriorityHelper.effectiveOrder(FilterMode.CUSTOM, "BLACKLIST, INVALID, BLACKLIST, WHITELIST")
        )
        assertEquals(
            "CONTACTS,WHITELIST,BLACKLIST",
            RulePriorityHelper.serialize(listOf(RulePrioritySource.CONTACTS, RulePrioritySource.CONTACTS))
        )
    }
}
