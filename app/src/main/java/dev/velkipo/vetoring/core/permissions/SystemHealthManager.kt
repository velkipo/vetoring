package dev.velkipo.vetoring.core.permissions

import android.Manifest
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

enum class OemVendor {
    XIAOMI,
    SAMSUNG,
    OPPO_REALME_ONEPLUS,
    VIVO_IQOO,
    HUAWEI_HONOR,
    GENERIC
}

data class SystemHealthState(
    val isCallScreeningRoleAvailable: Boolean,
    val isCallScreeningRoleHeld: Boolean,
    val hasPhoneStatePermission: Boolean,
    val hasContactsPermission: Boolean,
    val hasNotificationPermission: Boolean,
    val isIgnoringBatteryOptimizations: Boolean,
    val isAutoRevokeWhitelisted: Boolean = true,
    val oemVendor: OemVendor,
    val manufacturerName: String
) {
    val isCoreReady: Boolean
        get() = isCallScreeningRoleHeld

    val needsAttention: Boolean
        get() = !isCallScreeningRoleHeld || !isIgnoringBatteryOptimizations
}

@Singleton
class SystemHealthManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun getHealthState(): SystemHealthState {
        val roleManager = context.getSystemService(RoleManager::class.java)
        val roleAvailable = roleManager?.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) == true
        val roleHeld = roleAvailable && roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true

        val hasPhoneState = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

        val hasContacts = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

        val hasNotifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val powerManager = context.getSystemService(PowerManager::class.java)
        val ignoringBattery = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
        val autoRevokeWhitelisted = runCatching {
            context.packageManager.isAutoRevokeWhitelisted
        }.getOrDefault(true)

        val manufacturer = Build.MANUFACTURER.orEmpty()
        return SystemHealthState(
            isCallScreeningRoleAvailable = roleAvailable,
            isCallScreeningRoleHeld = roleHeld,
            hasPhoneStatePermission = hasPhoneState,
            hasContactsPermission = hasContacts,
            hasNotificationPermission = hasNotifications,
            isIgnoringBatteryOptimizations = ignoringBattery,
            isAutoRevokeWhitelisted = autoRevokeWhitelisted,
            oemVendor = detectOem(manufacturer, Build.BRAND.orEmpty()),
            manufacturerName = manufacturer.ifBlank { "Android" }
        )
    }

    fun createCallScreeningRoleIntent(): Intent? {
        val roleManager = context.getSystemService(RoleManager::class.java) ?: return null
        if (!roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) return null
        return roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
    }

    fun createAppDetailsIntent(): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun createBatteryOptimizationSettingsIntent(): Intent =
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    /**
     * Ordered battery settings intents targeting VetoRing's own per-app battery screen first
     * (avoiding the generic system battery usage list on Android 14+/HyperOS).
     */
    fun createPerAppBatterySettingsIntents(): List<Intent> {
        val pm = context.packageManager
        val vendor = detectOem(Build.MANUFACTURER.orEmpty(), Build.BRAND.orEmpty())
        val oemCandidates = when (vendor) {
            OemVendor.XIAOMI -> listOf(
                ComponentName("com.miui.securitycenter", "com.miui.powercenter.legacypowerrank.PowerDetailActivity"),
                ComponentName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity")
            ).mapNotNull { cn ->
                val intent = Intent().apply {
                    component = cn
                    putExtra("package_name", context.packageName)
                    putExtra("package_label", "VetoRing")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val resolved = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
                if (resolved?.activityInfo?.exported == true) intent else null
            }
            else -> emptyList()
        }
        return oemCandidates + listOf(
            createAppDetailsIntent(),
            createBatteryOptimizationSettingsIntent()
        )
    }

    fun createOemAutostartIntentOrNull(vendor: OemVendor): Intent? {
        val candidates = when (vendor) {
            OemVendor.XIAOMI -> listOf(
                ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
                ComponentName("com.miui.securitycenter", "com.miui.powercenter.PowerSettings")
            )
            OemVendor.OPPO_REALME_ONEPLUS -> listOf(
                ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
                ComponentName("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
                ComponentName("com.oplus.battery", "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity")
            )
            OemVendor.VIVO_IQOO -> listOf(
                ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
                ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity")
            )
            OemVendor.HUAWEI_HONOR -> listOf(
                ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
                ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity")
            )
            OemVendor.SAMSUNG, OemVendor.GENERIC -> emptyList()
        }

        val pm = context.packageManager
        for (cn in candidates) {
            val intent = Intent().apply {
                component = cn
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null) {
                return intent
            }
        }
        return null
    }

    private fun detectOem(manufacturer: String, brand: String): OemVendor {
        val combined = "$manufacturer $brand".lowercase(Locale.ROOT)
        return when {
            combined.contains("xiaomi") || combined.contains("redmi") || combined.contains("poco") -> OemVendor.XIAOMI
            combined.contains("samsung") -> OemVendor.SAMSUNG
            combined.contains("oppo") || combined.contains("realme") || combined.contains("oneplus") -> OemVendor.OPPO_REALME_ONEPLUS
            combined.contains("vivo") || combined.contains("iqoo") -> OemVendor.VIVO_IQOO
            combined.contains("huawei") || combined.contains("honor") -> OemVendor.HUAWEI_HONOR
            else -> OemVendor.GENERIC
        }
    }
}
