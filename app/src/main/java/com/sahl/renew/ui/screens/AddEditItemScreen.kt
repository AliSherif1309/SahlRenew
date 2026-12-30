package com.sahl.renew.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sahl.renew.R
import com.sahl.renew.domain.logic.RenewalCalculator
import com.sahl.renew.domain.model.BillingCycle
import com.sahl.renew.domain.model.ItemStatus
import com.sahl.renew.domain.model.ItemType
import com.sahl.renew.domain.model.RenewConstants
import com.sahl.renew.domain.model.RenewalItem
import com.sahl.renew.ui.components.IsoDatePickerDialog
import com.sahl.renew.ui.components.billingCycleLabel
import com.sahl.renew.ui.components.itemStatusLabel
import com.sahl.renew.ui.components.itemTypeLabel
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditItemScreen(
    existingItem: RenewalItem?,
    defaultCurrency: String,
    defaultReminderOffsets: List<Int>,
    onCopyAttachment: suspend (android.net.Uri) -> String?,
    onDeleteAttachment: (String?) -> Unit,
    onSave: (RenewalItem) -> Unit,
    onBack: () -> Unit
) {
    val isEditing = existingItem != null
    val scope = rememberCoroutineScope()

    var type by remember(existingItem) { mutableStateOf(existingItem?.type ?: ItemType.SUBSCRIPTION) }
    var name by remember(existingItem) { mutableStateOf(existingItem?.name ?: "") }
    var category by remember(existingItem) { mutableStateOf(existingItem?.category ?: "") }
    var amountText by remember(existingItem) {
        mutableStateOf(
            if (existingItem != null && existingItem.amount > 0.0) existingItem.amount.toString() else ""
        )
    }
    var currency by remember(existingItem) { mutableStateOf(existingItem?.currency ?: defaultCurrency) }
    var customCurrency by remember(existingItem) {
        val c = existingItem?.currency ?: defaultCurrency
        mutableStateOf(if (c !in RenewConstants.COMMON_CURRENCIES) c else "")
    }
    var useCustomCurrency by remember(existingItem) {
        mutableStateOf((existingItem?.currency ?: defaultCurrency) !in RenewConstants.COMMON_CURRENCIES)
    }
    var billingCycle by remember(existingItem) { mutableStateOf(existingItem?.billingCycle ?: BillingCycle.MONTHLY) }
    var customDaysText by remember(existingItem) { mutableStateOf((existingItem?.customCycleDays ?: 30).toString()) }
    var startDateIso by remember(existingItem) {
        mutableStateOf(existingItem?.startDateIso ?: LocalDate.now().toString())
    }
    var warrantyMonthsText by remember(existingItem) {
        mutableStateOf((existingItem?.warrantyDurationMonths ?: 12).toString())
    }
    var dueDateIso by remember(existingItem) {
        mutableStateOf(existingItem?.dueDateIso ?: LocalDate.now().plusMonths(1).toString())
    }
    var autoRenew by remember(existingItem) { mutableStateOf(existingItem?.autoRenew ?: true) }
    var merchantOrIssuer by remember(existingItem) { mutableStateOf(existingItem?.merchantOrIssuer ?: "") }
    var referenceNumber by remember(existingItem) { mutableStateOf(existingItem?.referenceNumber ?: "") }
    var paymentMethod by remember(existingItem) { mutableStateOf(existingItem?.paymentMethod ?: "") }
    var status by remember(existingItem) { mutableStateOf(existingItem?.status ?: ItemStatus.ACTIVE) }
    var reminderOffsets by remember(existingItem) {
        mutableStateOf(existingItem?.reminderOffsetsDays ?: defaultReminderOffsets)
    }
    var notes by remember(existingItem) { mutableStateOf(existingItem?.notes ?: "") }
    var attachmentPath by remember(existingItem) { mutableStateOf(existingItem?.attachmentPath) }

    var nameError by remember { mutableStateOf(false) }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showDueDatePicker by remember { mutableStateOf(false) }
    var cycleMenuExpanded by remember { mutableStateOf(false) }
    var statusMenuExpanded by remember { mutableStateOf(false) }

    // Auto-calculate warranty expiry when start date or duration changes (when not manually edited)
    LaunchedEffect(type, startDateIso, warrantyMonthsText) {
        if (type == ItemType.WARRANTY && existingItem == null) {
            val start = RenewalCalculator.parseDateOrNull(startDateIso)
            val months = warrantyMonthsText.toIntOrNull()
            if (start != null && months != null && months > 0) {
                dueDateIso = RenewalCalculator.calculateWarrantyExpiry(start, months).toString()
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val copied = onCopyAttachment(uri)
                if (copied != null) {
                    if (attachmentPath != null && attachmentPath != existingItem?.attachmentPath) {
                        onDeleteAttachment(attachmentPath)
                    }
                    attachmentPath = copied
                }
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val copied = onCopyAttachment(uri)
                if (copied != null) {
                    if (attachmentPath != null && attachmentPath != existingItem?.attachmentPath) {
                        onDeleteAttachment(attachmentPath)
                    }
                    attachmentPath = copied
                }
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(if (isEditing) R.string.edit_title else R.string.add_title),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (name.trim().isEmpty()) {
                                nameError = true
                                return@IconButton
                            }
                            val finalCurrency = (if (useCustomCurrency) customCurrency else currency)
                                .trim().uppercase().ifBlank { defaultCurrency }
                            val item = RenewalItem(
                                id = existingItem?.id ?: 0L,
                                type = type,
                                name = name.trim(),
                                category = category.trim(),
                                amount = amountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                                currency = finalCurrency,
                                billingCycle = billingCycle,
                                customCycleDays = customDaysText.toIntOrNull()?.coerceAtLeast(1) ?: 30,
                                startDateIso = if (type == ItemType.SUBSCRIPTION) null else startDateIso,
                                dueDateIso = dueDateIso,
                                autoRenew = autoRenew,
                                merchantOrIssuer = merchantOrIssuer.trim(),
                                referenceNumber = referenceNumber.trim(),
                                paymentMethod = paymentMethod.trim(),
                                warrantyDurationMonths = if (type == ItemType.WARRANTY) {
                                    warrantyMonthsText.toIntOrNull()?.coerceAtLeast(1) ?: 12
                                } else null,
                                reminderOffsetsDays = reminderOffsets.distinct().sortedDescending(),
                                notes = notes.trim(),
                                attachmentPath = attachmentPath,
                                status = status,
                                createdAtEpochMs = existingItem?.createdAtEpochMs ?: System.currentTimeMillis()
                            )
                            onSave(item)
                        }
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.action_save))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.label_item_type),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ItemType.entries.forEachIndexed { index, itemType ->
                    SegmentedButton(
                        selected = type == itemType,
                        onClick = { type = itemType },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = ItemType.entries.size)
                    ) {
                        Text(itemTypeLabel(itemType), maxLines = 1)
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    nameError = false
                },
                label = {
                    Text(
                        stringResource(
                            when (type) {
                                ItemType.SUBSCRIPTION -> R.string.label_name_subscription
                                ItemType.WARRANTY -> R.string.label_name_warranty
                                ItemType.DOCUMENT -> R.string.label_name_document
                            }
                        )
                    )
                },
                isError = nameError,
                supportingText = if (nameError) {
                    { Text(stringResource(R.string.validation_name_required)) }
                } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = category,
                onValueChange = { category = it },
                label = { Text(stringResource(R.string.label_category)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (type == ItemType.SUBSCRIPTION) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text(stringResource(R.string.label_amount)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    if (useCustomCurrency) {
                        OutlinedTextField(
                            value = customCurrency,
                            onValueChange = { customCurrency = it.take(6).uppercase() },
                            label = { Text(stringResource(R.string.label_custom_currency)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RenewConstants.COMMON_CURRENCIES.forEach { code ->
                        FilterChip(
                            selected = !useCustomCurrency && currency == code,
                            onClick = {
                                useCustomCurrency = false
                                currency = code
                            },
                            label = { Text(code) }
                        )
                    }
                    FilterChip(
                        selected = useCustomCurrency,
                        onClick = { useCustomCurrency = true },
                        label = { Text("+") }
                    )
                }

                ExposedDropdownMenuBox(
                    expanded = cycleMenuExpanded,
                    onExpandedChange = { cycleMenuExpanded = it }
                ) {
                    OutlinedTextField(
                        value = billingCycleLabel(billingCycle),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.label_billing_cycle)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = cycleMenuExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = cycleMenuExpanded,
                        onDismissRequest = { cycleMenuExpanded = false }
                    ) {
                        BillingCycle.entries.forEach { cycle ->
                            DropdownMenuItem(
                                text = { Text(billingCycleLabel(cycle)) },
                                onClick = {
                                    billingCycle = cycle
                                    cycleMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                if (billingCycle == BillingCycle.CUSTOM_DAYS) {
                    OutlinedTextField(
                        value = customDaysText,
                        onValueChange = { customDaysText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(stringResource(R.string.label_custom_days)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.label_auto_renew),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Switch(checked = autoRenew, onCheckedChange = { autoRenew = it })
                }

                OutlinedTextField(
                    value = paymentMethod,
                    onValueChange = { paymentMethod = it },
                    label = { Text(stringResource(R.string.label_payment_method)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (type == ItemType.WARRANTY) {
                OutlinedTextField(
                    value = merchantOrIssuer,
                    onValueChange = { merchantOrIssuer = it },
                    label = { Text(stringResource(R.string.label_merchant)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                DateSelectorField(
                    label = stringResource(R.string.label_purchase_date),
                    dateIso = startDateIso,
                    onClick = { showStartDatePicker = true }
                )

                OutlinedTextField(
                    value = warrantyMonthsText,
                    onValueChange = { warrantyMonthsText = it.filter { ch -> ch.isDigit() } },
                    label = { Text(stringResource(R.string.label_warranty_duration_months)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(6 to R.string.quick_duration_months, 12 to R.string.quick_duration_years, 24 to R.string.quick_duration_years, 36 to R.string.quick_duration_years).forEach { (months, resId) ->
                        val labelVal = if (months >= 12) months / 12 else months
                        FilterChip(
                            selected = warrantyMonthsText == months.toString(),
                            onClick = {
                                warrantyMonthsText = months.toString()
                                val start = RenewalCalculator.parseDateOrNull(startDateIso)
                                if (start != null) {
                                    dueDateIso = RenewalCalculator.calculateWarrantyExpiry(start, months).toString()
                                }
                            },
                            label = { Text(stringResource(resId, labelVal)) }
                        )
                    }
                }

                OutlinedTextField(
                    value = referenceNumber,
                    onValueChange = { referenceNumber = it },
                    label = { Text(stringResource(R.string.label_serial_number)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (type == ItemType.DOCUMENT) {
                OutlinedTextField(
                    value = merchantOrIssuer,
                    onValueChange = { merchantOrIssuer = it },
                    label = { Text(stringResource(R.string.label_issuer)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = referenceNumber,
                    onValueChange = { referenceNumber = it },
                    label = { Text(stringResource(R.string.label_reference_number)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DateSelectorField(
                    label = stringResource(R.string.label_issue_date),
                    dateIso = startDateIso,
                    onClick = { showStartDatePicker = true }
                )
            }

            DateSelectorField(
                label = stringResource(
                    if (type == ItemType.SUBSCRIPTION) R.string.label_next_due_date else R.string.label_expiry_date
                ),
                dateIso = dueDateIso,
                onClick = { showDueDatePicker = true }
            )

            ExposedDropdownMenuBox(
                expanded = statusMenuExpanded,
                onExpandedChange = { statusMenuExpanded = it }
            ) {
                OutlinedTextField(
                    value = itemStatusLabel(status),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.label_status)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = statusMenuExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                )
                ExposedDropdownMenu(
                    expanded = statusMenuExpanded,
                    onDismissRequest = { statusMenuExpanded = false }
                ) {
                    ItemStatus.entries.forEach { s ->
                        DropdownMenuItem(
                            text = { Text(itemStatusLabel(s)) },
                            onClick = {
                                status = s
                                statusMenuExpanded = false
                            }
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.label_reminders),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RenewConstants.AVAILABLE_REMINDER_OFFSETS.forEach { offset ->
                    val selected = offset in reminderOffsets
                    FilterChip(
                        selected = selected,
                        onClick = {
                            reminderOffsets = if (selected) {
                                reminderOffsets - offset
                            } else {
                                (reminderOffsets + offset).sortedDescending()
                            }
                        },
                        label = {
                            Text(
                                if (offset == 0) stringResource(R.string.offset_same_day)
                                else stringResource(R.string.offset_days, offset)
                            )
                        }
                    )
                }
            }

            // Attachment picker (Photo Picker & SAF - zero storage permissions)
            Text(
                text = stringResource(R.string.label_attachment),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_pick_photo))
                }
                OutlinedButton(
                    onClick = {
                        filePicker.launch(arrayOf("image/*", "application/pdf"))
                    }
                ) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_pick_file))
                }
                if (attachmentPath != null) {
                    TextButton(
                        onClick = {
                            if (attachmentPath != existingItem?.attachmentPath) {
                                onDeleteAttachment(attachmentPath)
                            }
                            attachmentPath = null
                        }
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.action_remove_attachment))
                    }
                }
            }
            Text(
                text = stringResource(
                    if (attachmentPath != null) R.string.attachment_attached else R.string.no_attachment
                ),
                style = MaterialTheme.typography.bodySmall,
                color = if (attachmentPath != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.label_notes)) },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        nameError = true
                        return@Button
                    }
                    val finalCurrency = (if (useCustomCurrency) customCurrency else currency)
                        .trim().uppercase().ifBlank { defaultCurrency }
                    val item = RenewalItem(
                        id = existingItem?.id ?: 0L,
                        type = type,
                        name = name.trim(),
                        category = category.trim(),
                        amount = amountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        currency = finalCurrency,
                        billingCycle = billingCycle,
                        customCycleDays = customDaysText.toIntOrNull()?.coerceAtLeast(1) ?: 30,
                        startDateIso = if (type == ItemType.SUBSCRIPTION) null else startDateIso,
                        dueDateIso = dueDateIso,
                        autoRenew = autoRenew,
                        merchantOrIssuer = merchantOrIssuer.trim(),
                        referenceNumber = referenceNumber.trim(),
                        paymentMethod = paymentMethod.trim(),
                        warrantyDurationMonths = if (type == ItemType.WARRANTY) {
                            warrantyMonthsText.toIntOrNull()?.coerceAtLeast(1) ?: 12
                        } else null,
                        reminderOffsetsDays = reminderOffsets.distinct().sortedDescending(),
                        notes = notes.trim(),
                        attachmentPath = attachmentPath,
                        status = status,
                        createdAtEpochMs = existingItem?.createdAtEpochMs ?: System.currentTimeMillis()
                    )
                    onSave(item)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.action_save))
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showStartDatePicker) {
        IsoDatePickerDialog(
            initialDateIso = startDateIso,
            onDismiss = { showStartDatePicker = false },
            onDateSelected = { selected ->
                startDateIso = selected
                if (type == ItemType.WARRANTY) {
                    val start = RenewalCalculator.parseDateOrNull(selected)
                    val months = warrantyMonthsText.toIntOrNull()
                    if (start != null && months != null && months > 0) {
                        dueDateIso = RenewalCalculator.calculateWarrantyExpiry(start, months).toString()
                    }
                }
            }
        )
    }

    if (showDueDatePicker) {
        IsoDatePickerDialog(
            initialDateIso = dueDateIso,
            onDismiss = { showDueDatePicker = false },
            onDateSelected = { dueDateIso = it }
        )
    }
}

@Composable
private fun DateSelectorField(
    label: String,
    dateIso: String,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = dateIso,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}
