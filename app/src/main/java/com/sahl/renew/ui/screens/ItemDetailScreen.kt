package com.sahl.renew.ui.screens

import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sahl.renew.R
import com.sahl.renew.data.attachments.AttachmentStore
import com.sahl.renew.domain.logic.RenewalCalculator
import com.sahl.renew.domain.model.BillingCycle
import com.sahl.renew.domain.model.ItemStatus
import com.sahl.renew.domain.model.ItemType
import com.sahl.renew.domain.model.RenewalHistoryEntry
import com.sahl.renew.domain.model.RenewalItem
import com.sahl.renew.ui.components.CountdownBadge
import com.sahl.renew.ui.components.billingCycleLabel
import com.sahl.renew.ui.components.formatMoney
import com.sahl.renew.ui.components.itemStatusLabel
import com.sahl.renew.ui.components.itemTypeLabel
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ItemDetailScreen(
    item: RenewalItem?,
    history: List<RenewalHistoryEntry>,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onMarkRenewed: (amountPaid: Double, note: String) -> Unit,
    onTogglePause: (ItemStatus) -> Unit,
    onToggleArchive: (ItemStatus) -> Unit,
    onDuplicate: (String) -> Unit,
    onDelete: (RenewalItem) -> Unit
) {
    val context = LocalContext.current
    var showRenewDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.detail_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                actions = {
                    if (item != null) {
                        IconButton(onClick = { onEdit(item.id) }) {
                            Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.action_edit))
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_delete))
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (item == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(stringResource(R.string.empty_filtered_title))
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        CountdownBadge(item = item)
                    }
                    Text(
                        text = buildString {
                            append(itemTypeLabel(item.type))
                            if (item.category.isNotBlank()) append(" · ${item.category}")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (item.type == ItemType.SUBSCRIPTION && item.amount > 0.0) {
                        Text(
                            text = "${formatMoney(item.amount, item.currency)} · ${billingCycleLabel(item.billingCycle)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // One-tap Mark Renewed button
            Button(
                onClick = { showRenewDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_mark_renewed))
            }

            // Quick Actions Row
            val copySuffix = stringResource(R.string.action_copy_suffix)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val isPaused = item.status == ItemStatus.PAUSED
                AssistChip(
                    onClick = {
                        onTogglePause(if (isPaused) ItemStatus.ACTIVE else ItemStatus.PAUSED)
                    },
                    label = {
                        Text(stringResource(if (isPaused) R.string.action_resume else R.string.action_pause))
                    },
                    leadingIcon = {
                        Icon(
                            if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = null
                        )
                    }
                )
                val isArchived = item.status == ItemStatus.ARCHIVED
                AssistChip(
                    onClick = {
                        onToggleArchive(if (isArchived) ItemStatus.ACTIVE else ItemStatus.ARCHIVED)
                    },
                    label = {
                        Text(stringResource(if (isArchived) R.string.action_unarchive else R.string.action_archive))
                    },
                    leadingIcon = {
                        Icon(
                            if (isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                            contentDescription = null
                        )
                    }
                )
                AssistChip(
                    onClick = { onDuplicate(copySuffix) },
                    label = { Text(stringResource(R.string.action_duplicate)) },
                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) }
                )
            }

            // Details Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DetailRow(stringResource(R.string.label_status), itemStatusLabel(item.status))
                    DetailRow(stringResource(R.string.detail_due_date), item.dueDateIso)
                    if (!item.startDateIso.isNullOrBlank()) {
                        DetailRow(stringResource(R.string.detail_start_date), item.startDateIso)
                    }
                    if (item.type == ItemType.SUBSCRIPTION) {
                        DetailRow(
                            stringResource(R.string.label_auto_renew),
                            stringResource(if (item.autoRenew) R.string.detail_auto_renew_on else R.string.detail_auto_renew_off)
                        )
                        if (item.paymentMethod.isNotBlank()) {
                            DetailRow(stringResource(R.string.label_payment_method), item.paymentMethod)
                        }
                    }
                    if (item.type == ItemType.WARRANTY && item.warrantyDurationMonths != null) {
                        DetailRow(
                            stringResource(R.string.label_warranty_duration_months),
                            "${item.warrantyDurationMonths}"
                        )
                    }
                    if (item.merchantOrIssuer.isNotBlank()) {
                        DetailRow(
                            stringResource(if (item.type == ItemType.WARRANTY) R.string.label_merchant else R.string.label_issuer),
                            item.merchantOrIssuer
                        )
                    }
                    if (item.referenceNumber.isNotBlank()) {
                        DetailRow(
                            stringResource(if (item.type == ItemType.WARRANTY) R.string.label_serial_number else R.string.label_reference_number),
                            item.referenceNumber
                        )
                    }
                    if (item.reminderOffsetsDays.isNotEmpty()) {
                        val labels = item.reminderOffsetsDays.map {
                            if (it == 0) stringResource(R.string.offset_same_day)
                            else stringResource(R.string.offset_days, it)
                        }.joinToString(", ")
                        DetailRow(stringResource(R.string.label_reminders), labels)
                    }
                    if (item.notes.isNotBlank()) {
                        HorizontalDivider()
                        Text(
                            text = stringResource(R.string.label_notes),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = item.notes,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            // Attachment preview / open button
            if (!item.attachmentPath.isNullOrBlank()) {
                val path = item.attachmentPath
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.label_attachment),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (AttachmentStore.isImagePath(path)) {
                            val bitmap = remember(path) {
                                runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
                            }
                            if (bitmap != null) {
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val uri = AttachmentStore.contentUriForViewing(context, path) ?: return@OutlinedButton
                                val mime = AttachmentStore.mimeTypeForPath(path)
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(uri, mime)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching { context.startActivity(intent) }
                            }
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_open_attachment))
                        }
                    }
                }
            }

            // Renewal History
            Text(
                text = stringResource(R.string.detail_history_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            if (history.isEmpty()) {
                Text(
                    text = stringResource(R.string.detail_history_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                history.forEach { entry ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = entry.renewedDateIso,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (entry.amountPaid > 0.0) {
                                    Text(
                                        text = formatMoney(entry.amountPaid, entry.currency),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.detail_history_entry, entry.previousDueDateIso, entry.newDueDateIso),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (entry.note.isNotBlank()) {
                                Text(
                                    text = entry.note,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showRenewDialog && item != null) {
        val previewNextDue = when (item.type) {
            ItemType.SUBSCRIPTION -> RenewalCalculator.advanceDueDate(item.dueDate, item.billingCycle, item.customCycleDays)
            ItemType.WARRANTY -> RenewalCalculator.calculateWarrantyExpiry(LocalDate.now(), item.warrantyDurationMonths ?: 12)
            ItemType.DOCUMENT -> RenewalCalculator.advanceDueDate(
                item.dueDate,
                if (item.billingCycle == BillingCycle.MONTHLY) BillingCycle.YEARLY else item.billingCycle,
                item.customCycleDays
            )
        }
        var amountPaidText by remember { mutableStateOf(if (item.amount > 0.0) item.amount.toString() else "0") }
        var noteText by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showRenewDialog = false },
            title = { Text(stringResource(R.string.detail_renew_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.detail_renew_dialog_desc, previewNextDue.toString()))
                    OutlinedTextField(
                        value = amountPaidText,
                        onValueChange = { amountPaidText = it },
                        label = { Text(stringResource(R.string.detail_amount_paid)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text(stringResource(R.string.detail_renewal_note)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onMarkRenewed(amountPaidText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0, noteText)
                        showRenewDialog = false
                    }
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenewDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showDeleteDialog && item != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.detail_delete_title)) },
            text = { Text(stringResource(R.string.detail_delete_message, item.name)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDelete(item)
                    }
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}
