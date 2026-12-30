package com.sahl.renew.domain.logic

import com.sahl.renew.domain.model.BillingCycle
import com.sahl.renew.domain.model.CurrencySpendSummary
import com.sahl.renew.domain.model.ItemStatus
import com.sahl.renew.domain.model.ItemType
import com.sahl.renew.domain.model.RenewConstants
import com.sahl.renew.domain.model.RenewalItem
import com.sahl.renew.domain.model.UrgencyLevel
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object RenewalCalculator {

    private const val WEEKS_PER_YEAR = 52.0
    private const val DAYS_PER_YEAR = 365.0
    private const val MONTHS_PER_YEAR = 12.0

    /**
     * Advances a due date by one billing cycle with month-end clamping
     * (e.g., Jan 31 + 1 month -> Feb 28 in common years, Feb 29 in leap years).
     */
    fun advanceDueDate(
        currentDueDate: LocalDate,
        cycle: BillingCycle,
        customDays: Int = 30
    ): LocalDate {
        return when (cycle) {
            BillingCycle.WEEKLY -> currentDueDate.plusWeeks(1)
            BillingCycle.MONTHLY -> currentDueDate.plusMonths(1)
            BillingCycle.QUARTERLY -> currentDueDate.plusMonths(3)
            BillingCycle.SEMI_ANNUAL -> currentDueDate.plusMonths(6)
            BillingCycle.YEARLY -> currentDueDate.plusYears(1)
            BillingCycle.CUSTOM_DAYS -> currentDueDate.plusDays(customDays.coerceAtLeast(1).toLong())
        }
    }

    /**
     * Advances a date until it is strictly after [referenceDate] (or at least one cycle if already future).
     */
    fun advanceDueDatePast(
        currentDueDate: LocalDate,
        cycle: BillingCycle,
        customDays: Int = 30,
        referenceDate: LocalDate = LocalDate.now()
    ): LocalDate {
        var next = advanceDueDate(currentDueDate, cycle, customDays)
        var guard = 0
        while (!next.isAfter(referenceDate) && guard < 1200) {
            next = advanceDueDate(next, cycle, customDays)
            guard++
        }
        return next
    }

    /**
     * Calculates warranty expiry date from purchase date and duration in months.
     */
    fun calculateWarrantyExpiry(purchaseDate: LocalDate, durationMonths: Int): LocalDate {
        return purchaseDate.plusMonths(durationMonths.coerceAtLeast(1).toLong())
    }

    /**
     * Days remaining from [today] until [dueDate]. Negative means overdue.
     */
    fun daysUntilDue(dueDate: LocalDate, today: LocalDate = LocalDate.now()): Long {
        return ChronoUnit.DAYS.between(today, dueDate)
    }

    /**
     * Classifies urgency for display and sorting.
     */
    fun classifyUrgency(
        item: RenewalItem,
        today: LocalDate = LocalDate.now(),
        dueSoonWindowDays: Long = RenewConstants.DUE_SOON_WINDOW_DAYS
    ): UrgencyLevel {
        if (item.status != ItemStatus.ACTIVE) return UrgencyLevel.INACTIVE
        val days = daysUntilDue(item.dueDate, today)
        return when {
            days < 0 -> UrgencyLevel.OVERDUE
            days == 0L -> UrgencyLevel.DUE_TODAY
            days <= dueSoonWindowDays -> UrgencyLevel.DUE_SOON
            else -> UrgencyLevel.UPCOMING
        }
    }

    /**
     * Normalizes a single subscription amount to its monthly equivalent.
     */
    fun normalizeToMonthly(amount: Double, cycle: BillingCycle, customDays: Int = 30): Double {
        if (amount <= 0.0) return 0.0
        return when (cycle) {
            BillingCycle.WEEKLY -> amount * (WEEKS_PER_YEAR / MONTHS_PER_YEAR)
            BillingCycle.MONTHLY -> amount
            BillingCycle.QUARTERLY -> amount / 3.0
            BillingCycle.SEMI_ANNUAL -> amount / 6.0
            BillingCycle.YEARLY -> amount / MONTHS_PER_YEAR
            BillingCycle.CUSTOM_DAYS -> {
                val safeDays = customDays.coerceAtLeast(1).toDouble()
                amount * (DAYS_PER_YEAR / safeDays) / MONTHS_PER_YEAR
            }
        }
    }

    /**
     * Normalizes a single subscription amount to its annual equivalent.
     */
    fun normalizeToAnnual(amount: Double, cycle: BillingCycle, customDays: Int = 30): Double {
        if (amount <= 0.0) return 0.0
        return when (cycle) {
            BillingCycle.WEEKLY -> amount * WEEKS_PER_YEAR
            BillingCycle.MONTHLY -> amount * MONTHS_PER_YEAR
            BillingCycle.QUARTERLY -> amount * 4.0
            BillingCycle.SEMI_ANNUAL -> amount * 2.0
            BillingCycle.YEARLY -> amount
            BillingCycle.CUSTOM_DAYS -> {
                val safeDays = customDays.coerceAtLeast(1).toDouble()
                amount * (DAYS_PER_YEAR / safeDays)
            }
        }
    }

    /**
     * Computes normalized monthly and annual subscription spend grouped by currency code.
     * Includes only ACTIVE subscriptions.
     */
    fun calculateSpendByCurrency(items: List<RenewalItem>): List<CurrencySpendSummary> {
        return items
            .filter { it.type == ItemType.SUBSCRIPTION && it.status == ItemStatus.ACTIVE }
            .groupBy { it.currency.trim().uppercase().ifBlank { "USD" } }
            .map { (currency, subs) ->
                val monthly = subs.sumOf { normalizeToMonthly(it.amount, it.billingCycle, it.customCycleDays) }
                val annual = subs.sumOf { normalizeToAnnual(it.amount, it.billingCycle, it.customCycleDays) }
                CurrencySpendSummary(
                    currency = currency,
                    monthlyTotal = monthly,
                    annualTotal = annual,
                    subscriptionCount = subs.size
                )
            }
            .sortedBy { it.currency }
    }

    /**
     * Returns the matching reminder offset (in days before due) that should trigger on [today],
     * or null if no reminder should fire. Overdue items return negative days only when
     * `includeOverdue` is true and item is 1 day overdue (or every day).
     */
    fun matchingReminderOffset(
        item: RenewalItem,
        today: LocalDate = LocalDate.now()
    ): Int? {
        if (item.status != ItemStatus.ACTIVE) return null
        val daysLeft = daysUntilDue(item.dueDate, today).toInt()
        if (daysLeft in item.reminderOffsetsDays) {
            return daysLeft
        }
        return null
    }

    /**
     * Returns items sorted by urgency (active overdue first, then due today, due soon, upcoming, then inactive).
     */
    fun sortByUrgency(
        items: List<RenewalItem>,
        today: LocalDate = LocalDate.now()
    ): List<RenewalItem> {
        return items.sortedWith(
            compareBy<RenewalItem> { item ->
                when (item.status) {
                    ItemStatus.ACTIVE -> 0
                    ItemStatus.PAUSED -> 1
                    ItemStatus.CANCELLED -> 2
                    ItemStatus.ARCHIVED -> 3
                }
            }.thenBy { daysUntilDue(it.dueDate, today) }
                .thenBy { it.name.lowercase() }
        )
    }

    /**
     * Safe ISO date parser returning null on invalid input.
     */
    fun parseDateOrNull(iso: String?): LocalDate? {
        if (iso.isNullOrBlank()) return null
        return runCatching { LocalDate.parse(iso.trim()) }.getOrNull()
    }
}
