package dev.velkipo.vetoring.core.screening

import dev.velkipo.vetoring.core.data.db.ScheduleWindowEntity
import dev.velkipo.vetoring.core.data.db.ScopeSettingsEntity
import java.time.DayOfWeek
import java.time.LocalDateTime

object ScheduleEvaluator {

    /**
     * Evaluates whether [now] falls inside the schedule window defined by [daysMask]
     * (bit 0 = Monday .. bit 6 = Sunday) and [startMinute]..[endMinute] (0..1439).
     * Supports overnight windows such as 20:00 (1200) -> 08:00 (480).
     */
    fun isScheduleActive(
        now: LocalDateTime,
        daysMask: Int,
        startMinute: Int,
        endMinute: Int
    ): Boolean {
        if (daysMask == 0) return false
        val minuteOfDay = now.hour * 60 + now.minute
        val todayBit = dayBit(now.dayOfWeek)
        val yesterdayBit = dayBit(now.dayOfWeek.minus(1))

        return if (startMinute <= endMinute) {
            val withinEnd = if (endMinute == 1439) minuteOfDay <= 1439 else minuteOfDay < endMinute
            (daysMask and todayBit) != 0 && minuteOfDay >= startMinute && withinEnd
        } else {
            val inEveningPart = (daysMask and todayBit) != 0 && minuteOfDay >= startMinute
            val inMorningPart = (daysMask and yesterdayBit) != 0 && minuteOfDay < endMinute
            inEveningPart || inMorningPart
        }
    }

    /**
     * Evaluates multiple schedule windows plus invert mode:
     * - scheduleInvert == false -> filter ONLY inside any active window
     * - scheduleInvert == true  -> do NOT filter inside any active window (filter outside them)
     */
    fun shouldScreenNow(
        now: LocalDateTime,
        settings: ScopeSettingsEntity,
        windows: List<ScheduleWindowEntity>
    ): Boolean {
        if (!settings.scheduleEnabled) return true

        val matchesSchedule = if (windows.isNotEmpty()) {
            windows.any { it.enabled && isScheduleActive(now, it.daysMask, it.startMinute, it.endMinute) }
        } else {
            isScheduleActive(now, settings.scheduleDaysMask, settings.scheduleStartMinute, settings.scheduleEndMinute)
        }

        return if (settings.scheduleInvert) !matchesSchedule else matchesSchedule
    }

    fun dayBit(dayOfWeek: DayOfWeek): Int = 1 shl (dayOfWeek.value - 1)
}
