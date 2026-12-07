package dev.velkipo.vetoring.ui.components

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import dev.velkipo.vetoring.R
import dev.velkipo.vetoring.core.data.db.CallVerdict
import dev.velkipo.vetoring.core.data.db.ScopeIds
import dev.velkipo.vetoring.core.data.db.ScreeningReason
import dev.velkipo.vetoring.ui.theme.LocalVetoRingSemantics

data class VerdictStyle(
    val title: String,
    val accent: Color,
    val container: Color
)

@Composable
fun rememberVerdictStyle(verdict: CallVerdict): VerdictStyle {
    val semantics = LocalVetoRingSemantics.current
    return when (verdict) {
        CallVerdict.ALLOW -> VerdictStyle(
            title = stringResource(R.string.verdict_title_allow),
            accent = semantics.allow,
            container = semantics.allowContainer
        )
        CallVerdict.REJECT -> VerdictStyle(
            title = stringResource(R.string.verdict_title_reject),
            accent = semantics.veto,
            container = semantics.vetoContainer
        )
        CallVerdict.SILENCE -> VerdictStyle(
            title = stringResource(R.string.verdict_title_silence),
            accent = semantics.warn,
            container = semantics.warnContainer
        )
    }
}

fun formatScreeningReason(
    context: Context,
    reason: ScreeningReason,
    matchedPattern: String? = null
): String = when (reason) {
    ScreeningReason.OUTGOING_CALL -> context.getString(R.string.reason_outgoing_call)
    ScreeningReason.DISABLED -> context.getString(R.string.reason_disabled)
    ScreeningReason.OUTSIDE_SCHEDULE -> context.getString(R.string.reason_outside_schedule)
    ScreeningReason.REPEAT_CALL_EXEMPTION -> context.getString(R.string.reason_repeat_call)
    ScreeningReason.HIDDEN_NUMBER -> context.getString(R.string.reason_hidden_number)
    ScreeningReason.BLOCK_ALL -> context.getString(R.string.reason_block_all)
    ScreeningReason.BLACKLIST -> if (!matchedPattern.isNullOrBlank()) {
        context.getString(R.string.reason_blacklist_pat, matchedPattern)
    } else {
        context.getString(R.string.reason_blacklist)
    }
    ScreeningReason.WHITELIST -> if (!matchedPattern.isNullOrBlank()) {
        context.getString(R.string.reason_whitelist_pat, matchedPattern)
    } else {
        context.getString(R.string.reason_whitelist)
    }
    ScreeningReason.CONTACTS_ALLOWED -> context.getString(R.string.reason_contacts_allowed)
    ScreeningReason.CONTACTS_NOT_IN_LIST,
    ScreeningReason.NOT_IN_WHITELIST,
    ScreeningReason.CUSTOM_FALLBACK_VETO -> context.getString(R.string.reason_not_in_exceptions)
    ScreeningReason.DEFAULT_ALLOW -> context.getString(R.string.reason_default_allow)
}

@Composable
fun formatScreeningReason(reason: ScreeningReason, matchedPattern: String?): String =
    formatScreeningReason(LocalContext.current, reason, matchedPattern)

@Composable
fun formatScopeDisplayName(scopeId: String): String = when {
    scopeId == ScopeIds.GLOBAL -> stringResource(R.string.scope_global)
    scopeId == ScopeIds.SIM_1 -> stringResource(R.string.scope_sim_1)
    scopeId == ScopeIds.SIM_2 -> stringResource(R.string.scope_sim_2)
    ScopeIds.isSubscriptionScope(scopeId) -> {
        val subId = scopeId.removePrefix("SUB_").toIntOrNull() ?: 0
        stringResource(R.string.esim_profile_badge, subId)
    }
    else -> scopeId
}
