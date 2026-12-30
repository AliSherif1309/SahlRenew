package com.sahl.renew

import com.sahl.renew.domain.logic.RenewalCalculator
import com.sahl.renew.domain.model.BillingCycle
import com.sahl.renew.domain.model.ItemStatus
import com.sahl.renew.domain.model.ItemType
import com.sahl.renew.domain.model.RenewalItem
import com.sahl.renew.domain.model.UrgencyLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class RenewalCalculatorTest {

    @Test
    fun advanceDueDate_allCycles() {
        val base = LocalDate.of(2026, 3, 15)
        assertEquals(LocalDate.of(2026, 3, 22), RenewalCalculator.advanceDueDate(base, BillingCycle.WEEKLY))
        assertEquals(LocalDate.of(2026, 4, 15), RenewalCalculator.advanceDueDate(base, BillingCycle.MONTHLY))
        assertEquals(LocalDate.of(2026, 6, 15), RenewalCalculator.advanceDueDate(base, BillingCycle.QUARTERLY))
        assertEquals(LocalDate.of(2026, 9, 15), RenewalCalculator.advanceDueDate(base, BillingCycle.SEMI_ANNUAL))
        assertEquals(LocalDate.of(2027, 3, 15), RenewalCalculator.advanceDueDate(base, BillingCycle.YEARLY))
        assertEquals(LocalDate.of(2026, 4, 29), RenewalCalculator.advanceDueDate(base, BillingCycle.CUSTOM_DAYS, 45))
    }

    @Test
    fun advanceDueDate_monthEndAndLeapYearClamping() {
        // Non-leap year: Jan 31 -> Feb 28
        assertEquals(
            LocalDate.of(2025, 2, 28),
            RenewalCalculator.advanceDueDate(LocalDate.of(2025, 1, 31), BillingCycle.MONTHLY)
        )
        // Leap year: Jan 31 -> Feb 29
        assertEquals(
            LocalDate.of(2024, 2, 29),
            RenewalCalculator.advanceDueDate(LocalDate.of(2024, 1, 31), BillingCycle.MONTHLY)
        )
        // Leap day + 1 year -> Feb 28
        assertEquals(
            LocalDate.of(2025, 2, 28),
            RenewalCalculator.advanceDueDate(LocalDate.of(2024, 2, 29), BillingCycle.YEARLY)
        )
        // Mar 31 + 1 month -> Apr 30
        assertEquals(
            LocalDate.of(2026, 4, 30),
            RenewalCalculator.advanceDueDate(LocalDate.of(2026, 3, 31), BillingCycle.MONTHLY)
        )
    }

    @Test
    fun advanceDueDate_customDaysCoercesZeroToOne() {
        val base = LocalDate.of(2026, 1, 1)
        assertEquals(LocalDate.of(2026, 1, 2), RenewalCalculator.advanceDueDate(base, BillingCycle.CUSTOM_DAYS, 0))
    }

    @Test
    fun calculateWarrantyExpiry_handlesMonthsAndLeapYears() {
        assertEquals(
            LocalDate.of(2027, 5, 10),
            RenewalCalculator.calculateWarrantyExpiry(LocalDate.of(2026, 5, 10), 12)
        )
        assertEquals(
            LocalDate.of(2025, 2, 28),
            RenewalCalculator.calculateWarrantyExpiry(LocalDate.of(2024, 2, 29), 12)
        )
        assertEquals(
            LocalDate.of(2026, 2, 28),
            RenewalCalculator.calculateWarrantyExpiry(LocalDate.of(2026, 1, 31), 1)
        )
        assertEquals(
            LocalDate.of(2028, 2, 29),
            RenewalCalculator.calculateWarrantyExpiry(LocalDate.of(2026, 1, 31), 25)
        )
        assertEquals(
            LocalDate.of(2026, 11, 15),
            RenewalCalculator.calculateWarrantyExpiry(LocalDate.of(2026, 5, 15), 6)
        )
    }

    @Test
    fun daysUntilDue_andUrgencyClassification() {
        val today = LocalDate.of(2026, 6, 1)

        val overdue = sampleItem(dueDateIso = "2026-05-29")
        val dueToday = sampleItem(dueDateIso = "2026-06-01")
        val dueSoon = sampleItem(dueDateIso = "2026-06-20")
        val dueBoundary30 = sampleItem(dueDateIso = "2026-07-01")
        val upcoming = sampleItem(dueDateIso = "2026-08-15")
        val paused = sampleItem(dueDateIso = "2026-05-20", status = ItemStatus.PAUSED)

        assertEquals(-3L, RenewalCalculator.daysUntilDue(overdue.dueDate, today))
        assertEquals(UrgencyLevel.OVERDUE, RenewalCalculator.classifyUrgency(overdue, today))
        assertEquals(UrgencyLevel.DUE_TODAY, RenewalCalculator.classifyUrgency(dueToday, today))
        assertEquals(UrgencyLevel.DUE_SOON, RenewalCalculator.classifyUrgency(dueSoon, today))
        assertEquals(UrgencyLevel.DUE_SOON, RenewalCalculator.classifyUrgency(dueBoundary30, today))
        assertEquals(UrgencyLevel.UPCOMING, RenewalCalculator.classifyUrgency(upcoming, today))
        assertEquals(UrgencyLevel.INACTIVE, RenewalCalculator.classifyUrgency(paused, today))
    }

    @Test
    fun calculateSpendByCurrency_normalizesAndGroupsOnlyActiveSubscriptions() {
        val items = listOf(
            sampleItem(name = "Netflix", amount = 10.0, currency = "USD", cycle = BillingCycle.MONTHLY),
            sampleItem(name = "iCloud", amount = 120.0, currency = "USD", cycle = BillingCycle.YEARLY),
            sampleItem(name = "Gym", amount = 300.0, currency = "EGP", cycle = BillingCycle.QUARTERLY),
            sampleItem(name = "Paused Sub", amount = 50.0, currency = "USD", status = ItemStatus.PAUSED),
            sampleItem(name = "Passport", type = ItemType.DOCUMENT, amount = 100.0, currency = "USD")
        )

        val summary = RenewalCalculator.calculateSpendByCurrency(items)
        assertEquals(2, summary.size)

        val egp = summary[0]
        assertEquals("EGP", egp.currency)
        assertEquals(1, egp.subscriptionCount)
        assertEquals(100.0, egp.monthlyTotal, 0.001)
        assertEquals(1200.0, egp.annualTotal, 0.001)

        val usd = summary[1]
        assertEquals("USD", usd.currency)
        assertEquals(2, usd.subscriptionCount)
        assertEquals(20.0, usd.monthlyTotal, 0.001)
        assertEquals(240.0, usd.annualTotal, 0.001)
    }

    @Test
    fun matchingReminderOffset_firesOnlyOnConfiguredOffsets() {
        val today = LocalDate.of(2026, 6, 1)
        val item = sampleItem(dueDateIso = "2026-06-08", offsets = listOf(14, 7, 1, 0))
        assertEquals(7, RenewalCalculator.matchingReminderOffset(item, today))
        assertNull(RenewalCalculator.matchingReminderOffset(item, LocalDate.of(2026, 6, 3)))
        assertEquals(0, RenewalCalculator.matchingReminderOffset(item, LocalDate.of(2026, 6, 8)))

        val archived = item.copy(status = ItemStatus.ARCHIVED)
        assertNull(RenewalCalculator.matchingReminderOffset(archived, today))
    }

    @Test
    fun sortByUrgency_placesActiveOverdueFirstAndArchivedLast() {
        val today = LocalDate.of(2026, 6, 1)
        val sorted = RenewalCalculator.sortByUrgency(
            listOf(
                sampleItem(name = "Archived", dueDateIso = "2026-05-01", status = ItemStatus.ARCHIVED),
                sampleItem(name = "Future", dueDateIso = "2026-09-01"),
                sampleItem(name = "Overdue", dueDateIso = "2026-05-25"),
                sampleItem(name = "Today", dueDateIso = "2026-06-01")
            ),
            today
        )
        assertEquals(listOf("Overdue", "Today", "Future", "Archived"), sorted.map { it.name })
    }

    private fun sampleItem(
        name: String = "Test",
        type: ItemType = ItemType.SUBSCRIPTION,
        amount: Double = 10.0,
        currency: String = "USD",
        cycle: BillingCycle = BillingCycle.MONTHLY,
        dueDateIso: String = "2026-06-15",
        status: ItemStatus = ItemStatus.ACTIVE,
        offsets: List<Int> = listOf(7, 1, 0)
    ) = RenewalItem(
        id = 1L,
        type = type,
        name = name,
        amount = amount,
        currency = currency,
        billingCycle = cycle,
        dueDateIso = dueDateIso,
        status = status,
        reminderOffsetsDays = offsets
    )
}
