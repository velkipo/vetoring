package dev.velkipo.vetoring.core.telephony

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.telecom.Call
import android.telecom.PhoneAccountHandle
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SimManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val subscriptionManager: SubscriptionManager?
        get() = context.getSystemService(SubscriptionManager::class.java)

    private val telephonyManager: TelephonyManager?
        get() = context.getSystemService(TelephonyManager::class.java)

    fun hasPhoneStatePermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

    fun hasPhoneNumbersPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_NUMBERS
        ) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun getActiveSims(): SimDiscoveryState {
        if (!hasPhoneStatePermission()) {
            return SimDiscoveryState.PermissionMissing
        }
        val list = runCatching {
            subscriptionManager?.activeSubscriptionInfoList.orEmpty()
        }.getOrDefault(emptyList())

        val mapped = list.sortedBy { it.simSlotIndex }.map { info ->
            info.toSimInfo()
        }
        return SimDiscoveryState.Ready(mapped)
    }

    @SuppressLint("MissingPermission")
    suspend fun resolveSimForCall(details: Call.Details): SimResolution {
        val handle: PhoneAccountHandle? = details.accountHandle
        val component = handle?.componentName?.flattenToShortString()
        val accountId = handle?.id

        if (!hasPhoneStatePermission()) {
            return SimResolution(
                subscriptionId = null,
                slotIndex = null,
                displayName = null,
                isEmbedded = null,
                accountComponent = component,
                accountId = accountId,
                method = SimResolutionMethod.NO_PHONE_STATE_PERMISSION
            )
        }

        val activeList = runCatching {
            subscriptionManager?.activeSubscriptionInfoList.orEmpty()
        }.getOrDefault(emptyList()).sortedBy { it.simSlotIndex }

        // 1. Try PhoneAccountHandle -> TelephonyManager.getSubscriptionId() if OEM provides accountHandle
        if (handle != null) {
            val directSubId = runCatching {
                telephonyManager?.getSubscriptionId(handle)
                    ?: SubscriptionManager.INVALID_SUBSCRIPTION_ID
            }.getOrDefault(SubscriptionManager.INVALID_SUBSCRIPTION_ID)

            if (directSubId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                val matched = activeList.firstOrNull { it.subscriptionId == directSubId }
                    ?: runCatching { subscriptionManager?.getActiveSubscriptionInfo(directSubId) }.getOrNull()
                return SimResolution(
                    subscriptionId = directSubId,
                    slotIndex = matched?.simSlotIndex,
                    displayName = matched?.bestLabel(),
                    isEmbedded = matched?.isEmbedded,
                    accountComponent = component,
                    accountId = accountId,
                    method = SimResolutionMethod.TELEPHONY_GET_SUB_ID
                )
            }

            // 2. Try matching PhoneAccountHandle.id against subscriptionId or iccId
            val idMatched = activeList.firstOrNull { info ->
                !accountId.isNullOrBlank() && (
                    accountId == info.subscriptionId.toString() ||
                        accountId.equals(info.iccId, ignoreCase = true) ||
                        (info.iccId.isNotBlank() && accountId.contains(info.iccId, ignoreCase = true))
                    )
            }
            if (idMatched != null) {
                return SimResolution(
                    subscriptionId = idMatched.subscriptionId,
                    slotIndex = idMatched.simSlotIndex,
                    displayName = idMatched.bestLabel(),
                    isEmbedded = idMatched.isEmbedded,
                    accountComponent = component,
                    accountId = accountId,
                    method = SimResolutionMethod.ACCOUNT_ID_MATCH
                )
            }
        }

        // 3. Query each active subscription's TelephonyManager call state directly.
        var stateSnapshots = snapshotCallStates(activeList)
        var ringingSims = stateSnapshots.filter { (_, state) ->
            state == TelephonyManager.CALL_STATE_RINGING
        }

        // Some devices update TelephonyRegistry a few ms after Telecom binds CallScreeningService
        if (ringingSims.isEmpty() && activeList.size > 1 && details.callDirection == Call.Details.DIRECTION_INCOMING) {
            delay(80L)
            stateSnapshots = snapshotCallStates(activeList)
            ringingSims = stateSnapshots.filter { (_, state) ->
                state == TelephonyManager.CALL_STATE_RINGING
            }
        }

        val stateSummary = stateSnapshots.joinToString(", ") { (info, state) ->
            "SIM${info.simSlotIndex + 1}(sub=${info.subscriptionId})=${callStateName(state)}"
        }

        if (ringingSims.size == 1) {
            val ringing = ringingSims.first().first
            return SimResolution(
                subscriptionId = ringing.subscriptionId,
                slotIndex = ringing.simSlotIndex,
                displayName = ringing.bestLabel(),
                isEmbedded = ringing.isEmbedded,
                accountComponent = component,
                accountId = accountId ?: stateSummary,
                method = SimResolutionMethod.RINGING_SUBSCRIPTION_STATE
            )
        }

        // 4. Fallback when only 1 active SIM exists on the device
        if (activeList.size == 1) {
            val single = activeList.first()
            return SimResolution(
                subscriptionId = single.subscriptionId,
                slotIndex = single.simSlotIndex,
                displayName = single.bestLabel(),
                isEmbedded = single.isEmbedded,
                accountComponent = component,
                accountId = accountId ?: stateSummary,
                method = SimResolutionMethod.SINGLE_ACTIVE_SIM_FALLBACK
            )
        }

        val extrasDebug = buildString {
            append(stateSummary.ifBlank { "no_active_sims" })
            val ext = bundleKeysSummary("extras", details.extras)
            val iext = bundleKeysSummary("intentExtras", details.intentExtras)
            if (ext != null) append(" | $ext")
            if (iext != null) append(" | $iext")
        }

        return SimResolution(
            subscriptionId = null,
            slotIndex = null,
            displayName = null,
            isEmbedded = null,
            accountComponent = component,
            accountId = accountId ?: extrasDebug,
            method = if (handle == null) SimResolutionMethod.NO_ACCOUNT_HANDLE else SimResolutionMethod.UNRESOLVED
        )
    }

    private fun snapshotCallStates(activeList: List<SubscriptionInfo>): List<Pair<SubscriptionInfo, Int>> =
        activeList.map { info ->
            info to getCallStateForSubscription(info.subscriptionId)
        }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun getCallStateForSubscription(subscriptionId: Int): Int {
        return runCatching {
            val scoped = telephonyManager?.createForSubscriptionId(subscriptionId)
                ?: return TelephonyManager.CALL_STATE_IDLE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                scoped.callStateForSubscription
            } else {
                scoped.callState
            }
        }.getOrDefault(TelephonyManager.CALL_STATE_IDLE)
    }

    private fun bundleKeysSummary(label: String, bundle: Bundle?): String? {
        if (bundle == null || bundle.isEmpty) return null
        val keys = runCatching { bundle.keySet().joinToString(",") }.getOrNull()
        return keys?.let { "$label=[$it]" }
    }

    private fun callStateName(state: Int): String = when (state) {
        TelephonyManager.CALL_STATE_IDLE -> "IDLE"
        TelephonyManager.CALL_STATE_RINGING -> "RINGING"
        TelephonyManager.CALL_STATE_OFFHOOK -> "OFFHOOK"
        else -> "STATE_$state"
    }

    private fun SubscriptionInfo.bestLabel(): String =
        displayName?.toString()?.ifBlank { carrierName?.toString() }
            ?: "SIM ${simSlotIndex + 1}"

    @SuppressLint("MissingPermission", "DEPRECATION")
    private fun SubscriptionInfo.toSimInfo(): SimInfo {
        val numberStr = if (hasPhoneNumbersPermission() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { subscriptionManager?.getPhoneNumber(subscriptionId) }.getOrNull()
        } else {
            runCatching { number }.getOrNull()
        }?.ifBlank { null }

        return SimInfo(
            subscriptionId = subscriptionId,
            slotIndex = simSlotIndex,
            displayName = bestLabel(),
            carrierName = carrierName?.toString().orEmpty(),
            isEmbedded = isEmbedded,
            number = numberStr
        )
    }
}
