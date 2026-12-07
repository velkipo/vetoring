package dev.velkipo.vetoring.core.telephony

data class SimInfo(
    val subscriptionId: Int,
    val slotIndex: Int,
    val displayName: String,
    val carrierName: String,
    val isEmbedded: Boolean,
    val number: String?
)

sealed interface SimDiscoveryState {
    data object PermissionMissing : SimDiscoveryState
    data class Ready(val sims: List<SimInfo>) : SimDiscoveryState
}

enum class SimResolutionMethod {
    TELEPHONY_GET_SUB_ID,
    ACCOUNT_ID_MATCH,
    RINGING_SUBSCRIPTION_STATE,
    SINGLE_ACTIVE_SIM_FALLBACK,
    NO_ACCOUNT_HANDLE,
    NO_PHONE_STATE_PERMISSION,
    UNRESOLVED
}

data class SimResolution(
    val subscriptionId: Int?,
    val slotIndex: Int?,
    val displayName: String?,
    val isEmbedded: Boolean?,
    val accountComponent: String?,
    val accountId: String?,
    val method: SimResolutionMethod
)
