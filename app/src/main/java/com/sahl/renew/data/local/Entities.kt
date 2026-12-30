package com.sahl.renew.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.sahl.renew.domain.model.BillingCycle
import com.sahl.renew.domain.model.ItemStatus
import com.sahl.renew.domain.model.ItemType
import com.sahl.renew.domain.model.RenewalHistoryEntry
import com.sahl.renew.domain.model.RenewalItem

@Entity(
    tableName = "renewal_items",
    indices = [
        Index(value = ["dueDateIso"]),
        Index(value = ["type"]),
        Index(value = ["status"])
    ]
)
data class RenewalItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val type: String,
    val name: String,
    val category: String,
    val amount: Double,
    val currency: String,
    val billingCycle: String,
    val customCycleDays: Int,
    val startDateIso: String?,
    val dueDateIso: String,
    val autoRenew: Boolean,
    val merchantOrIssuer: String,
    val referenceNumber: String,
    val paymentMethod: String,
    val warrantyDurationMonths: Int?,
    val reminderOffsetsCsv: String,
    val notes: String,
    val attachmentPath: String?,
    val status: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(
    tableName = "renewal_history",
    foreignKeys = [
        ForeignKey(
            entity = RenewalItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["itemId"])]
)
data class RenewalHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val itemId: Long,
    val renewedDateIso: String,
    val previousDueDateIso: String,
    val newDueDateIso: String,
    val amountPaid: Double,
    val currency: String,
    val note: String,
    val createdAtEpochMs: Long
)

fun RenewalItemEntity.toDomain(): RenewalItem {
    val parsedOffsets = reminderOffsetsCsv
        .split(",")
        .mapNotNull { it.trim().toIntOrNull() }
        .distinct()
        .sortedDescending()
    return RenewalItem(
        id = id,
        type = runCatching { ItemType.valueOf(type) }.getOrDefault(ItemType.SUBSCRIPTION),
        name = name,
        category = category,
        amount = amount,
        currency = currency,
        billingCycle = runCatching { BillingCycle.valueOf(billingCycle) }.getOrDefault(BillingCycle.MONTHLY),
        customCycleDays = customCycleDays,
        startDateIso = startDateIso,
        dueDateIso = dueDateIso,
        autoRenew = autoRenew,
        merchantOrIssuer = merchantOrIssuer,
        referenceNumber = referenceNumber,
        paymentMethod = paymentMethod,
        warrantyDurationMonths = warrantyDurationMonths,
        reminderOffsetsDays = parsedOffsets,
        notes = notes,
        attachmentPath = attachmentPath,
        status = runCatching { ItemStatus.valueOf(status) }.getOrDefault(ItemStatus.ACTIVE),
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs
    )
}

fun RenewalItem.toEntity(): RenewalItemEntity = RenewalItemEntity(
    id = id,
    type = type.name,
    name = name,
    category = category,
    amount = amount,
    currency = currency.trim().uppercase().ifBlank { "USD" },
    billingCycle = billingCycle.name,
    customCycleDays = customCycleDays.coerceAtLeast(1),
    startDateIso = startDateIso,
    dueDateIso = dueDateIso,
    autoRenew = autoRenew,
    merchantOrIssuer = merchantOrIssuer,
    referenceNumber = referenceNumber,
    paymentMethod = paymentMethod,
    warrantyDurationMonths = warrantyDurationMonths,
    reminderOffsetsCsv = reminderOffsetsDays.distinct().sortedDescending().joinToString(","),
    notes = notes,
    attachmentPath = attachmentPath,
    status = status.name,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

fun RenewalHistoryEntity.toDomain(): RenewalHistoryEntry = RenewalHistoryEntry(
    id = id,
    itemId = itemId,
    renewedDateIso = renewedDateIso,
    previousDueDateIso = previousDueDateIso,
    newDueDateIso = newDueDateIso,
    amountPaid = amountPaid,
    currency = currency,
    note = note,
    createdAtEpochMs = createdAtEpochMs
)

fun RenewalHistoryEntry.toEntity(): RenewalHistoryEntity = RenewalHistoryEntity(
    id = id,
    itemId = itemId,
    renewedDateIso = renewedDateIso,
    previousDueDateIso = previousDueDateIso,
    newDueDateIso = newDueDateIso,
    amountPaid = amountPaid,
    currency = currency.trim().uppercase().ifBlank { "USD" },
    note = note,
    createdAtEpochMs = createdAtEpochMs
)
