package com.sahl.renew.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sahl.renew.R
import com.sahl.renew.domain.logic.RenewalCalculator
import com.sahl.renew.domain.model.BillingCycle
import com.sahl.renew.domain.model.CurrencySpendSummary
import com.sahl.renew.domain.model.ItemStatus
import com.sahl.renew.domain.model.ItemType
import com.sahl.renew.domain.model.RenewalItem
import com.sahl.renew.domain.model.UrgencyLevel
import com.sahl.renew.ui.theme.UrgencyDueSoon
import com.sahl.renew.ui.theme.UrgencyDueSoonContainer
import com.sahl.renew.ui.theme.UrgencyDueSoonDarkContainer
import com.sahl.renew.ui.theme.UrgencyOk
import com.sahl.renew.ui.theme.UrgencyOkContainer
import com.sahl.renew.ui.theme.UrgencyOkDarkContainer
import com.sahl.renew.ui.theme.UrgencyOverdue
import com.sahl.renew.ui.theme.UrgencyOverdueContainer
import com.sahl.renew.ui.theme.UrgencyOverdueDarkContainer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

@Composable
fun itemTypeLabel(type: ItemType): String = when (type) {
    ItemType.SUBSCRIPTION -> stringResource(R.string.type_subscription)
    ItemType.WARRANTY -> stringResource(R.string.type_warranty)
    ItemType.DOCUMENT -> stringResource(R.string.type_document)
}

@Composable
fun itemStatusLabel(status: ItemStatus): String = when (status) {
    ItemStatus.ACTIVE -> stringResource(R.string.status_active)
    ItemStatus.PAUSED -> stringResource(R.string.status_paused)
    ItemStatus.CANCELLED -> stringResource(R.string.status_cancelled)
    ItemStatus.ARCHIVED -> stringResource(R.string.status_archived)
}

@Composable
fun billingCycleLabel(cycle: BillingCycle): String = when (cycle) {
    BillingCycle.WEEKLY -> stringResource(R.string.cycle_weekly)
    BillingCycle.MONTHLY -> stringResource(R.string.cycle_monthly)
    BillingCycle.QUARTERLY -> stringResource(R.string.cycle_quarterly)
    BillingCycle.SEMI_ANNUAL -> stringResource(R.string.cycle_semi_annual)
    BillingCycle.YEARLY -> stringResource(R.string.cycle_yearly)
    BillingCycle.CUSTOM_DAYS -> stringResource(R.string.cycle_custom_days)
}

fun itemTypeIcon(type: ItemType): ImageVector = when (type) {
    ItemType.SUBSCRIPTION -> Icons.Rounded.Autorenew
    ItemType.WARRANTY -> Icons.Rounded.VerifiedUser
    ItemType.DOCUMENT -> Icons.Rounded.Description
}

fun formatMoney(amount: Double, currency: String): String {
    return String.format(Locale.US, "%.2f %s", amount, currency.uppercase())
}

@Composable
fun urgencyColors(urgency: UrgencyLevel): Pair<Color, Color> {
    val isDark = isSystemInDarkTheme()
    return when (urgency) {
        UrgencyLevel.OVERDUE -> (if (isDark) UrgencyOverdueDarkContainer else UrgencyOverdueContainer) to
            (if (isDark) Color(0xFFFCA5A5) else UrgencyOverdue)
        UrgencyLevel.DUE_TODAY, UrgencyLevel.DUE_SOON -> (if (isDark) UrgencyDueSoonDarkContainer else UrgencyDueSoonContainer) to
            (if (isDark) Color(0xFFFCD34D) else UrgencyDueSoon)
        UrgencyLevel.UPCOMING -> (if (isDark) UrgencyOkDarkContainer else UrgencyOkContainer) to
            (if (isDark) Color(0xFF6EE7B7) else UrgencyOk)
        UrgencyLevel.INACTIVE -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
}

@Composable
fun CountdownBadge(
    item: RenewalItem,
    today: LocalDate = LocalDate.now(),
    modifier: Modifier = Modifier
) {
    val urgency = RenewalCalculator.classifyUrgency(item, today)
    val days = RenewalCalculator.daysUntilDue(item.dueDate, today)
    val (bg, fg) = urgencyColors(urgency)
    val text = when {
        item.status != ItemStatus.ACTIVE -> itemStatusLabel(item.status)
        days < 0 -> stringResource(R.string.badge_overdue, -days)
        days == 0L -> stringResource(R.string.badge_due_today)
        days <= 30 -> stringResource(R.string.badge_in_days, days)
        else -> stringResource(R.string.badge_active)
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Text(
            text = text,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1
        )
    }
}

@Composable
fun SummaryDashboardCard(
    activeCount: Int,
    dueSoonCount: Int,
    overdueCount: Int,
    spendByCurrency: List<CurrencySpendSummary>,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricPill(
                    count = activeCount,
                    label = stringResource(R.string.summary_active_label),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                MetricPill(
                    count = dueSoonCount,
                    label = stringResource(R.string.summary_due_soon_label),
                    tint = UrgencyDueSoon,
                    modifier = Modifier.weight(1f)
                )
                MetricPill(
                    count = overdueCount,
                    label = stringResource(R.string.summary_overdue_label),
                    tint = UrgencyOverdue,
                    modifier = Modifier.weight(1f)
                )
            }

            if (spendByCurrency.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f))
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.summary_spend_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                spendByCurrency.forEach { summary ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = summary.currency,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "${stringResource(R.string.summary_monthly_label)}: ${formatMoney(summary.monthlyTotal, summary.currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${stringResource(R.string.summary_annual_label)}: ${formatMoney(summary.annualTotal, summary.currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricPill(
    count: Int,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = tint
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun RenewalItemCard(
    item: RenewalItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val today = LocalDate.now()
    val urgency = RenewalCalculator.classifyUrgency(item, today)
    val (_, accentColor) = urgencyColors(urgency)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = itemTypeIcon(item.type),
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                val subtitle = buildString {
                    append(itemTypeLabel(item.type))
                    if (item.category.isNotBlank()) {
                        append(" · ")
                        append(item.category)
                    } else if (item.merchantOrIssuer.isNotBlank()) {
                        append(" · ")
                        append(item.merchantOrIssuer)
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = item.dueDateIso,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (item.type == ItemType.SUBSCRIPTION && item.amount > 0.0) {
                        Text(
                            text = formatMoney(item.amount, item.currency),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            CountdownBadge(item = item, today = today)
        }
    }
}

@Composable
fun EmptyStateView(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.EventAvailable,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IsoDatePickerDialog(
    initialDateIso: String,
    onDismiss: () -> Unit,
    onDateSelected: (String) -> Unit
) {
    val initialDate = RenewalCalculator.parseDateOrNull(initialDateIso) ?: LocalDate.now()
    val initialMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = state.selectedDateMillis
                    if (millis != null) {
                        val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        onDateSelected(date.toString())
                    }
                    onDismiss()
                }
            ) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    ) {
        DatePicker(state = state)
    }
}
