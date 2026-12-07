package dev.velkipo.vetoring.core.telephony

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dev.velkipo.vetoring.MainActivity
import dev.velkipo.vetoring.R
import dev.velkipo.vetoring.core.data.db.CallVerdict
import dev.velkipo.vetoring.core.data.db.ScreeningReason
import dev.velkipo.vetoring.ui.components.formatScreeningReason
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VetoRingNotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun notifyVetoedCall(
        verdict: CallVerdict,
        reason: ScreeningReason,
        matchedPattern: String? = null,
        number: String?,
        contactName: String?,
        simSlotIndex: Int?,
        simName: String?
    ): String {
        if (verdict == CallVerdict.ALLOW) return "SKIPPED_ALLOW"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return "SKIPPED_NO_POST_NOTIFICATIONS_PERMISSION"
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(manager)

        if (!manager.areNotificationsEnabled()) {
            return "BLOCKED_APP_NOTIFICATIONS_DISABLED"
        }
        val channelImportance = manager.getNotificationChannel(CHANNEL_ID)?.importance
        if (channelImportance == NotificationManager.IMPORTANCE_NONE) {
            return "BLOCKED_CHANNEL_DISABLED"
        }

        val callerLabel = when {
            !contactName.isNullOrBlank() && !number.isNullOrBlank() -> "$contactName ($number)"
            !number.isNullOrBlank() -> number
            else -> context.getString(R.string.notif_hidden_caller)
        }
        val simText = if (simSlotIndex != null) {
            val base = context.getString(R.string.scope_sim_slot_format, simSlotIndex + 1)
            simName?.let { "$base · $it" } ?: base
        } else {
            context.getString(R.string.scope_global)
        }

        val titleRes = if (verdict == CallVerdict.REJECT) {
            R.string.notif_call_rejected_title
        } else {
            R.string.notif_call_silenced_title
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val reasonText = formatScreeningReason(context, reason, matchedPattern)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(titleRes, callerLabel))
            .setContentText("$simText · $reasonText")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val id = (System.currentTimeMillis() and 0x7FFFFFFF).toInt()
        manager.notify(id, notification)
        return "POSTED(id=$id, importance=$channelImportance)"
    }

    private fun ensureChannel(manager: NotificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notif_channel_vetoed_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = context.getString(R.string.notif_channel_vetoed_desc)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    companion object {
        private const val CHANNEL_ID = "vetored_calls_channel"
    }
}
