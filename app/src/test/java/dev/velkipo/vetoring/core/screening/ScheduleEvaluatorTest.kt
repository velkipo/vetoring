package dev.velkipo.vetoring.core.screening

import dev.velkipo.vetoring.core.data.db.ScheduleWindowEntity
import dev.velkipo.vetoring.core.data.db.ScopeIds
import dev.velkipo.vetoring.core.data.db.ScopeSettingsEntity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ScheduleEvaluatorTest {

    @Test
    fun sameDayWindow_respectsDaysAndTime() {
        // 2026-11-30 is Monday (bit 0 = 1)
        val monMorning = LocalDateTime.of(2026, 11, 30, 9, 30)
        val monNight = LocalDateTime.of(2026, 11, 30, 22, 0)
        val tueMorning = LocalDateTime.of(2026, 12, 1, 9, 30)

        val mondayOnlyMask = 0b0000001
        val start = 8 * 60
        val end = 18 * 60

        assertTrue(ScheduleEvaluator.isScheduleActive(monMorning, mondayOnlyMask, start, end))
        assertFalse(ScheduleEvaluator.isScheduleActive(monNight, mondayOnlyMask, start, end))
        assertFalse(ScheduleEvaluator.isScheduleActive(tueMorning, mondayOnlyMask, start, end))
    }

    @Test
    fun overnightWindow_matchesEveningOfScheduledDayAndFollowingMorning() {
        // Monday 22:00..07:00 Tuesday morning
        val mondayOnlyMask = 0b0000001
        val start = 22 * 60
        val end = 7 * 60

        val mon23 = LocalDateTime.of(2026, 11, 30, 23, 0)
        val tue06 = LocalDateTime.of(2026, 12, 1, 6, 30)
        val tue08 = LocalDateTime.of(2026, 12, 1, 8, 0)

        assertTrue(ScheduleEvaluator.isScheduleActive(mon23, mondayOnlyMask, start, end))
        assertTrue(ScheduleEvaluator.isScheduleActive(tue06, mondayOnlyMask, start, end))
        assertFalse(ScheduleEvaluator.isScheduleActive(tue08, mondayOnlyMask, start, end))
    }

    @Test
    fun multipleWindowsAndInvertMode_workCorrectly() {
        val windows = listOf(
            // Mon..Fri morning 09:00..13:00
            ScheduleWindowEntity(id = 1, scopeId = ScopeIds.GLOBAL, daysMask = 0b0011111, startMinute = 9 * 60, endMinute = 13 * 60),
            // Mon..Fri afternoon 16:00..20:00
            ScheduleWindowEntity(id = 2, scopeId = ScopeIds.GLOBAL, daysMask = 0b0011111, startMinute = 16 * 60, endMinute = 20 * 60)
        )

        val mon10 = LocalDateTime.of(2026, 11, 30, 10, 0)
        val mon14 = LocalDateTime.of(2026, 11, 30, 14, 30)
        val mon18 = LocalDateTime.of(2026, 11, 30, 18, 0)
        val sat10 = LocalDateTime.of(2026, 12, 5, 10, 0)

        val insideSettings = ScopeSettingsEntity(scopeId = ScopeIds.GLOBAL, scheduleEnabled = true, scheduleInvert = false)
        assertTrue(ScheduleEvaluator.shouldScreenNow(mon10, insideSettings, windows))
        assertFalse(ScheduleEvaluator.shouldScreenNow(mon14, insideSettings, windows))
        assertTrue(ScheduleEvaluator.shouldScreenNow(mon18, insideSettings, windows))
        assertFalse(ScheduleEvaluator.shouldScreenNow(sat10, insideSettings, windows))

        // Inverted: do NOT filter inside those windows
        val outsideSettings = insideSettings.copy(scheduleInvert = true)
        assertFalse(ScheduleEvaluator.shouldScreenNow(mon10, outsideSettings, windows))
        assertTrue(ScheduleEvaluator.shouldScreenNow(mon14, outsideSettings, windows))
        assertFalse(ScheduleEvaluator.shouldScreenNow(mon18, outsideSettings, windows))
        assertTrue(ScheduleEvaluator.shouldScreenNow(sat10, outsideSettings, windows))
    }

    @Test
    fun endMinuteBoundary_stopsExactlyAtZeroZeroSeconds() {
        val allDays = 0b1111111
        // 00:00 - 01:00
        assertTrue(ScheduleEvaluator.isScheduleActive(LocalDateTime.of(2026, 12, 2, 0, 0, 0), allDays, 0, 60))
        assertTrue(ScheduleEvaluator.isScheduleActive(LocalDateTime.of(2026, 12, 2, 0, 59, 59), allDays, 0, 60))
        assertFalse(ScheduleEvaluator.isScheduleActive(LocalDateTime.of(2026, 12, 2, 1, 0, 0), allDays, 0, 60))
        assertFalse(ScheduleEvaluator.isScheduleActive(LocalDateTime.of(2026, 12, 2, 1, 0, 30), allDays, 0, 60))

        // Overnight 22:00 - 07:00 stops at 07:00:00
        assertTrue(ScheduleEvaluator.isScheduleActive(LocalDateTime.of(2026, 12, 2, 6, 59, 59), allDays, 22 * 60, 7 * 60))
        assertFalse(ScheduleEvaluator.isScheduleActive(LocalDateTime.of(2026, 12, 2, 7, 0, 0), allDays, 22 * 60, 7 * 60))

        // 00:00 - 23:59 covers the full day through 23:59:59
        assertTrue(ScheduleEvaluator.isScheduleActive(LocalDateTime.of(2026, 12, 2, 23, 59, 59), allDays, 0, 1439))
    }

    @Test
    fun disabledSchedulesZeroDaysMaskAndLegacyFallback_behavePredictably() {
        // daysMask = 0 is never active even across full-day 0..1439 window
        assertFalse(ScheduleEvaluator.isScheduleActive(LocalDateTime.of(2026, 12, 2, 12, 0), 0, 0, 1439))

        // When scheduleEnabled = false, shouldScreenNow is ALWAYS true regardless of invert or empty mask
        val disabled = ScopeSettingsEntity(
            scopeId = ScopeIds.GLOBAL,
            scheduleEnabled = false,
            scheduleInvert = true,
            scheduleDaysMask = 0
        )
        assertTrue(ScheduleEvaluator.shouldScreenNow(LocalDateTime.of(2026, 12, 2, 12, 0), disabled, emptyList()))

        // When windows list is non-empty but every window has enabled = false -> never matches window
        val disabledWindows = listOf(
            ScheduleWindowEntity(id = 1, scopeId = ScopeIds.GLOBAL, daysMask = 0b1111111, startMinute = 0, endMinute = 1439, enabled = false)
        )
        val enabledSettings = ScopeSettingsEntity(scopeId = ScopeIds.GLOBAL, scheduleEnabled = true, scheduleInvert = false)
        assertFalse(ScheduleEvaluator.shouldScreenNow(LocalDateTime.of(2026, 12, 2, 12, 0), enabledSettings, disabledWindows))
        assertTrue(ScheduleEvaluator.shouldScreenNow(LocalDateTime.of(2026, 12, 2, 12, 0), enabledSettings.copy(scheduleInvert = true), disabledWindows))

        // Legacy fallback when windows list is empty reads ScopeSettingsEntity fields
        val legacySettings = ScopeSettingsEntity(
            scopeId = ScopeIds.SIM_1,
            scheduleEnabled = true,
            scheduleInvert = false,
            scheduleDaysMask = ScheduleEvaluator.dayBit(java.time.DayOfWeek.SUNDAY),
            scheduleStartMinute = 22 * 60,
            scheduleEndMinute = 6 * 60
        )
        // Sunday 2026-12-06 23:15 -> active, Monday 2026-12-07 05:30 (overnight wrap Sunday->Monday) -> active, Monday 06:00 -> inactive
        assertTrue(ScheduleEvaluator.shouldScreenNow(LocalDateTime.of(2026, 12, 6, 23, 15), legacySettings, emptyList()))
        assertTrue(ScheduleEvaluator.shouldScreenNow(LocalDateTime.of(2026, 12, 7, 5, 30), legacySettings, emptyList()))
        assertFalse(ScheduleEvaluator.shouldScreenNow(LocalDateTime.of(2026, 12, 7, 6, 0), legacySettings, emptyList()))
    }
}
