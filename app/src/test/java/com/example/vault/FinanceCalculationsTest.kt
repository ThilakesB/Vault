package com.example.vault

import com.example.vault.domain.FinanceCalculator
import com.example.vault.domain.MoneyFormatter
import com.example.vault.domain.RepaymentType
import org.junit.Assert.assertEquals
import org.junit.Test

class FinanceCalculationsTest {

    @Test
    fun `indian rupee formatting groups digits correctly`() {
        assertEquals("₹1,00,000", MoneyFormatter.formatPaise(10_000_000L))
        assertEquals("₹50,000", MoneyFormatter.formatPaise(5_000_000L))
        assertEquals("₹1,250.50", MoneyFormatter.formatPaise(125_050L))
    }

    @Test
    fun `TC-03 loan of 1,00,000 at 2 percent monthly for 10 months`() {
        val principal = MoneyFormatter.rupeesToPaise(100_000L)
        val totalInterest = FinanceCalculator.totalSimpleInterestPaise(
            principalPaise = principal,
            ratePercentMonthly = 2.0,
            tenureMonths = 10
        )
        assertEquals(MoneyFormatter.rupeesToPaise(20_000L), totalInterest)

        val schedule = FinanceCalculator.generateSchedule(
            principalPaise = principal,
            ratePercentMonthly = 2.0,
            tenureMonths = 10,
            startDateIso = "2026-01-01",
            repaymentType = RepaymentType.MONTHLY_INTEREST_PRINCIPAL_END
        )
        assertEquals(10, schedule.size)
        assertEquals(principal, schedule.sumOf { it.principalDuePaise })
        assertEquals(totalInterest, schedule.sumOf { it.interestDuePaise })
    }

    @Test
    fun `EMI schedule sums exactly to principal plus interest`() {
        val principal = MoneyFormatter.rupeesToPaise(100_000L)
        val schedule = FinanceCalculator.generateSchedule(
            principalPaise = principal,
            ratePercentMonthly = 2.0,
            tenureMonths = 12,
            startDateIso = "2026-01-15",
            repaymentType = RepaymentType.EMI
        )
        assertEquals(12, schedule.size)
        assertEquals(principal, schedule.sumOf { it.principalDuePaise })
        assertEquals(
            FinanceCalculator.totalSimpleInterestPaise(principal, 2.0, 12),
            schedule.sumOf { it.interestDuePaise }
        )
    }

    @Test
    fun `payment allocation prioritizes overdue interest, then current interest, then principal`() {
        val alloc = FinanceCalculator.allocatePayment(
            paymentPaise = 500_000L, // ₹5,000
            overdueInterestDuePaise = 150_000L, // ₹1,500
            currentInterestDuePaise = 200_000L, // ₹2,000
            principalDuePaise = 1_000_000L // ₹10,000
        )
        assertEquals(150_000L, alloc.toOverdueInterestPaise)
        assertEquals(200_000L, alloc.toCurrentInterestPaise)
        assertEquals(150_000L, alloc.toPrincipalPaise)
        assertEquals(0L, alloc.unallocatedPaise)
    }

    @Test
    fun `available balance and share percent calculate accurately`() {
        val available = FinanceCalculator.availableBalancePaise(
            contributionsPaise = 20_000_000L, // ₹2,00,000
            withdrawalsPaise = 2_000_000L,   // ₹20,000
            outstandingPrincipalFundedPaise = 8_000_000L // ₹80,000
        )
        assertEquals(10_000_000L, available) // ₹1,00,000
        assertEquals(25.0, FinanceCalculator.sharePercent(10_000_000L, 40_000_000L), 0.001)
    }
}
