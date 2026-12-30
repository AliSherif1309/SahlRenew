package com.sahl.renew.domain.model

import kotlinx.serialization.Serializable
import java.time.LocalDate

@Serializable
enum class ItemType {
    SUBSCRIPTION,
    WARRANTY,
    DOCUMENT
}

@Serializable
enum class BillingCycle {
    WEEKLY,
    MONTHLY,
    QUARTERLY,
    SEMI_ANNUAL,
    YEARLY,
    CUSTOM_DAYS
}

@Serializable
enum class ItemStatus {
    ACTIVE,
    PAUSED,
    CANCELLED,
    ARCHIVED
}

enum class UrgencyLevel {
    OVERDUE,
    DUE_TODAY,
    DUE_SOON,
    UPCOMING,
    INACTIVE
}

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class DashboardFilter {
    ALL,
    SUBSCRIPTIONS,
    WARRANTIES,
    DOCUMENTS,
    DUE_SOON,
    OVERDUE,
    ARCHIVED
}

@Serializable
data class RenewalItem(
    val id: Long = 0,
    val type: ItemType,
    val name: String,
    val category: String = "",
    val amount: Double = 0.0,
    val currency: String = "USD",
    val billingCycle: BillingCycle = BillingCycle.MONTHLY,
    val customCycleDays: Int = 30,
    val startDateIso: String? = null, // purchase date (warranty) or issue date (document)
    val dueDateIso: String,           // next due date / expiry date (ISO yyyy-MM-dd)
    val autoRenew: Boolean = true,
    val merchantOrIssuer: String = "",
    val referenceNumber: String = "", // serial/order/policy/doc number
    val paymentMethod: String = "",
    val warrantyDurationMonths: Int? = null,
    val reminderOffsetsDays: List<Int> = listOf(7, 1, 0),
    val notes: String = "",
    val attachmentPath: String? = null,
    val status: ItemStatus = ItemStatus.ACTIVE,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    val dueDate: LocalDate
        get() = LocalDate.parse(dueDateIso)

    val startDate: LocalDate?
        get() = startDateIso?.takeIf { it.isNotBlank() }?.let { LocalDate.parse(it) }
}

@Serializable
data class RenewalHistoryEntry(
    val id: Long = 0,
    val itemId: Long,
    val renewedDateIso: String,
    val previousDueDateIso: String,
    val newDueDateIso: String,
    val amountPaid: Double = 0.0,
    val currency: String = "USD",
    val note: String = "",
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

data class CurrencySpendSummary(
    val currency: String,
    val monthlyTotal: Double,
    val annualTotal: Double,
    val subscriptionCount: Int
)

data class AppSettings(
    val defaultReminderOffsets: List<Int> = DEFAULT_REMINDER_OFFSETS,
    val defaultCurrency: String = "USD",
    val themeMode: ThemeMode = ThemeMode.SYSTEM
)

object RenewConstants {
    val COMMON_CURRENCIES = listOf("USD", "EGP", "SAR", "AED", "EUR", "GBP")
    val AVAILABLE_REMINDER_OFFSETS = listOf(30, 14, 7, 3, 1, 0)
    const val DUE_SOON_WINDOW_DAYS = 30L
}

val DEFAULT_REMINDER_OFFSETS = listOf(7, 3, 1, 0)
