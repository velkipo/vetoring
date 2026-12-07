package dev.velkipo.vetoring.core.screening

import dev.velkipo.vetoring.core.data.db.AppConfigEntity
import dev.velkipo.vetoring.core.data.db.CallHistoryEntity
import dev.velkipo.vetoring.core.data.db.CallVerdict
import dev.velkipo.vetoring.core.data.db.FilterListEntryEntity
import dev.velkipo.vetoring.core.data.db.FilterMode
import dev.velkipo.vetoring.core.data.db.ListType
import dev.velkipo.vetoring.core.data.db.PatternMatchType
import dev.velkipo.vetoring.core.data.db.ScopeIds
import dev.velkipo.vetoring.core.data.db.ScopeSettingsEntity
import dev.velkipo.vetoring.core.data.db.ScreeningReason
import dev.velkipo.vetoring.core.data.db.VetoAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class CallScreeningEngineTest {

    private fun baseInput(
        number: String? = "+34611223344",
        isHidden: Boolean = false,
        isIncoming: Boolean = true
    ) = ScreeningInput(
        isIncoming = isIncoming,
        normalizedNumber = number,
        isHiddenNumber = isHidden,
        slotIndex = 0,
        subscriptionId = 5
    )

    @Test
    fun scopeResolution_respectsGlobalAndPerEsimNonDestructively() {
        val existing = setOf(ScopeIds.GLOBAL, ScopeIds.SIM_1, ScopeIds.SIM_2, "SUB_8")
        val perSimConfig = AppConfigEntity(useGlobalConfigForAllSims = false, useSharedListsForAllSims = false)
        val globalConfig = AppConfigEntity(useGlobalConfigForAllSims = true, useSharedListsForAllSims = false)

        assertEquals(
            "SUB_8",
            CallScreeningEngine.resolveEffectiveScopes(perSimConfig, slotIndex = 1, subscriptionId = 8, existing).settingsScopeId
        )
        assertEquals(
            ScopeIds.SIM_1,
            CallScreeningEngine.resolveEffectiveScopes(perSimConfig, slotIndex = 0, subscriptionId = 5, existing).settingsScopeId
        )
        assertEquals(
            ScopeIds.GLOBAL,
            CallScreeningEngine.resolveEffectiveScopes(globalConfig, slotIndex = 0, subscriptionId = 5, existing).settingsScopeId
        )

        val simSettings = ScopeSettingsEntity(scopeId = ScopeIds.SIM_1, useSharedLists = true)
        assertEquals(ScopeIds.GLOBAL, CallScreeningEngine.resolveListsScopeId(perSimConfig, simSettings))
    }

    @Test
    fun allFilterModes_behaveAsExpected() {
        val black = listOf(
            FilterListEntryEntity(scopeId = ScopeIds.SIM_1, listType = ListType.BLACKLIST, pattern = "+34611223344", matchType = PatternMatchType.EXACT)
        )
        val white = listOf(
            FilterListEntryEntity(scopeId = ScopeIds.SIM_1, listType = ListType.WHITELIST, pattern = "+3491*", matchType = PatternMatchType.WILDCARD)
        )

        // 1. DISABLED
        assertEquals(
            CallVerdict.ALLOW,
            CallScreeningEngine.evaluate(
                baseInput(),
                ScopeSettingsEntity(ScopeIds.SIM_1, filterMode = FilterMode.DISABLED),
                white,
                black,
                isInContacts = false,
                hasRecentRepeatCall = false
            ).verdict
        )

        // 2. BLOCK_ALL + SILENCE action
        val blockAllDecision = CallScreeningEngine.evaluate(
            baseInput("+34910001122"),
            ScopeSettingsEntity(ScopeIds.SIM_1, filterMode = FilterMode.BLOCK_ALL, vetoAction = VetoAction.SILENCE),
            white,
            black,
            isInContacts = true,
            hasRecentRepeatCall = false
        )
        assertEquals(CallVerdict.SILENCE, blockAllDecision.verdict)
        assertEquals(ScreeningReason.BLOCK_ALL, blockAllDecision.reason)

        // 3. BLACKLIST
        assertEquals(
            CallVerdict.REJECT,
            CallScreeningEngine.evaluate(
                baseInput("+34611223344"),
                ScopeSettingsEntity(ScopeIds.SIM_1, filterMode = FilterMode.BLACKLIST),
                white,
                black,
                isInContacts = true,
                hasRecentRepeatCall = false
            ).verdict
        )

        // 4. BLACKLIST_ALLOW_CONTACTS
        assertEquals(
            CallVerdict.ALLOW,
            CallScreeningEngine.evaluate(
                baseInput("+34611223344"),
                ScopeSettingsEntity(ScopeIds.SIM_1, filterMode = FilterMode.BLACKLIST_ALLOW_CONTACTS),
                white,
                black,
                isInContacts = true,
                hasRecentRepeatCall = false
            ).verdict
        )

        // 5. WHITELIST_ONLY
        assertEquals(
            CallVerdict.ALLOW,
            CallScreeningEngine.evaluate(
                baseInput("+34910123456"),
                ScopeSettingsEntity(ScopeIds.SIM_1, filterMode = FilterMode.WHITELIST_ONLY),
                white,
                black,
                isInContacts = false,
                hasRecentRepeatCall = false
            ).verdict
        )
        assertEquals(
            CallVerdict.REJECT,
            CallScreeningEngine.evaluate(
                baseInput("+34600000000"),
                ScopeSettingsEntity(ScopeIds.SIM_1, filterMode = FilterMode.WHITELIST_ONLY),
                white,
                black,
                isInContacts = false,
                hasRecentRepeatCall = false
            ).verdict
        )

        // 6. CONTACTS_ONLY
        assertEquals(
            CallVerdict.ALLOW,
            CallScreeningEngine.evaluate(
                baseInput("+34600000000"),
                ScopeSettingsEntity(ScopeIds.SIM_1, filterMode = FilterMode.CONTACTS_ONLY),
                white,
                black,
                isInContacts = true,
                hasRecentRepeatCall = false
            ).verdict
        )

        // 7. CONTACTS_AND_WHITELIST
        assertEquals(
            CallVerdict.ALLOW,
            CallScreeningEngine.evaluate(
                baseInput("+34910123456"),
                ScopeSettingsEntity(ScopeIds.SIM_1, filterMode = FilterMode.CONTACTS_AND_WHITELIST),
                white,
                black,
                isInContacts = false,
                hasRecentRepeatCall = false
            ).verdict
        )

        // 8. CONTACTS_EXCEPT_BLACKLIST
        val contactsExceptBlack = CallScreeningEngine.evaluate(
            baseInput("+34611223344"),
            ScopeSettingsEntity(ScopeIds.SIM_1, filterMode = FilterMode.CONTACTS_EXCEPT_BLACKLIST),
            white,
            black,
            isInContacts = true,
            hasRecentRepeatCall = false
        )
        assertEquals(CallVerdict.REJECT, contactsExceptBlack.verdict)
        assertEquals(ScreeningReason.BLACKLIST, contactsExceptBlack.reason)

        // 9. CUSTOM mode (Whitelist + Blacklist, Contacts disabled, veto rest)
        val customAllowWhitelist = CallScreeningEngine.evaluate(
            baseInput("+34910123456"),
            ScopeSettingsEntity(
                ScopeIds.SIM_1,
                filterMode = FilterMode.CUSTOM,
                customUseWhitelist = true,
                customUseBlacklist = true,
                customUseContacts = false,
                customBlockUnknown = true
            ),
            white,
            black,
            isInContacts = false,
            hasRecentRepeatCall = false
        )
        assertEquals(CallVerdict.ALLOW, customAllowWhitelist.verdict)

        val customVetoUnknown = CallScreeningEngine.evaluate(
            baseInput("+34699887766"),
            ScopeSettingsEntity(
                ScopeIds.SIM_1,
                filterMode = FilterMode.CUSTOM,
                customUseWhitelist = true,
                customUseBlacklist = true,
                customUseContacts = false,
                customBlockUnknown = true
            ),
            white,
            black,
            isInContacts = true, // Contacts turned off in custom mode
            hasRecentRepeatCall = false
        )
        assertEquals(CallVerdict.REJECT, customVetoUnknown.verdict)
        assertEquals(ScreeningReason.CUSTOM_FALLBACK_VETO, customVetoUnknown.reason)
    }

    @Test
    fun fixedPriorityOrder_whitelistBeatsBlacklistBeatsContacts() {
        // Number matches BOTH blacklist (+3491*) AND whitelist (+34910123456) AND is in contacts!
        val black = listOf(
            FilterListEntryEntity(scopeId = ScopeIds.GLOBAL, listType = ListType.BLACKLIST, pattern = "+3491*", matchType = PatternMatchType.WILDCARD)
        )
        val white = listOf(
            FilterListEntryEntity(scopeId = ScopeIds.GLOBAL, listType = ListType.WHITELIST, pattern = "+34910123456", matchType = PatternMatchType.EXACT)
        )

        // Whitelist beats Blacklist & Contacts -> ALLOW (WHITELIST)
        val whitelistWins = CallScreeningEngine.evaluate(
            baseInput("+34910123456"),
            ScopeSettingsEntity(
                ScopeIds.GLOBAL,
                filterMode = FilterMode.CUSTOM,
                customUseWhitelist = true,
                customUseBlacklist = true,
                customUseContacts = true,
                customBlockUnknown = true
            ),
            white,
            black,
            isInContacts = true,
            hasRecentRepeatCall = false
        )
        assertEquals(CallVerdict.ALLOW, whitelistWins.verdict)
        assertEquals(ScreeningReason.WHITELIST, whitelistWins.reason)

        // Blacklist beats Contacts even if stale priorityOrder exists -> REJECT (BLACKLIST)
        val blacklistBeatsContacts = CallScreeningEngine.evaluate(
            baseInput("+34919999999"),
            ScopeSettingsEntity(
                ScopeIds.GLOBAL,
                filterMode = FilterMode.CUSTOM,
                customUseWhitelist = true,
                customUseBlacklist = true,
                customUseContacts = true,
                customBlockUnknown = true,
                priorityOrder = "CONTACTS,BLACKLIST,WHITELIST"
            ),
            white,
            black,
            isInContacts = true,
            hasRecentRepeatCall = false
        )
        assertEquals(CallVerdict.REJECT, blacklistBeatsContacts.verdict)
        assertEquals(ScreeningReason.BLACKLIST, blacklistBeatsContacts.reason)
    }

    @Test
    fun repeatCallAndScheduleAndHiddenNumber_precedenceWorks() {
        val settings = ScopeSettingsEntity(
            scopeId = ScopeIds.GLOBAL,
            filterMode = FilterMode.BLOCK_ALL,
            blockHiddenNumbers = true,
            repeatCallExceptionEnabled = true,
            scheduleEnabled = true,
            scheduleDaysMask = 0b1111111,
            scheduleStartMinute = 8 * 60,
            scheduleEndMinute = 18 * 60
        )

        // Outside schedule -> ALLOW
        val outside = CallScreeningEngine.evaluate(
            baseInput(),
            settings,
            emptyList(),
            emptyList(),
            isInContacts = false,
            hasRecentRepeatCall = false,
            now = LocalDateTime.of(2026, 12, 1, 21, 0)
        )
        assertEquals(CallVerdict.ALLOW, outside.verdict)
        assertEquals(ScreeningReason.OUTSIDE_SCHEDULE, outside.reason)

        // Inside schedule + repeat call -> ALLOW
        val repeat = CallScreeningEngine.evaluate(
            baseInput(),
            settings,
            emptyList(),
            emptyList(),
            isInContacts = false,
            hasRecentRepeatCall = true,
            now = LocalDateTime.of(2026, 12, 1, 12, 0)
        )
        assertEquals(CallVerdict.ALLOW, repeat.verdict)
        assertEquals(ScreeningReason.REPEAT_CALL_EXEMPTION, repeat.reason)

        // Hidden number even with blacklist mode -> REJECT
        val hidden = CallScreeningEngine.evaluate(
            baseInput(number = null, isHidden = true),
            settings.copy(filterMode = FilterMode.BLACKLIST, blockHiddenNumbers = true, scheduleEnabled = false),
            emptyList(),
            emptyList(),
            isInContacts = false,
            hasRecentRepeatCall = true
        )
        assertEquals(CallVerdict.REJECT, hidden.verdict)
        assertEquals(ScreeningReason.HIDDEN_NUMBER, hidden.reason)
    }

    @Test
    fun repeatCallThreshold_countsEquivalentNumbersAndAppliesMinCount() {
        val recentHistory = listOf(
            historyItem("+34611223344"),
            historyItem("0034611223344"),
            historyItem("699000111"),
            historyItem(null)
        )

        val priorMatches = CallScreeningEngine.countRecentMatchingCalls(recentHistory, "611223344")
        assertEquals(2, priorMatches)
        assertEquals(0, CallScreeningEngine.countRecentMatchingCalls(recentHistory, null))
        assertEquals(0, CallScreeningEngine.countRecentMatchingCalls(recentHistory, "  "))

        // Default minCount = 2 -> 1 prior call allows the 2nd incoming call
        assertFalse(CallScreeningEngine.hasMetRepeatCallThreshold(priorMatchingCallsInWindow = 0, repeatCallMinCount = 2))
        assertTrue(CallScreeningEngine.hasMetRepeatCallThreshold(priorMatchingCallsInWindow = 1, repeatCallMinCount = 2))

        // minCount = 3 -> requires 2 prior calls so the 3rd call passes
        assertFalse(CallScreeningEngine.hasMetRepeatCallThreshold(priorMatchingCallsInWindow = 1, repeatCallMinCount = 3))
        assertTrue(CallScreeningEngine.hasMetRepeatCallThreshold(priorMatchingCallsInWindow = 2, repeatCallMinCount = 3))

        // Clamping lower (< 2) and upper (> 10) bounds
        assertFalse(CallScreeningEngine.hasMetRepeatCallThreshold(priorMatchingCallsInWindow = 0, repeatCallMinCount = 1))
        assertTrue(CallScreeningEngine.hasMetRepeatCallThreshold(priorMatchingCallsInWindow = 1, repeatCallMinCount = 1))
        assertFalse(CallScreeningEngine.hasMetRepeatCallThreshold(priorMatchingCallsInWindow = 8, repeatCallMinCount = 15))
        assertTrue(CallScreeningEngine.hasMetRepeatCallThreshold(priorMatchingCallsInWindow = 9, repeatCallMinCount = 15))
    }

    @Test
    fun repeatCallThreshold_fullRangeTwoThroughTen_enforcesExactBoundary() {
        for (minCount in CallScreeningEngine.MIN_REPEAT_CALL_COUNT..CallScreeningEngine.MAX_REPEAT_CALL_COUNT) {
            assertFalse(
                "minCount=$minCount should NOT trigger at prior=${minCount - 2}",
                CallScreeningEngine.hasMetRepeatCallThreshold(
                    priorMatchingCallsInWindow = minCount - 2,
                    repeatCallMinCount = minCount
                )
            )
            assertTrue(
                "minCount=$minCount MUST trigger at prior=${minCount - 1}",
                CallScreeningEngine.hasMetRepeatCallThreshold(
                    priorMatchingCallsInWindow = minCount - 1,
                    repeatCallMinCount = minCount
                )
            )
            assertTrue(
                "minCount=$minCount MUST stay true above threshold at prior=$minCount",
                CallScreeningEngine.hasMetRepeatCallThreshold(
                    priorMatchingCallsInWindow = minCount,
                    repeatCallMinCount = minCount
                )
            )
        }
    }

    @Test
    fun outgoingCalls_areNeverScreenedAcrossAllModesAndHiddenFlags() {
        val black = listOf(
            FilterListEntryEntity(scopeId = ScopeIds.GLOBAL, listType = ListType.BLACKLIST, pattern = "+34611223344", matchType = PatternMatchType.EXACT)
        )
        FilterMode.entries.forEach { mode ->
            val decision = CallScreeningEngine.evaluate(
                input = baseInput(number = null, isHidden = true, isIncoming = false),
                settings = ScopeSettingsEntity(
                    scopeId = ScopeIds.GLOBAL,
                    filterMode = mode,
                    vetoAction = VetoAction.REJECT,
                    blockHiddenNumbers = true,
                    customBlockUnknown = true
                ),
                whitelist = emptyList(),
                blacklist = black,
                isInContacts = false,
                hasRecentRepeatCall = false
            )
            assertEquals(CallVerdict.ALLOW, decision.verdict)
            assertEquals(ScreeningReason.OUTGOING_CALL, decision.reason)
        }
    }

    @Test
    fun hiddenNumbers_respectFlagDefaultBlockingAndNeverBypassViaRepeatCalls() {
        val hiddenInput = baseInput(number = null, isHidden = true)

        // BLACKLIST + blockHidden=false -> ALLOW
        val allowedHidden = CallScreeningEngine.evaluate(
            hiddenInput,
            ScopeSettingsEntity(ScopeIds.GLOBAL, filterMode = FilterMode.BLACKLIST, blockHiddenNumbers = false),
            emptyList(),
            emptyList(),
            isInContacts = false,
            hasRecentRepeatCall = false
        )
        assertEquals(CallVerdict.ALLOW, allowedHidden.verdict)
        assertEquals(ScreeningReason.DEFAULT_ALLOW, allowedHidden.reason)

        // Modes that block unknown callers block hidden numbers even if blockHiddenNumbers=false,
        // and hidden numbers must NEVER trigger repeatCallExceptionEnabled!
        listOf(
            FilterMode.BLOCK_ALL to ScreeningReason.BLOCK_ALL,
            FilterMode.WHITELIST_ONLY to ScreeningReason.HIDDEN_NUMBER,
            FilterMode.CONTACTS_ONLY to ScreeningReason.HIDDEN_NUMBER,
            FilterMode.CONTACTS_AND_WHITELIST to ScreeningReason.HIDDEN_NUMBER,
            FilterMode.CONTACTS_EXCEPT_BLACKLIST to ScreeningReason.HIDDEN_NUMBER
        ).forEach { (mode, expectedReason) ->
            val decision = CallScreeningEngine.evaluate(
                hiddenInput,
                ScopeSettingsEntity(
                    scopeId = ScopeIds.SIM_2,
                    filterMode = mode,
                    vetoAction = VetoAction.SILENCE,
                    skipSystemNotification = false,
                    blockHiddenNumbers = false,
                    repeatCallExceptionEnabled = true
                ),
                emptyList(),
                emptyList(),
                isInContacts = true,
                hasRecentRepeatCall = true
            )
            assertEquals("mode=$mode verdict", CallVerdict.SILENCE, decision.verdict)
            assertEquals("mode=$mode reason", expectedReason, decision.reason)
            assertFalse(decision.skipSystemNotification)
            assertEquals(ScopeIds.SIM_2, decision.appliedScopeId)
        }
    }

    @Test
    fun blacklistAllowContacts_vs_contactsExceptBlacklist_handlesContactAlsoInBlacklist() {
        val number = "+34611223344"
        val black = listOf(
            FilterListEntryEntity(scopeId = ScopeIds.GLOBAL, listType = ListType.BLACKLIST, pattern = number, matchType = PatternMatchType.EXACT)
        )

        // BLACKLIST_ALLOW_CONTACTS: Contacts beat Blacklist -> ALLOW
        val allowSaved = CallScreeningEngine.evaluate(
            baseInput(number),
            ScopeSettingsEntity(ScopeIds.GLOBAL, filterMode = FilterMode.BLACKLIST_ALLOW_CONTACTS),
            emptyList(),
            black,
            isInContacts = true,
            hasRecentRepeatCall = false
        )
        assertEquals(CallVerdict.ALLOW, allowSaved.verdict)
        assertEquals(ScreeningReason.CONTACTS_ALLOWED, allowSaved.reason)

        // CONTACTS_EXCEPT_BLACKLIST: Blacklist beats Contacts -> REJECT
        val vetoBlackContact = CallScreeningEngine.evaluate(
            baseInput(number),
            ScopeSettingsEntity(ScopeIds.GLOBAL, filterMode = FilterMode.CONTACTS_EXCEPT_BLACKLIST),
            emptyList(),
            black,
            isInContacts = true,
            hasRecentRepeatCall = false
        )
        assertEquals(CallVerdict.REJECT, vetoBlackContact.verdict)
        assertEquals(ScreeningReason.BLACKLIST, vetoBlackContact.reason)
        assertEquals(number, vetoBlackContact.matchedPattern)

        // CONTACTS_EXCEPT_BLACKLIST: Unknown caller not in blacklist -> still blocked (CONTACTS_NOT_IN_LIST)
        val vetoStranger = CallScreeningEngine.evaluate(
            baseInput("+34699999999"),
            ScopeSettingsEntity(ScopeIds.GLOBAL, filterMode = FilterMode.CONTACTS_EXCEPT_BLACKLIST),
            emptyList(),
            black,
            isInContacts = false,
            hasRecentRepeatCall = false
        )
        assertEquals(CallVerdict.REJECT, vetoStranger.verdict)
        assertEquals(ScreeningReason.CONTACTS_NOT_IN_LIST, vetoStranger.reason)
    }

    @Test
    fun customMode_matrixEvaluatesEnabledTogglesAndFallback() {
        val white = listOf(
            FilterListEntryEntity(scopeId = ScopeIds.GLOBAL, listType = ListType.WHITELIST, pattern = "910*", matchType = PatternMatchType.WILDCARD)
        )
        val black = listOf(
            FilterListEntryEntity(scopeId = ScopeIds.GLOBAL, listType = ListType.BLACKLIST, pattern = "807", matchType = PatternMatchType.PREFIX)
        )

        // Whitelist disabled, Contacts enabled, customBlockUnknown=false -> contact allowed, unknown allowed
        val allowByDefault = CallScreeningEngine.evaluate(
            baseInput("+34600112233"),
            ScopeSettingsEntity(
                ScopeIds.GLOBAL,
                filterMode = FilterMode.CUSTOM,
                customUseWhitelist = false,
                customUseBlacklist = true,
                customUseContacts = true,
                customBlockUnknown = false
            ),
            white,
            black,
            isInContacts = false,
            hasRecentRepeatCall = false
        )
        assertEquals(CallVerdict.ALLOW, allowByDefault.verdict)
        assertEquals(ScreeningReason.DEFAULT_ALLOW, allowByDefault.reason)

        // Whitelist disabled, Blacklist disabled -> whitelist number is NOT protected when customBlockUnknown=true
        val vetoIgnoredWhitelist = CallScreeningEngine.evaluate(
            baseInput("+34910123456"),
            ScopeSettingsEntity(
                ScopeIds.GLOBAL,
                filterMode = FilterMode.CUSTOM,
                vetoAction = VetoAction.SILENCE,
                customUseWhitelist = false,
                customUseBlacklist = false,
                customUseContacts = false,
                customBlockUnknown = true
            ),
            white,
            black,
            isInContacts = true,
            hasRecentRepeatCall = false
        )
        assertEquals(CallVerdict.SILENCE, vetoIgnoredWhitelist.verdict)
        assertEquals(ScreeningReason.CUSTOM_FALLBACK_VETO, vetoIgnoredWhitelist.reason)
    }

    @Test
    fun scopeResolution_handlesNullSlotUnknownSubscriptionAndPerSimSharedLists() {
        val existing = setOf(ScopeIds.GLOBAL, ScopeIds.SIM_1, ScopeIds.SIM_2, "SUB_12")
        val perSimConfig = AppConfigEntity(useGlobalConfigForAllSims = false, useSharedListsForAllSims = false)

        // Null subscription + null slot falls back cleanly to GLOBAL
        assertEquals(
            ScopeIds.GLOBAL,
            CallScreeningEngine.resolveEffectiveScopes(perSimConfig, slotIndex = null, subscriptionId = null, existing).settingsScopeId
        )
        // Unknown subscriptionId falls back to physical slot scope
        assertEquals(
            ScopeIds.SIM_2,
            CallScreeningEngine.resolveEffectiveScopes(perSimConfig, slotIndex = 1, subscriptionId = 999, existing).settingsScopeId
        )
        // Linked eSIM subscription takes precedence over slot
        assertEquals(
            "SUB_12",
            CallScreeningEngine.resolveEffectiveScopes(perSimConfig, slotIndex = 1, subscriptionId = 12, existing).settingsScopeId
        )
        // Shared lists resolution: global flag overrides per-SIM flag
        val sharedGlobalConfig = AppConfigEntity(useGlobalConfigForAllSims = false, useSharedListsForAllSims = true)
        assertEquals(
            ScopeIds.GLOBAL,
            CallScreeningEngine.resolveListsScopeId(sharedGlobalConfig, ScopeSettingsEntity(ScopeIds.SIM_2, useSharedLists = false))
        )
        assertEquals(
            ScopeIds.SIM_2,
            CallScreeningEngine.resolveListsScopeId(perSimConfig, ScopeSettingsEntity(ScopeIds.SIM_2, useSharedLists = false))
        )
    }

    private fun historyItem(normalizedNumber: String?) = CallHistoryEntity(
        timestampEpochMs = 1_700_000_000_000L,
        rawHandle = normalizedNumber?.let { "tel:$it" },
        normalizedNumber = normalizedNumber,
        contactName = null,
        handlePresentation = "ALLOWED",
        resolvedSubscriptionId = 5,
        resolvedSlotIndex = 0,
        resolvedSimName = "SIM 1",
        appliedScopeId = ScopeIds.GLOBAL,
        verdict = CallVerdict.REJECT,
        reason = ScreeningReason.BLOCK_ALL,
        matchedPattern = null,
        elapsedMs = 12L
    )
}
