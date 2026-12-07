package dev.velkipo.vetoring.core.data.db

enum class FilterMode {
    DISABLED,
    BLOCK_ALL,
    BLACKLIST,
    BLACKLIST_ALLOW_CONTACTS,
    WHITELIST_ONLY,
    CONTACTS_ONLY,
    CONTACTS_AND_WHITELIST,
    CONTACTS_EXCEPT_BLACKLIST,
    CUSTOM
}

enum class RulePrioritySource {
    WHITELIST,
    BLACKLIST,
    CONTACTS
}

object RulePriorityHelper {
    val ALL_DEFAULT = listOf(
        RulePrioritySource.WHITELIST,
        RulePrioritySource.BLACKLIST,
        RulePrioritySource.CONTACTS
    )

    fun defaultForMode(mode: FilterMode): List<RulePrioritySource> = when (mode) {
        FilterMode.BLACKLIST_ALLOW_CONTACTS -> listOf(
            RulePrioritySource.WHITELIST,
            RulePrioritySource.CONTACTS,
            RulePrioritySource.BLACKLIST
        )
        else -> ALL_DEFAULT
    }

    fun effectiveOrder(mode: FilterMode, rawPriorityOrder: String?): List<RulePrioritySource> {
        if (rawPriorityOrder.isNullOrBlank()) return defaultForMode(mode)
        val parsed = rawPriorityOrder.split(',')
            .mapNotNull { token -> runCatching { RulePrioritySource.valueOf(token.trim()) }.getOrNull() }
            .distinct()
        val missing = ALL_DEFAULT.filterNot { it in parsed }
        return parsed + missing
    }

    fun serialize(order: List<RulePrioritySource>): String =
        (order.distinct() + ALL_DEFAULT.filterNot { it in order })
            .joinToString(",") { it.name }
}

enum class VetoAction {
    REJECT,
    SILENCE
}

enum class ListType {
    BLACKLIST,
    WHITELIST
}

enum class PatternMatchType {
    EXACT,
    PREFIX,
    SUFFIX,
    CONTAINS,
    WILDCARD
}

enum class CallVerdict {
    ALLOW,
    REJECT,
    SILENCE
}

enum class ScreeningReason {
    OUTGOING_CALL,
    DISABLED,
    OUTSIDE_SCHEDULE,
    REPEAT_CALL_EXEMPTION,
    HIDDEN_NUMBER,
    BLOCK_ALL,
    BLACKLIST,
    WHITELIST,
    CONTACTS_ALLOWED,
    CONTACTS_NOT_IN_LIST,
    NOT_IN_WHITELIST,
    CUSTOM_FALLBACK_VETO,
    DEFAULT_ALLOW
}

object ScopeIds {
    const val GLOBAL = "GLOBAL"
    const val SIM_1 = "SIM_1"
    const val SIM_2 = "SIM_2"

    fun forSlot(slotIndex: Int): String = when (slotIndex) {
        0 -> SIM_1
        1 -> SIM_2
        else -> "SIM_${slotIndex + 1}"
    }

    fun forSubscription(subscriptionId: Int): String = "SUB_$subscriptionId"

    fun isSubscriptionScope(scopeId: String): Boolean = scopeId.startsWith("SUB_")
}
