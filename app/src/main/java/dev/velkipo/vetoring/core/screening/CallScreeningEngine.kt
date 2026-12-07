package dev.velkipo.vetoring.core.screening

import dev.velkipo.vetoring.core.data.db.AppConfigEntity
import dev.velkipo.vetoring.core.data.db.CallHistoryEntity
import dev.velkipo.vetoring.core.data.db.CallVerdict
import dev.velkipo.vetoring.core.data.db.FilterListEntryEntity
import dev.velkipo.vetoring.core.data.db.FilterMode
import dev.velkipo.vetoring.core.data.db.RulePriorityHelper
import dev.velkipo.vetoring.core.data.db.RulePrioritySource
import dev.velkipo.vetoring.core.data.db.ScheduleWindowEntity
import dev.velkipo.vetoring.core.data.db.ScopeIds
import dev.velkipo.vetoring.core.data.db.ScopeSettingsEntity
import dev.velkipo.vetoring.core.data.db.ScreeningReason
import dev.velkipo.vetoring.core.data.db.VetoAction
import java.time.LocalDateTime

data class ScreeningInput(
    val isIncoming: Boolean,
    val normalizedNumber: String?,
    val isHiddenNumber: Boolean,
    val slotIndex: Int?,
    val subscriptionId: Int?
)

data class EffectiveScopes(
    val settingsScopeId: String,
    val listsScopeId: String
)

data class ScreeningDecision(
    val verdict: CallVerdict,
    val reason: ScreeningReason,
    val appliedScopeId: String,
    val matchedPattern: String? = null,
    val skipSystemNotification: Boolean = true,
    val skipSystemCallLog: Boolean = false
)

object CallScreeningEngine {

    const val MIN_REPEAT_CALL_COUNT = 2
    const val MAX_REPEAT_CALL_COUNT = 10

    /**
     * Counts how many prior incoming calls in [recentCalls] match [normalizedNumber].
     */
    fun countRecentMatchingCalls(
        recentCalls: List<CallHistoryEntity>,
        normalizedNumber: String?
    ): Int {
        if (normalizedNumber.isNullOrBlank()) return 0
        return recentCalls.count {
            PhoneNumberMatcher.areNumbersEquivalent(it.normalizedNumber, normalizedNumber)
        }
    }

    /**
     * Returns true when [priorMatchingCallsInWindow] prior calls plus the current incoming call
     * reach at least [repeatCallMinCount] total calls (e.g. minCount=3 allows on the 3rd call).
     */
    fun hasMetRepeatCallThreshold(
        priorMatchingCallsInWindow: Int,
        repeatCallMinCount: Int
    ): Boolean {
        val threshold = repeatCallMinCount.coerceIn(MIN_REPEAT_CALL_COUNT, MAX_REPEAT_CALL_COUNT)
        val requiredPriorCalls = threshold - 1
        return priorMatchingCallsInWindow >= requiredPriorCalls
    }

    fun resolveEffectiveScopes(
        appConfig: AppConfigEntity,
        slotIndex: Int?,
        subscriptionId: Int?,
        existingSettingsScopes: Set<String>
    ): EffectiveScopes {
        val simSpecificScope = when {
            subscriptionId != null && existingSettingsScopes.contains(ScopeIds.forSubscription(subscriptionId)) ->
                ScopeIds.forSubscription(subscriptionId)
            slotIndex != null -> ScopeIds.forSlot(slotIndex)
            else -> ScopeIds.GLOBAL
        }

        val settingsScopeId = if (appConfig.useGlobalConfigForAllSims) {
            ScopeIds.GLOBAL
        } else {
            simSpecificScope
        }

        return EffectiveScopes(
            settingsScopeId = settingsScopeId,
            listsScopeId = ScopeIds.GLOBAL
        )
    }

    fun resolveListsScopeId(
        appConfig: AppConfigEntity,
        effectiveSettings: ScopeSettingsEntity
    ): String = when {
        appConfig.useSharedListsForAllSims -> ScopeIds.GLOBAL
        effectiveSettings.useSharedLists -> ScopeIds.GLOBAL
        else -> effectiveSettings.scopeId
    }

