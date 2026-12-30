package com.sahl.renew

import com.sahl.renew.data.backup.BackupImportResult
import com.sahl.renew.data.backup.BackupManager
import com.sahl.renew.domain.model.BillingCycle
import com.sahl.renew.domain.model.ItemStatus
import com.sahl.renew.domain.model.ItemType
import com.sahl.renew.domain.model.RenewalHistoryEntry
import com.sahl.renew.domain.model.RenewalItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupManagerTest {

    @Test
    fun jsonExportImport_roundTripPreservesItemsAndHistory() {
        val items = listOf(
            RenewalItem(
                id = 10L,
                type = ItemType.SUBSCRIPTION,
                name = "Cloud Storage",
                category = "Tech",
                amount = 9.99,
                currency = "USD",
                billingCycle = BillingCycle.MONTHLY,
                dueDateIso = "2026-07-01",
                autoRenew = true,
                reminderOffsetsDays = listOf(7, 1, 0),
                notes = "Family plan",
                status = ItemStatus.ACTIVE
            ),
            RenewalItem(
                id = 20L,
                type = ItemType.WARRANTY,
                name = "Laptop",
                startDateIso = "2025-01-15",
                dueDateIso = "2027-01-15",
                warrantyDurationMonths = 24,
                merchantOrIssuer = "Store XYZ",
                referenceNumber = "SN-12345"
            )
        )
        val history = listOf(
            RenewalHistoryEntry(
                id = 1L,
                itemId = 10L,
                renewedDateIso = "2026-06-01",
                previousDueDateIso = "2026-06-01",
                newDueDateIso = "2026-07-01",
                amountPaid = 9.99,
                currency = "USD",
                note = "Auto charged"
            )
        )

        val json = BackupManager.exportToJson(items, history, exportedAtIso = "2026-06-01T12:00:00Z")
        val result = BackupManager.importFromJson(json)

        assertTrue(result is BackupImportResult.Success)
        val payload = (result as BackupImportResult.Success).payload
        assertEquals(1, payload.schemaVersion)
        assertEquals("com.sahl.renew", payload.appId)
        assertEquals(2, payload.items.size)
        assertEquals(1, payload.history.size)
        assertEquals("Cloud Storage", payload.items[0].name)
        assertEquals(9.99, payload.items[0].amount, 0.001)
        assertEquals("SN-12345", payload.items[1].referenceNumber)
        assertEquals("2026-07-01", payload.history[0].newDueDateIso)
    }

    @Test
    fun jsonImport_rejectsInvalidSchemaOrAppIdOrBadDate() {
        assertTrue(BackupManager.importFromJson("") is BackupImportResult.Error)
        assertTrue(BackupManager.importFromJson("{not json") is BackupImportResult.Error)

        val wrongSchema = """{"schemaVersion":99,"appId":"com.sahl.renew","items":[],"history":[]}"""
        assertTrue(BackupManager.importFromJson(wrongSchema) is BackupImportResult.Error)

        val wrongApp = """{"schemaVersion":1,"appId":"com.other.app","items":[],"history":[]}"""
        assertTrue(BackupManager.importFromJson(wrongApp) is BackupImportResult.Error)

        val badDate = """{"schemaVersion":1,"appId":"com.sahl.renew","items":[{"name":"X","type":"DOCUMENT","dueDateIso":"not-a-date"}],"history":[]}"""
        assertTrue(BackupManager.importFromJson(badDate) is BackupImportResult.Error)
    }

    @Test
    fun csvExport_escapesQuotesCommasAndNewlines() {
        val items = listOf(
            RenewalItem(
                id = 1L,
                type = ItemType.DOCUMENT,
                name = "ID, \"Main\"",
                dueDateIso = "2027-01-01",
                notes = "Line 1\nLine 2"
            )
        )
        val csv = BackupManager.exportToCsv(items)
        val lines = csv.trimEnd().lines()
        assertTrue(lines.first().startsWith("Name,Type,Status,"))
        assertTrue(csv.contains("\"ID, \"\"Main\"\"\""))
        assertTrue(csv.contains("\"Line 1\nLine 2\""))
    }
}
