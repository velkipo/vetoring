package dev.velkipo.vetoring.core.telephony

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.telecom.Call
import android.telecom.CallScreeningService
import android.telecom.TelecomManager
import android.util.Log
import dev.velkipo.vetoring.core.data.db.AppConfigEntity
import dev.velkipo.vetoring.core.data.db.CallDiagnosticEntity
import dev.velkipo.vetoring.core.data.db.CallHistoryEntity
import dev.velkipo.vetoring.core.data.db.CallVerdict
import dev.velkipo.vetoring.core.data.db.ListType
import dev.velkipo.vetoring.core.data.db.ScopeSettingsEntity
import dev.velkipo.vetoring.core.data.db.VetoRingDao
import dev.velkipo.vetoring.core.locale.AppLocaleManager
import dev.velkipo.vetoring.core.logging.DebugLogger
import dev.velkipo.vetoring.core.screening.CallScreeningEngine
import dev.velkipo.vetoring.core.screening.PhoneNumberMatcher
import dev.velkipo.vetoring.core.screening.ScreeningDecision
import dev.velkipo.vetoring.core.screening.ScreeningInput
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class VetoRingCallScreeningService : CallScreeningService() {

    @Inject
    lateinit var simManager: SimManager

    @Inject
    lateinit var dao: VetoRingDao

    @Inject
    lateinit var contactLookup: ContactLookup

    @Inject
    lateinit var notificationHelper: VetoRingNotificationHelper

    @Inject
    lateinit var debugLogger: DebugLogger

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleManager.wrapContext(newBase))
    }

    override fun onScreenCall(callDetails: Call.Details) {
        val startNs = SystemClock.elapsedRealtimeNanos()

        ioScope.launch {
            var response = CallResponse.Builder()
                .setDisallowCall(false)
                .build()
            var responseSummary = "disallow=false,reject=false,silence=false,skipLog=false,skipNotif=false"

            try {
                val nowMs = System.currentTimeMillis()
                val simResolution = runCatching {
                    simManager.resolveSimForCall(callDetails)
                }.getOrElse { error ->
                    debugLogger.log(TAG, "SIM resolution failed", error)
                    SimResolution(
                        subscriptionId = null,
                        slotIndex = null,
                        displayName = null,
                        isEmbedded = null,
                        accountComponent = null,
                        accountId = "error=${error.javaClass.simpleName}:${error.message}",
                        method = SimResolutionMethod.UNRESOLVED
                    )
                }

                val handleUri: Uri? = callDetails.handle
                val rawHandle = handleUri?.toString()
                val rawNumber = handleUri?.schemeSpecificPart ?: rawHandle
                val normalized = PhoneNumberNormalizer.normalize(rawNumber)
                    ?.let { PhoneNumberMatcher.normalizeDoubleZero(it) }
                    ?.ifBlank { null }

                val isIncoming = callDetails.callDirection == Call.Details.DIRECTION_INCOMING
                val direction = when (callDetails.callDirection) {
                    Call.Details.DIRECTION_INCOMING -> "INCOMING"
                    Call.Details.DIRECTION_OUTGOING -> "OUTGOING"
                    else -> "UNKNOWN"
                }
                val presentation = when (callDetails.handlePresentation) {
                    TelecomManager.PRESENTATION_ALLOWED -> "ALLOWED"
                    TelecomManager.PRESENTATION_RESTRICTED -> "RESTRICTED"
                    TelecomManager.PRESENTATION_UNKNOWN -> "UNKNOWN"
                    TelecomManager.PRESENTATION_PAYPHONE -> "PAYPHONE"
                    else -> "OTHER_${callDetails.handlePresentation}"
                }
                val isHiddenNumber = callDetails.handlePresentation != TelecomManager.PRESENTATION_ALLOWED ||
                    normalized.isNullOrBlank()

                val appConfig = dao.getAppConfig() ?: AppConfigEntity()
                val allSettings = dao.getAllScopeSettings().associateBy { it.scopeId }
                val resolvedScopes = CallScreeningEngine.resolveEffectiveScopes(
                    appConfig = appConfig,
                    slotIndex = simResolution.slotIndex,
                    subscriptionId = simResolution.subscriptionId,
                    existingSettingsScopes = allSettings.keys
                )
                val settings = allSettings[resolvedScopes.settingsScopeId]
                    ?: ScopeSettingsEntity(scopeId = resolvedScopes.settingsScopeId)
                val listsScopeId = CallScreeningEngine.resolveListsScopeId(appConfig, settings)

                val whitelist = if (isIncoming) dao.getListEntries(listsScopeId, ListType.WHITELIST) else emptyList()
                val blacklist = if (isIncoming) dao.getListEntries(listsScopeId, ListType.BLACKLIST) else emptyList()
                val scheduleWindows = if (isIncoming && settings.scheduleEnabled) {
                    dao.getScheduleWindowsForScope(settings.scopeId)
                } else {
                    emptyList()
                }

                val contactName = if (isIncoming && !isHiddenNumber) {
                    contactLookup.findContactName(normalized)
                } else {
                    null
                }
                val isInContacts = contactName != null

                val priorMatchingCalls = if (isIncoming && !isHiddenNumber && settings.repeatCallExceptionEnabled) {
                    val sinceMs = nowMs - (settings.repeatCallWindowSeconds.coerceAtLeast(1) * 1000L)
                    val recentCalls = dao.getRecentCallHistory(sinceMs)
                    CallScreeningEngine.countRecentMatchingCalls(recentCalls, normalized)
                } else {
                    0
                }
                val hasRecentRepeatCall = settings.repeatCallExceptionEnabled &&
                    CallScreeningEngine.hasMetRepeatCallThreshold(
                        priorMatchingCallsInWindow = priorMatchingCalls,
                        repeatCallMinCount = settings.repeatCallMinCount
                    )

                val decision: ScreeningDecision = CallScreeningEngine.evaluate(
                    input = ScreeningInput(
                        isIncoming = isIncoming,
                        normalizedNumber = normalized,
                        isHiddenNumber = isHiddenNumber,
                        slotIndex = simResolution.slotIndex,
                        subscriptionId = simResolution.subscriptionId
                    ),
                    settings = settings,
                    whitelist = whitelist,
                    blacklist = blacklist,
                    isInContacts = isInContacts,
                    hasRecentRepeatCall = hasRecentRepeatCall,
                    scheduleWindows = scheduleWindows
                )

                when (decision.verdict) {
                    CallVerdict.ALLOW -> {
                        response = CallResponse.Builder()
                            .setDisallowCall(false)
                            .build()
                        responseSummary = "disallow=false,reject=false,silence=false,skipLog=false,skipNotif=false"
                    }

                    CallVerdict.REJECT -> {
                        response = CallResponse.Builder()
                            .setDisallowCall(true)
                            .setRejectCall(true)
                            .setSkipCallLog(false)
                            .setSkipNotification(decision.skipSystemNotification)
                            .build()
                        responseSummary = "disallow=true,reject=true,silence=false,skipLog=false,skipNotif=${decision.skipSystemNotification}"
                    }

                    // Per AOSP CallScreeningService: setSilenceCall(true) requires disallowCall=false,
                    // and rejectCall/skipCallLog/skipNotification must be false when disallowCall is false.
                    CallVerdict.SILENCE -> {
                        response = CallResponse.Builder()
                            .setDisallowCall(false)
                            .setRejectCall(false)
                            .setSilenceCall(true)
                            .setSkipCallLog(false)
                            .setSkipNotification(false)
                            .build()
                        responseSummary = "disallow=false,reject=false,silence=true,skipLog=false,skipNotif=false"
                    }
                }

                val elapsedMs = ((SystemClock.elapsedRealtimeNanos() - startNs) / 1_000_000L).coerceAtLeast(0L)

                var notifOutcome = "NOT_NEEDED"
                if (isIncoming && decision.verdict != CallVerdict.ALLOW && !decision.skipSystemNotification) {
                    notifOutcome = runCatching {
                        notificationHelper.notifyVetoedCall(
                            verdict = decision.verdict,
                            reason = decision.reason,
                            matchedPattern = decision.matchedPattern,
                            number = normalized,
                            contactName = contactName,
                            simSlotIndex = simResolution.slotIndex,
                            simName = simResolution.displayName
                        )
                    }.getOrElse { err ->
                        debugLogger.log(TAG, "Notification dispatch failed", err)
                        "ERROR:${err.javaClass.simpleName}:${err.message}"
                    }
                }

                debugLogger.log(
                    TAG,
                    "CALL dir=$direction pres=$presentation verStatus=${callDetails.callerNumberVerificationStatus} " +
                        "acct=[comp=${simResolution.accountComponent}, id=${simResolution.accountId}] " +
                        "sim=[slot=${simResolution.slotIndex}, sub=${simResolution.subscriptionId}, name=${simResolution.displayName}, eSIM=${simResolution.isEmbedded}, method=${simResolution.method}] " +
                        "cfg=[globalRules=${appConfig.useGlobalConfigForAllSims}, globalLists=${appConfig.useSharedListsForAllSims}] " +
                        "scope=${settings.scopeId}/lists=$listsScopeId mode=${settings.filterMode} hidden=${settings.blockHiddenNumbers} " +
                        "custom=[W=${settings.customUseWhitelist},B=${settings.customUseBlacklist},C=${settings.customUseContacts},All=${settings.customBlockUnknown},prio=${settings.priorityOrder}] " +
                        "sched=[en=${settings.scheduleEnabled},inv=${settings.scheduleInvert},wins=${scheduleWindows.size}] " +
                        "repeat=[en=${settings.repeatCallExceptionEnabled},min=${settings.repeatCallMinCount},win=${settings.repeatCallWindowSeconds}s,prior=$priorMatchingCalls,hit=$hasRecentRepeatCall] " +
                        "eval=[wl=${whitelist.size},bl=${blacklist.size},inContacts=$isInContacts] " +
                        "-> verdict=${decision.verdict} reason=${decision.reason} pat=${decision.matchedPattern} " +
                        "androidResp=[$responseSummary] notif=$notifOutcome elapsed=${elapsedMs}ms"
                )

                if (isIncoming) {
                    val historyEntry = CallHistoryEntity(
                        timestampEpochMs = nowMs,
                        rawHandle = rawHandle,
                        normalizedNumber = normalized,
                        contactName = contactName,
                        handlePresentation = presentation,
                        resolvedSubscriptionId = simResolution.subscriptionId,
                        resolvedSlotIndex = simResolution.slotIndex,
                        resolvedSimName = simResolution.displayName,
                        appliedScopeId = decision.appliedScopeId,
                        verdict = decision.verdict,
                        reason = decision.reason,
                        matchedPattern = decision.matchedPattern,
                        elapsedMs = elapsedMs
                    )
                    runCatching { dao.insertCallHistory(historyEntry) }
                        .onFailure {
                            Log.e(TAG, "Failed to insert call history", it)
                            debugLogger.log(TAG, "Failed to insert call history", it)
                        }

                    if (appConfig.historyRetentionDays > 0) {
                        val cutoffMs = nowMs - (appConfig.historyRetentionDays.toLong() * 86_400_000L)
                        runCatching { dao.deleteCallHistoryBefore(cutoffMs) }
                    }
                }

                val diagnosticEntry = CallDiagnosticEntity(
                    timestampEpochMs = nowMs,
                    direction = direction,
                    rawHandle = rawHandle,
                    normalizedNumber = normalized,
                    handlePresentation = presentation,
                    accountComponent = simResolution.accountComponent,
                    accountId = simResolution.accountId,
                    resolvedSubscriptionId = simResolution.subscriptionId,
                    resolvedSlotIndex = simResolution.slotIndex,
                    resolvedSimName = simResolution.displayName,
                    isEmbeddedSim = simResolution.isEmbedded,
                    resolutionMethod = simResolution.method.name,
                    elapsedMs = elapsedMs,
                    verdict = "${decision.verdict.name} (${decision.reason.name})"
                )
                runCatching { dao.insertDiagnostic(diagnosticEntry) }
                    .onFailure {
                        Log.e(TAG, "Failed to insert diagnostic", it)
                        debugLogger.log(TAG, "Failed to insert diagnostic", it)
                    }
            } catch (t: Throwable) {
                Log.e(TAG, "Unhandled error in call screening, allowing call by default", t)
                debugLogger.log(TAG, "Unhandled error in call screening", t)
            } finally {
                // Respond inside finally *after* resolving DB & SIM state so Android keeps the service bound.
                runCatching { respondToCall(callDetails, response) }
                    .onSuccess { debugLogger.log(TAG, "Telecom respondToCall dispatched [$responseSummary]") }
                    .onFailure { debugLogger.log(TAG, "Telecom respondToCall FAILED [$responseSummary]", it) }
            }
        }
    }

    companion object {
        private const val TAG = "VetoRingScreening"
    }
}