    fun evaluate(
        input: ScreeningInput,
        settings: ScopeSettingsEntity,
        whitelist: List<FilterListEntryEntity>,
        blacklist: List<FilterListEntryEntity>,
        isInContacts: Boolean,
        hasRecentRepeatCall: Boolean,
        scheduleWindows: List<ScheduleWindowEntity> = emptyList(),
        now: LocalDateTime = LocalDateTime.now()
    ): ScreeningDecision {
        val scopeId = settings.scopeId

        if (!input.isIncoming) {
            return ScreeningDecision(
                verdict = CallVerdict.ALLOW,
                reason = ScreeningReason.OUTGOING_CALL,
                appliedScopeId = scopeId
            )
        }

        if (settings.filterMode == FilterMode.DISABLED) {
            return ScreeningDecision(
                verdict = CallVerdict.ALLOW,
                reason = ScreeningReason.DISABLED,
                appliedScopeId = scopeId
            )
        }

        if (!ScheduleEvaluator.shouldScreenNow(now, settings, scheduleWindows)) {
            return ScreeningDecision(
                verdict = CallVerdict.ALLOW,
                reason = ScreeningReason.OUTSIDE_SCHEDULE,
                appliedScopeId = scopeId
            )
        }

        if (!input.isHiddenNumber && settings.repeatCallExceptionEnabled && hasRecentRepeatCall) {
            return ScreeningDecision(
                verdict = CallVerdict.ALLOW,
                reason = ScreeningReason.REPEAT_CALL_EXEMPTION,
                appliedScopeId = scopeId
            )
        }

        fun veto(reason: ScreeningReason, matchedPattern: String? = null): ScreeningDecision =
            ScreeningDecision(
                verdict = when (settings.vetoAction) {
                    VetoAction.REJECT -> CallVerdict.REJECT
                    VetoAction.SILENCE -> CallVerdict.SILENCE
                },
                reason = reason,
                appliedScopeId = scopeId,
                matchedPattern = matchedPattern,
                skipSystemNotification = settings.skipSystemNotification,
                skipSystemCallLog = settings.skipSystemCallLog
            )

        fun allow(reason: ScreeningReason, matchedPattern: String? = null): ScreeningDecision =
            ScreeningDecision(
                verdict = CallVerdict.ALLOW,
                reason = reason,
                appliedScopeId = scopeId,
                matchedPattern = matchedPattern
            )

        val blocksUnknownByDefault = when (settings.filterMode) {
            FilterMode.BLOCK_ALL,
            FilterMode.WHITELIST_ONLY,
            FilterMode.CONTACTS_ONLY,
            FilterMode.CONTACTS_AND_WHITELIST,
            FilterMode.CONTACTS_EXCEPT_BLACKLIST -> true
            FilterMode.CUSTOM -> settings.customBlockUnknown
            FilterMode.DISABLED,
            FilterMode.BLACKLIST,
            FilterMode.BLACKLIST_ALLOW_CONTACTS -> false
        }

        if (input.isHiddenNumber) {
            return if (settings.blockHiddenNumbers || blocksUnknownByDefault) {
                veto(
                    if (settings.filterMode == FilterMode.BLOCK_ALL) {
                        ScreeningReason.BLOCK_ALL
                    } else {
                        ScreeningReason.HIDDEN_NUMBER
                    }
                )
            } else {
                allow(ScreeningReason.DEFAULT_ALLOW)
            }
        }

        if (settings.filterMode == FilterMode.BLOCK_ALL) {
            return veto(ScreeningReason.BLOCK_ALL)
        }

        val activeSources: Set<RulePrioritySource> = when (settings.filterMode) {
            FilterMode.DISABLED, FilterMode.BLOCK_ALL -> emptySet()
            FilterMode.BLACKLIST -> setOf(RulePrioritySource.BLACKLIST)
            FilterMode.BLACKLIST_ALLOW_CONTACTS -> setOf(
                RulePrioritySource.WHITELIST,
                RulePrioritySource.BLACKLIST,
                RulePrioritySource.CONTACTS
            )
            FilterMode.WHITELIST_ONLY -> setOf(RulePrioritySource.WHITELIST)
            FilterMode.CONTACTS_ONLY -> setOf(RulePrioritySource.CONTACTS)
            FilterMode.CONTACTS_AND_WHITELIST -> setOf(
                RulePrioritySource.WHITELIST,
                RulePrioritySource.BLACKLIST,
                RulePrioritySource.CONTACTS
            )
            FilterMode.CONTACTS_EXCEPT_BLACKLIST -> setOf(
                RulePrioritySource.WHITELIST,
                RulePrioritySource.BLACKLIST,
                RulePrioritySource.CONTACTS
            )
            FilterMode.CUSTOM -> buildSet {
                if (settings.customUseWhitelist) add(RulePrioritySource.WHITELIST)
                if (settings.customUseBlacklist) add(RulePrioritySource.BLACKLIST)
                if (settings.customUseContacts) add(RulePrioritySource.CONTACTS)
            }
        }

        val whiteMatch = if (RulePrioritySource.WHITELIST in activeSources) {
            PhoneNumberMatcher.findMatchingEntry(input.normalizedNumber, whitelist)
        } else {
            null
        }
        val blackMatch = if (RulePrioritySource.BLACKLIST in activeSources) {
            PhoneNumberMatcher.findMatchingEntry(input.normalizedNumber, blacklist)
        } else {
            null
        }

        val order = RulePriorityHelper.defaultForMode(settings.filterMode)
        for (source in order) {
            if (source !in activeSources) continue
            when (source) {
                RulePrioritySource.WHITELIST -> if (whiteMatch != null) {
                    return allow(ScreeningReason.WHITELIST, whiteMatch.pattern)
                }
                RulePrioritySource.BLACKLIST -> if (blackMatch != null) {
                    return veto(ScreeningReason.BLACKLIST, blackMatch.pattern)
                }
                RulePrioritySource.CONTACTS -> if (isInContacts) {
                    return allow(ScreeningReason.CONTACTS_ALLOWED)
                }
            }
        }

        return when {
            settings.filterMode == FilterMode.WHITELIST_ONLY -> veto(ScreeningReason.NOT_IN_WHITELIST)
            blocksUnknownByDefault -> veto(
                if (settings.filterMode == FilterMode.CUSTOM) {
                    ScreeningReason.CUSTOM_FALLBACK_VETO
                } else {
                    ScreeningReason.CONTACTS_NOT_IN_LIST
                }
            )
            else -> allow(ScreeningReason.DEFAULT_ALLOW)
        }
    }
}
