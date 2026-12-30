package com.sahl.renew.data.backup

import com.sahl.renew.domain.logic.RenewalCalculator
import com.sahl.renew.domain.model.RenewalHistoryEntry
import com.sahl.renew.domain.model.RenewalItem
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant

@Serializable
data class BackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val appId: String = "com.sahl.renew",
    val exportedAtIso: String = Instant.now().toString(),
    val items: List<RenewalItem> = emptyList(),
    val history: List<RenewalHistoryEntry> = emptyList()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

sealed class BackupImportResult {
    data class Success(val payload: BackupPayload) : BackupImportResult()
    data class Error(val reason: String) : BackupImportResult()
}

object BackupManager {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun exportToJson(
        items: List<RenewalItem>,
        history: List<RenewalHistoryEntry>,
        exportedAtIso: String = Instant.now().toString()
    ): String {
        val payload = BackupPayload(
            schemaVersion = BackupPayload.CURRENT_SCHEMA_VERSION,
            appId = "com.sahl.renew",
            exportedAtIso = exportedAtIso,
            items = items,
            history = history
        )
        return json.encodeToString(payload)
    }

    fun importFromJson(rawJson: String): BackupImportResult {
        if (rawJson.isBlank()) {
            return BackupImportResult.Error("Backup file is empty.")
        }
        val payload = try {
            json.decodeFromString<BackupPayload>(rawJson)
        } catch (e: Exception) {
            return BackupImportResult.Error("Invalid JSON format: ${e.message ?: "parse error"}")
        }

        if (payload.schemaVersion < 1 || payload.schemaVersion > BackupPayload.CURRENT_SCHEMA_VERSION) {
            return BackupImportResult.Error("Unsupported backup schema version: ${payload.schemaVersion}")
        }

        if (payload.appId.isNotBlank() && payload.appId != "com.sahl.renew") {
            return BackupImportResult.Error("Backup belongs to a different app: ${payload.appId}")
        }

        // Validate items
        payload.items.forEachIndexed { index, item ->
            if (item.name.isBlank()) {
                return BackupImportResult.Error("Item #$index is missing a name.")
            }
            if (RenewalCalculator.parseDateOrNull(item.dueDateIso) == null) {
                return BackupImportResult.Error("Item '${item.name}' has an invalid due date: ${item.dueDateIso}")
            }
            if (!item.startDateIso.isNullOrBlank() && RenewalCalculator.parseDateOrNull(item.startDateIso) == null) {
                return BackupImportResult.Error("Item '${item.name}' has an invalid start date: ${item.startDateIso}")
            }
        }

        // Validate history dates
        payload.history.forEachIndexed { index, entry ->
            if (RenewalCalculator.parseDateOrNull(entry.renewedDateIso) == null ||
                RenewalCalculator.parseDateOrNull(entry.newDueDateIso) == null
            ) {
                return BackupImportResult.Error("History entry #$index has an invalid date.")
            }
        }

        return BackupImportResult.Success(payload)
    }

    fun exportToCsv(items: List<RenewalItem>): String {
        val sb = StringBuilder()
        sb.appendLine(
            listOf(
                "Name",
                "Type",
                "Status",
                "Category",
                "Amount",
                "Currency",
                "Billing Cycle",
                "Custom Days",
                "Start Date",
                "Due Date",
                "Auto Renew",
                "Merchant / Issuer",
                "Reference Number",
                "Payment Method",
                "Warranty Months",
                "Reminder Days",
                "Notes"
            ).joinToString(",") { escapeCsv(it) }
        )
        items.forEach { item ->
            sb.appendLine(
                listOf(
                    item.name,
                    item.type.name,
                    item.status.name,
                    item.category,
                    if (item.amount > 0.0) "%.2f".format(java.util.Locale.US, item.amount) else "",
                    item.currency,
                    item.billingCycle.name,
                    item.customCycleDays.toString(),
                    item.startDateIso.orEmpty(),
                    item.dueDateIso,
                    item.autoRenew.toString(),
                    item.merchantOrIssuer,
                    item.referenceNumber,
                    item.paymentMethod,
                    item.warrantyDurationMonths?.toString().orEmpty(),
                    item.reminderOffsetsDays.joinToString(";"),
                    item.notes
                ).joinToString(",") { escapeCsv(it) }
            )
        }
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        val needsQuoting = value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r")
        if (!needsQuoting) return value
        return "\"" + value.replace("\"", "\"\"") + "\""
    }
}
