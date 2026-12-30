package com.sahl.renew.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sahl.renew.SahlRenewApp
import com.sahl.renew.data.attachments.AttachmentStore
import com.sahl.renew.data.backup.BackupImportResult
import com.sahl.renew.data.backup.BackupManager
import com.sahl.renew.data.backup.BackupPayload
import com.sahl.renew.domain.logic.RenewalCalculator
import com.sahl.renew.domain.model.AppSettings
import com.sahl.renew.domain.model.CurrencySpendSummary
import com.sahl.renew.domain.model.DashboardFilter
import com.sahl.renew.domain.model.ItemStatus
import com.sahl.renew.domain.model.ItemType
import com.sahl.renew.domain.model.RenewalHistoryEntry
import com.sahl.renew.domain.model.RenewalItem
import com.sahl.renew.domain.model.ThemeMode
import com.sahl.renew.domain.model.UrgencyLevel
import com.sahl.renew.notifications.RenewalCheckWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class DashboardUiState(
    val allItems: List<RenewalItem> = emptyList(),
    val filteredItems: List<RenewalItem> = emptyList(),
    val searchQuery: String = "",
    val selectedFilter: DashboardFilter = DashboardFilter.ALL,
    val activeCount: Int = 0,
    val dueSoonCount: Int = 0,
    val overdueCount: Int = 0,
    val spendByCurrency: List<CurrencySpendSummary> = emptyList(),
    val settings: AppSettings = AppSettings()
)

class RenewViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SahlRenewApp
    private val repository = app.repository
    private val settingsStore = app.settingsStore

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(DashboardFilter.ALL)

    val settings: StateFlow<AppSettings> = settingsStore.settings

    val uiState: StateFlow<DashboardUiState> = combine(
        repository.observeAllItems(),
        searchQuery,
        selectedFilter,
        settingsStore.settings
    ) { items, query, filter, appSettings ->
        val today = LocalDate.now()
        val activeItems = items.filter { it.status == ItemStatus.ACTIVE }
        val dueSoonCount = activeItems.count {
            val u = RenewalCalculator.classifyUrgency(it, today)
            u == UrgencyLevel.DUE_TODAY || u == UrgencyLevel.DUE_SOON
        }
        val overdueCount = activeItems.count {
            RenewalCalculator.classifyUrgency(it, today) == UrgencyLevel.OVERDUE
        }
        val spendByCurrency = RenewalCalculator.calculateSpendByCurrency(items)

        val trimmedQuery = query.trim().lowercase()
        val filtered = items.filter { item ->
            val matchesFilter = when (filter) {
                DashboardFilter.ALL -> item.status != ItemStatus.ARCHIVED
                DashboardFilter.SUBSCRIPTIONS -> item.type == ItemType.SUBSCRIPTION && item.status != ItemStatus.ARCHIVED
                DashboardFilter.WARRANTIES -> item.type == ItemType.WARRANTY && item.status != ItemStatus.ARCHIVED
                DashboardFilter.DOCUMENTS -> item.type == ItemType.DOCUMENT && item.status != ItemStatus.ARCHIVED
                DashboardFilter.DUE_SOON -> {
                    val u = RenewalCalculator.classifyUrgency(item, today)
                    u == UrgencyLevel.DUE_TODAY || u == UrgencyLevel.DUE_SOON
                }
                DashboardFilter.OVERDUE -> RenewalCalculator.classifyUrgency(item, today) == UrgencyLevel.OVERDUE
                DashboardFilter.ARCHIVED -> item.status == ItemStatus.ARCHIVED
            }
            val matchesQuery = trimmedQuery.isEmpty() ||
                item.name.lowercase().contains(trimmedQuery) ||
                item.category.lowercase().contains(trimmedQuery) ||
                item.merchantOrIssuer.lowercase().contains(trimmedQuery) ||
                item.referenceNumber.lowercase().contains(trimmedQuery) ||
                item.notes.lowercase().contains(trimmedQuery)
            matchesFilter && matchesQuery
        }

        DashboardUiState(
            allItems = items,
            filteredItems = RenewalCalculator.sortByUrgency(filtered, today),
            searchQuery = query,
            selectedFilter = filter,
            activeCount = activeItems.size,
            dueSoonCount = dueSoonCount,
            overdueCount = overdueCount,
            spendByCurrency = spendByCurrency,
            settings = appSettings
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState()
    )

    fun observeItem(id: Long): Flow<RenewalItem?> = repository.observeItemById(id)

    fun observeHistory(itemId: Long): Flow<List<RenewalHistoryEntry>> = repository.observeHistoryForItem(itemId)

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setFilter(filter: DashboardFilter) {
        selectedFilter.value = filter
    }

    fun saveItem(item: RenewalItem, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val savedId = repository.saveItem(item)
            RenewalCheckWorker.runNow(app)
            onSaved(savedId)
        }
    }

    fun deleteItem(item: RenewalItem, onDeleted: (List<RenewalHistoryEntry>) -> Unit = {}) {
        viewModelScope.launch {
            val historySnapshot = repository.getAllHistoryOnce().filter { it.itemId == item.id }
            repository.deleteItem(item)
            onDeleted(historySnapshot)
        }
    }

    fun restoreDeletedItem(item: RenewalItem, history: List<RenewalHistoryEntry>) {
        viewModelScope.launch {
            repository.restoreItem(item, history)
            RenewalCheckWorker.runNow(app)
        }
    }

    fun updateStatus(itemId: Long, status: ItemStatus) {
        viewModelScope.launch {
            repository.updateStatus(itemId, status)
        }
    }

    fun duplicateItem(itemId: Long, copySuffix: String, onDuplicated: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val newId = repository.duplicateItem(itemId, copySuffix)
            if (newId != null) onDuplicated(newId)
        }
    }

    fun markRenewed(
        itemId: Long,
        amountPaid: Double,
        note: String,
        onRenewed: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.markRenewed(
                itemId = itemId,
                renewedDate = LocalDate.now(),
                amountPaid = amountPaid,
                note = note
            )
            onRenewed()
        }
    }

    suspend fun copyAttachmentToPrivateStorage(uri: Uri): String? = withContext(Dispatchers.IO) {
        AttachmentStore.copyFromUri(app, uri)
    }

    fun deleteAttachmentFile(path: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            AttachmentStore.deleteIfExists(path)
        }
    }

    // Settings
    fun updateDefaultReminderOffsets(offsets: List<Int>) {
        settingsStore.updateDefaultReminderOffsets(offsets)
    }

    fun updateDefaultCurrency(currency: String) {
        settingsStore.updateDefaultCurrency(currency)
    }

    fun updateThemeMode(themeMode: ThemeMode) {
        settingsStore.updateThemeMode(themeMode)
    }

    // Backup & Export
    fun exportJsonToUri(uri: Uri, onComplete: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val items = repository.getAllItemsOnce()
                    val history = repository.getAllHistoryOnce()
                    val jsonString = BackupManager.exportToJson(items, history)
                    app.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(jsonString.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open destination stream")
                }
            }
            onComplete(result)
        }
    }

    fun exportCsvToUri(uri: Uri, onComplete: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val items = repository.getAllItemsOnce()
                    val csv = BackupManager.exportToCsv(items)
                    app.contentResolver.openOutputStream(uri)?.use { out ->
                        // Write UTF-8 BOM for clean Excel Arabic rendering
                        out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open destination stream")
                }
            }
            onComplete(result)
        }
    }

    fun parseBackupFromUri(uri: Uri, onResult: (BackupImportResult) -> Unit) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                val raw = runCatching {
                    app.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: return@runCatching null
                }.getOrNull() ?: return@withContext BackupImportResult.Error("Could not read selected file.")
                BackupManager.importFromJson(raw)
            }
            onResult(res)
        }
    }

    fun applyBackup(payload: BackupPayload, replaceExisting: Boolean, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.importBackup(payload.items, payload.history, replaceExisting)
            RenewalCheckWorker.runNow(app)
            onDone()
        }
    }
}
