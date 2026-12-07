package dev.velkipo.vetoring.core.backup

import dev.velkipo.vetoring.core.data.db.AppConfigEntity
import dev.velkipo.vetoring.core.data.db.FilterListEntryEntity
import dev.velkipo.vetoring.core.data.db.FilterMode
import dev.velkipo.vetoring.core.data.db.ListType
import dev.velkipo.vetoring.core.data.db.PatternMatchType
import dev.velkipo.vetoring.core.data.db.ScheduleWindowEntity
import dev.velkipo.vetoring.core.data.db.ScopeIds
import dev.velkipo.vetoring.core.data.db.ScopeSettingsEntity
import dev.velkipo.vetoring.core.data.db.VetoAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {

    @Test
    fun encodeAndDecode_roundTripsConfigScopesSchedulesAndLists() {
        val original = VetoRingBackup(
            appVersion = "0.0.1",
            exportedAtEpochMs = 1_700_000_000_000L,
            appConfig = AppConfigEntity(
                useGlobalConfigForAllSims = false,
                useSharedListsForAllSims = false,
                historyRetentionDays = 30,
                useDynamicColor = true
            ),
            scopeSettings = listOf(
                ScopeSettingsEntity(
                    scopeId = ScopeIds.GLOBAL,
                    filterMode = FilterMode.CUSTOM,
                    vetoAction = VetoAction.SILENCE,
                    repeatCallExceptionEnabled = true,
                    repeatCallWindowSeconds = 240,
                    repeatCallMinCount = 4,
                    scheduleEnabled = true,
                    scheduleInvert = true
                ),
                ScopeSettingsEntity(
                    scopeId = ScopeIds.forSubscription(9),
                    filterMode = FilterMode.BLACKLIST,
                    linkedSubscriptionId = 9
                )
            ),
            scheduleWindows = listOf(
                ScheduleWindowEntity(
                    id = 42L,
                    scopeId = ScopeIds.GLOBAL,
                    daysMask = 0b0011111,
                    startMinute = 9 * 60,
                    endMinute = 18 * 60,
                    enabled = true
                )
            ),
            listEntries = listOf(
                FilterListEntryEntity(
                    id = 10L,
                    scopeId = ScopeIds.GLOBAL,
                    listType = ListType.BLACKLIST,
                    pattern = "+34910*",
                    matchType = PatternMatchType.WILDCARD,
                    label = "Spam \"Telecom\" \\ Test",
                    createdAtEpochMs = 1_700_000_000_123L
                ),
                FilterListEntryEntity(
                    id = 11L,
                    scopeId = ScopeIds.SIM_1,
                    listType = ListType.WHITELIST,
                    pattern = "611223344",
                    matchType = PatternMatchType.EXACT,
                    label = "Familia",
                    createdAtEpochMs = 1_700_000_000_456L
                )
            )
        )

        val json = BackupCodec.encode(original)
        val decodedResult = BackupCodec.decode(json)
        assertTrue(decodedResult.isSuccess)
        val decoded = decodedResult.getOrThrow()

        assertEquals(false, decoded.appConfig.useGlobalConfigForAllSims)
        assertEquals(false, decoded.appConfig.useSharedListsForAllSims)
        assertEquals(30, decoded.appConfig.historyRetentionDays)
        assertEquals(true, decoded.appConfig.useDynamicColor)
        assertEquals(true, decoded.appConfig.onboardingCompleted)

        // Default scopes GLOBAL, SIM_1, SIM_2 are always ensured alongside eSIM SUB_9
        val scopesById = decoded.scopeSettings.associateBy { it.scopeId }
        assertTrue(scopesById.containsKey(ScopeIds.GLOBAL))
        assertTrue(scopesById.containsKey(ScopeIds.SIM_1))
        assertTrue(scopesById.containsKey(ScopeIds.SIM_2))
        assertTrue(scopesById.containsKey("SUB_9"))

        val global = scopesById.getValue(ScopeIds.GLOBAL)
        assertEquals(VetoAction.SILENCE, global.vetoAction)
        assertEquals(true, global.repeatCallExceptionEnabled)
        assertEquals(240, global.repeatCallWindowSeconds)
        assertEquals(4, global.repeatCallMinCount)
        assertEquals(true, global.scheduleInvert)

        assertEquals(1, decoded.scheduleWindows.size)
        assertEquals(0L, decoded.scheduleWindows.first().id)
        assertEquals(9 * 60, decoded.scheduleWindows.first().startMinute)

        assertEquals(2, decoded.listEntries.size)
        assertEquals(0L, decoded.listEntries[0].id)
        assertEquals("Spam \"Telecom\" \\ Test", decoded.listEntries[0].label)
    }

    @Test
    fun decode_rejectsInvalidOrUnsupportedJson() {
        assertTrue(BackupCodec.decode("").isFailure)
        assertTrue(BackupCodec.decode("{not-json}").isFailure)
        assertTrue(BackupCodec.decode("""{"schemaVersion":99,"appConfig":{},"scopeSettings":[],"listEntries":[]}""").isFailure)
        assertTrue(BackupCodec.decode("""{"schemaVersion":1}""").isFailure)
    }

    @Test
    fun decode_filtersCrossListConflictsAndClampsRepeatCount() {
        val raw = """
            {
              "schemaVersion": 1,
              "appConfig": {
                "useGlobalConfigForAllSims": true,
                "useSharedListsForAllSims": true,
                "historyRetentionDays": 0
              },
              "scopeSettings": [
                {
                  "scopeId": "GLOBAL",
                  "repeatCallMinCount": 99,
                  "repeatCallWindowSeconds": 1
                }
              ],
              "scheduleWindows": [],
              "listEntries": [
                {
                  "scopeId": "GLOBAL",
                  "listType": "WHITELIST",
                  "pattern": "611223344",
                  "matchType": "EXACT",
                  "label": "Allowed"
                },
                {
                  "scopeId": "GLOBAL",
                  "listType": "BLACKLIST",
                  "pattern": "+34611223344",
                  "matchType": "EXACT",
                  "label": "Conflict"
                }
              ]
            }
        """.trimIndent()

        val decoded = BackupCodec.decode(raw).getOrThrow()
        val global = decoded.scopeSettings.first { it.scopeId == ScopeIds.GLOBAL }
        assertEquals(10, global.repeatCallMinCount)
        assertEquals(5, global.repeatCallWindowSeconds)
        assertEquals(0, decoded.appConfig.historyRetentionDays)
        assertEquals(1, decoded.listEntries.size)
        assertEquals(ListType.WHITELIST, decoded.listEntries.first().listType)
    }

    @Test
    fun decode_defaultsOptionalAppearanceAndDeduplicatesSameListEntriesAndSchedules() {
        val raw = """
            {
              "schemaVersion": 1,
              "appConfig": {
                "useGlobalConfigForAllSims": true,
                "useSharedListsForAllSims": false,
                "historyRetentionDays": -5
              },
              "scopeSettings": [
                {
                  "scopeId": "SIM_1",
                  "filterMode": "CUSTOM",
                  "vetoAction": "SILENCE",
                  "scheduleDaysMask": 255,
                  "scheduleStartMinute": -10,
                  "scheduleEndMinute": 2000,
                  "repeatCallMinCount": 0,
                  "repeatCallWindowSeconds": 9999
                }
              ],
              "scheduleWindows": [
                {
                  "scopeId": "SIM_1",
                  "daysMask": 31,
                  "startMinute": 480,
                  "endMinute": 1080,
                  "enabled": false
                }
              ],
              "listEntries": [
                {
                  "scopeId": "SIM_1",
                  "listType": "BLACKLIST",
                  "pattern": "0034 902 11 22 33",
                  "matchType": "EXACT",
                  "label": "  Soporte \\ España \n Spam  "
                },
                {
                  "scopeId": "SIM_1",
                  "listType": "BLACKLIST",
                  "pattern": "902112233",
                  "matchType": "EXACT",
                  "label": "Duplicate equivalent"
                },
                {
                  "scopeId": "SIM_1",
                  "listType": "BLACKLIST",
                  "pattern": "---",
                  "matchType": "PREFIX",
                  "label": "Blank after normalize"
                }
              ]
            }
        """.trimIndent()

        val decoded = BackupCodec.decode(raw).getOrThrow()

        // Legacy backup without useDynamicColor falls back cleanly to false, negative retention coerces to 0
        assertEquals(false, decoded.appConfig.useDynamicColor)
        assertEquals(0, decoded.appConfig.historyRetentionDays)

        val sim1 = decoded.scopeSettings.first { it.scopeId == ScopeIds.SIM_1 }
        assertEquals(FilterMode.CUSTOM, sim1.filterMode)
        assertEquals(VetoAction.SILENCE, sim1.vetoAction)
        assertEquals(0b1111111, sim1.scheduleDaysMask)
        assertEquals(0, sim1.scheduleStartMinute)
        assertEquals(1439, sim1.scheduleEndMinute)
        assertEquals(2, sim1.repeatCallMinCount)
        assertEquals(3659, sim1.repeatCallWindowSeconds)

        assertEquals(1, decoded.scheduleWindows.size)
        assertEquals(false, decoded.scheduleWindows.first().enabled)

        // Normalized, deduplicated (902112233 dropped as equivalent to +34902112233), blank skipped
        assertEquals(1, decoded.listEntries.size)
        assertEquals("+34902112233", decoded.listEntries.first().pattern)
        assertEquals("Soporte \\ España \n Spam", decoded.listEntries.first().label)
    }
}
