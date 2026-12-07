package dev.velkipo.vetoring.ui.screens

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoneyOff
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SimCard
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.velkipo.vetoring.R
import dev.velkipo.vetoring.core.permissions.SystemHealthState
import dev.velkipo.vetoring.ui.components.StatusPill
import dev.velkipo.vetoring.ui.components.VrCard
import dev.velkipo.vetoring.ui.components.vrExpressiveColorSpring
import dev.velkipo.vetoring.ui.theme.LocalVetoRingSemantics

/**
 * First-launch 3-step guided setup for call screening role, optional permissions, and battery settings.
 */
@Composable
fun OnboardingScreen(
    healthState: SystemHealthState,
    hasOemAutostartScreen: Boolean,
    onRequestRole: () -> Unit,
    onRequestPhonePermission: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAppDetails: () -> Unit,
    onOpenOemAutostart: () -> Unit,
    onComplete: () -> Unit
) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    val totalSteps = 3
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Veto",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Ring",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPill(
                        label = stringResource(R.string.onboarding_step_badge, step + 1, totalSteps),
                        accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                    TextButton(onClick = onComplete) {
                        Text(
                            text = stringResource(R.string.onboarding_skip_btn),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Expressive step progress indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(totalSteps) { index ->
                    val barColor by animateColorAsState(
                        targetValue = if (index <= step) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        animationSpec = vrExpressiveColorSpring(),
                        label = "stepBar"
                    )
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp),
                        shape = RoundedCornerShape(999.dp),
                        color = barColor
                    ) {}
                }
            }

            when (step) {
                0 -> OnboardingWelcomeStep()
                1 -> OnboardingRoleStep(
                    healthState = healthState,
                    onRequestRole = onRequestRole
                )
                else -> OnboardingOptionalStep(
                    healthState = healthState,
                    hasOemAutostartScreen = hasOemAutostartScreen,
                    onRequestPhonePermission = onRequestPhonePermission,
                    onRequestContactsPermission = onRequestContactsPermission,
                    onRequestNotificationPermission = onRequestNotificationPermission,
                    onOpenBatterySettings = onOpenBatterySettings,
                    onOpenAppDetails = onOpenAppDetails,
                    onOpenOemAutostart = onOpenOemAutostart
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (step > 0) {
                OutlinedButton(
                    onClick = { step = (step - 1).coerceAtLeast(0) },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.onboarding_back_btn))
                }
            }
            Button(
                onClick = {
                    if (step < totalSteps - 1) {
                        step += 1
                    } else {
                        onComplete()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.weight(1.4f)
            ) {
                Text(
                    text = stringResource(
                        if (step < totalSteps - 1) R.string.onboarding_next_btn else R.string.onboarding_finish_btn
                    ),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun OnboardingWelcomeStep() {
    val highlightAccent = MaterialTheme.colorScheme.primary
    val highlights = listOf(
        Icons.Outlined.Lock to R.string.onboarding_privacy_chip_offline,
        Icons.Outlined.Shield to R.string.onboarding_privacy_chip_nolog,
        Icons.Outlined.SimCard to R.string.onboarding_privacy_chip_sim,
        Icons.Outlined.Schedule to R.string.onboarding_privacy_chip_schedule,
        Icons.Outlined.Repeat to R.string.onboarding_privacy_chip_repeat,
        Icons.Outlined.MoneyOff to R.string.onboarding_privacy_chip_free
    )
    VrCard {
        Text(
            text = stringResource(R.string.onboarding_welcome_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.onboarding_welcome_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(24.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            highlights.forEach { (icon, textRes) ->
                PrivacyHighlightRow(
                    icon = icon,
                    text = stringResource(textRes),
                    accent = highlightAccent
                )
            }
        }
    }
}

@Composable
private fun PrivacyHighlightRow(
    icon: ImageVector,
    text: String,
    accent: Color
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun OnboardingRoleStep(
    healthState: SystemHealthState,
    onRequestRole: () -> Unit
) {
    val semantics = LocalVetoRingSemantics.current
    val held = healthState.isCallScreeningRoleHeld
    VrCard(
        backgroundColor = if (held) semantics.allowContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceContainerLow,
        borderColor = if (held) semantics.allow.copy(alpha = 0.45f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.onboarding_role_step_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            StatusPill(
                label = stringResource(if (held) R.string.perm_status_granted else R.string.perm_status_missing),
                accentColor = if (held) semantics.allow else semantics.veto,
                containerColor = if (held) semantics.allowContainer else semantics.vetoContainer
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (healthState.isCallScreeningRoleAvailable) {
                stringResource(R.string.onboarding_role_step_desc)
            } else {
                stringResource(R.string.perm_role_unavailable)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (!held && healthState.isCallScreeningRoleAvailable) {
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onRequestRole,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.onboarding_start_btn),
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else if (held) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = semantics.allow,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.perm_role_title),
                    style = MaterialTheme.typography.bodySmall,
                    color = semantics.allow
                )
            }
        }
    }
}

@Composable
private fun OnboardingOptionalStep(
    healthState: SystemHealthState,
    hasOemAutostartScreen: Boolean,
    onRequestPhonePermission: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAppDetails: () -> Unit,
    onOpenOemAutostart: () -> Unit
) {
    val semantics = LocalVetoRingSemantics.current
    VrCard {
        Text(
            text = stringResource(R.string.onboarding_optional_step_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.onboarding_optional_step_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    OptionalActionCard(
        title = stringResource(R.string.perm_phone_title),
        description = stringResource(R.string.perm_phone_desc),
        granted = healthState.hasPhoneStatePermission,
        onAction = onRequestPhonePermission
    )

    OptionalActionCard(
        title = stringResource(R.string.perm_contacts_title),
        description = stringResource(R.string.perm_contacts_desc),
        granted = healthState.hasContactsPermission,
        onAction = onRequestContactsPermission
    )

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        OptionalActionCard(
            title = stringResource(R.string.perm_notif_title),
            description = stringResource(R.string.perm_notif_desc),
            granted = healthState.hasNotificationPermission,
            onAction = onRequestNotificationPermission
        )
    }

    VrCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.BatteryChargingFull,
                    contentDescription = null,
                    tint = if (healthState.isIgnoringBatteryOptimizations) semantics.allow else semantics.warn,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.battery_status_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            StatusPill(
                label = stringResource(
                    if (healthState.isIgnoringBatteryOptimizations) {
                        R.string.battery_status_unrestricted
                    } else {
                        R.string.battery_status_restricted
                    }
                ),
                accentColor = if (healthState.isIgnoringBatteryOptimizations) semantics.allow else semantics.warn,
                containerColor = if (healthState.isIgnoringBatteryOptimizations) semantics.allowContainer else semantics.warnContainer
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.onboarding_battery_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.unused_app_status_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            StatusPill(
                label = stringResource(
                    if (healthState.isAutoRevokeWhitelisted) {
                        R.string.unused_app_status_protected
                    } else {
                        R.string.unused_app_status_at_risk
                    }
                ),
                accentColor = if (healthState.isAutoRevokeWhitelisted) semantics.allow else semantics.warn,
                containerColor = if (healthState.isAutoRevokeWhitelisted) semantics.allowContainer else semantics.warnContainer
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.unused_app_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onOpenBatterySettings,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(stringResource(R.string.battery_open_settings))
            }
            OutlinedButton(
                onClick = onOpenAppDetails,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(stringResource(R.string.battery_open_app_info))
            }
        }
        if (hasOemAutostartScreen) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onOpenOemAutostart,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.oem_autostart_btn),
                    color = semantics.warn
                )
            }
        }
    }
}

@Composable
private fun OptionalActionCard(
    title: String,
    description: String,
    granted: Boolean,
    onAction: () -> Unit
) {
    val semantics = LocalVetoRingSemantics.current
    VrCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            StatusPill(
                label = stringResource(if (granted) R.string.perm_status_granted else R.string.perm_status_optional),
                accentColor = if (granted) semantics.allow else MaterialTheme.colorScheme.onSurfaceVariant,
                containerColor = if (granted) semantics.allowContainer else MaterialTheme.colorScheme.surfaceContainerHigh
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!granted) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onAction,
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(stringResource(R.string.perm_action_configure))
            }
        }
    }
}
