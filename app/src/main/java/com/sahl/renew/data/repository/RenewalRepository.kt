package com.sahl.renew.data.repository

import androidx.room.withTransaction
import com.sahl.renew.data.local.SahlRenewDatabase
import com.sahl.renew.data.local.toDomain
import com.sahl.renew.data.local.toEntity
import com.sahl.renew.domain.logic.RenewalCalculator
import com.sahl.renew.domain.model.BillingCycle
import com.sahl.renew.domain.model.ItemStatus
import com.sahl.renew.domain.model.ItemType
import com.sahl.renew.domain.model.RenewalHistoryEntry
import com.sahl.renew.domain.model.RenewalItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class RenewalRepository(
    private val database: SahlRenewDatabase
) {
    private val dao = database.renewDao()

    fun observeAllItems(): Flow<List<RenewalItem>> =
        dao.observeAllItems().map { list -> list.map { it.toDomain() } }

    fun observeItemById(id: Long): Flow<RenewalItem?> =
        dao.observeItemById(id).map { it?.toDomain() }

    fun observeHistoryForItem(itemId: Long): Flow<List<RenewalHistoryEntry>> =
        dao.observeHistoryForItem(itemId).map { list -> list.map { it.toDomain() } }

    suspend fun getItemById(id: Long): RenewalItem? =
        dao.getItemById(id)?.toDomain()

    suspend fun getAllItemsOnce(): List<RenewalItem> =
        dao.getAllItemsOnce().map { it.toDomain() }

    suspend fun getActiveItemsOnce(): List<RenewalItem> =
        dao.getActiveItemsOnce().map { it.toDomain() }

    suspend fun getAllHistoryOnce(): List<RenewalHistoryEntry> =
        dao.getAllHistoryOnce().map { it.toDomain() }

    suspend fun saveItem(item: RenewalItem): Long {
        val now = System.currentTimeMillis()
        return if (item.id == 0L) {
            dao.insertItem(item.copy(createdAtEpochMs = now, updatedAtEpochMs = now).toEntity())
        } else {
            dao.updateItem(item.copy(updatedAtEpochMs = now).toEntity())
            item.id
        }
    }

    suspend fun deleteItem(item: RenewalItem) {
        dao.deleteItem(item.toEntity())
    }

    suspend fun restoreItem(item: RenewalItem, history: List<RenewalHistoryEntry>): Long {
        return database.withTransaction {
            val newId = dao.insertItem(item.copy(id = 0).toEntity())
            history.forEach { entry ->
                dao.insertHistory(entry.copy(id = 0, itemId = newId).toEntity())
            }
            newId
        }
    }

    suspend fun updateStatus(itemId: Long, status: ItemStatus) {
        val existing = dao.getItemById(itemId) ?: return
        dao.updateItem(existing.copy(status = status.name, updatedAtEpochMs = System.currentTimeMillis()))
    }

    suspend fun duplicateItem(itemId: Long, copySuffix: String = "(Copy)"): Long? {
        val existing = dao.getItemById(itemId)?.toDomain() ?: return null
        val now = System.currentTimeMillis()
        val copy = existing.copy(
            id = 0,
            name = "${existing.name} $copySuffix",
            status = ItemStatus.ACTIVE,
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        return dao.insertItem(copy.toEntity())
    }

    /**
     * One-tap "Mark Renewed": logs a [RenewalHistoryEntry] and advances the next due date
     * (handling month-end clamping and leap years via [RenewalCalculator]).
     */
    suspend fun markRenewed(
        itemId: Long,
        renewedDate: LocalDate = LocalDate.now(),
        amountPaid: Double,
        note: String = "",
        customNextDueDate: LocalDate? = null
    ): RenewalItem? {
        return database.withTransaction {
            val existing = dao.getItemById(itemId)?.toDomain() ?: return@withTransaction null
            val previousDue = existing.dueDate
            val nextDue = customNextDueDate ?: when (existing.type) {
                ItemType.SUBSCRIPTION -> RenewalCalculator.advanceDueDate(
                    currentDueDate = previousDue,
                    cycle = existing.billingCycle,
                    customDays = existing.customCycleDays
                )
                ItemType.WARRANTY -> RenewalCalculator.calculateWarrantyExpiry(
                    purchaseDate = renewedDate,
                    durationMonths = existing.warrantyDurationMonths ?: 12
                )
                ItemType.DOCUMENT -> RenewalCalculator.advanceDueDate(
                    currentDueDate = previousDue,
                    cycle = if (existing.billingCycle == BillingCycle.MONTHLY) BillingCycle.YEARLY else existing.billingCycle,
                    customDays = existing.customCycleDays
                )
            }

            dao.insertHistory(
                RenewalHistoryEntry(
                    itemId = existing.id,
                    renewedDateIso = renewedDate.toString(),
                    previousDueDateIso = previousDue.toString(),
                    newDueDateIso = nextDue.toString(),
                    amountPaid = amountPaid,
                    currency = existing.currency,
                    note = note.trim()
                ).toEntity()
            )

            val updated = existing.copy(
                dueDateIso = nextDue.toString(),
                status = ItemStatus.ACTIVE,
                updatedAtEpochMs = System.currentTimeMillis()
            )
            dao.updateItem(updated.toEntity())
            updated
        }
    }

    /**
     * Replaces or merges backup data atomically inside a Room transaction.
     */
    suspend fun importBackup(
        items: List<RenewalItem>,
        history: List<RenewalHistoryEntry>,
        replaceExisting: Boolean
    ) {
        database.withTransaction {
            if (replaceExisting) {
                dao.clearAllHistory()
                dao.clearAllItems()
            }
            val idMap = mutableMapOf<Long, Long>()
            items.forEach { item ->
                val newId = dao.insertItem(item.copy(id = 0).toEntity())
                idMap[item.id] = newId
            }
            history.forEach { entry ->
                val mappedItemId = idMap[entry.itemId] ?: return@forEach
                dao.insertHistory(entry.copy(id = 0, itemId = mappedItemId).toEntity())
            }
        }
    }
}
