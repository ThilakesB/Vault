package com.example.vault

import com.example.vault.data.VaultRepository
import com.example.vault.domain.FinanceCalculator
import com.example.vault.domain.MoneyFormatter
import com.example.vault.domain.RepaymentType
import com.example.vault.security.AutoLockPolicy
import com.example.vault.security.OwnerWhitelist
import com.example.vault.security.PinHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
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
    fun `EMI uses reducing balance interest and reconciles the final principal`() {
        val principal = MoneyFormatter.rupeesToPaise(100_000L)
        val schedule = FinanceCalculator.generateSchedule(
            principalPaise = principal,
            ratePercentMonthly = 2.0,
            tenureMonths = 12,
            startDateIso = "2026-01-15",
            repaymentType = RepaymentType.EMI
        )
        assertEquals(12, schedule.size)
        assertEquals(200_000L, schedule.first().interestDuePaise)
        assertEquals(745_596L, schedule.first().principalDuePaise)
        assertTrue(schedule[1].interestDuePaise < schedule.first().interestDuePaise)
        assertEquals(principal, schedule.sumOf { it.principalDuePaise })
        assertTrue(schedule.sumOf { it.interestDuePaise } < FinanceCalculator.totalSimpleInterestPaise(principal, 2.0, 12))

        val zeroRateSchedule = FinanceCalculator.generateSchedule(
            principalPaise = principal,
            ratePercentMonthly = 0.0,
            tenureMonths = 12,
            startDateIso = "2026-01-15",
            repaymentType = RepaymentType.EMI
        )
        assertEquals(0L, zeroRateSchedule.sumOf { it.interestDuePaise })
        assertEquals(principal, zeroRateSchedule.sumOf { it.principalDuePaise })
    }

    @Test
    fun `payment allocation prioritizes overdue interest, then current interest, then principal`() {
        val alloc = FinanceCalculator.allocatePayment(
            paymentPaise = 500_000L,
            overdueInterestDuePaise = 150_000L,
            currentInterestDuePaise = 200_000L,
            principalDuePaise = 1_000_000L
        )
        assertEquals(150_000L, alloc.toOverdueInterestPaise)
        assertEquals(200_000L, alloc.toCurrentInterestPaise)
        assertEquals(150_000L, alloc.toPrincipalPaise)
        assertEquals(0L, alloc.unallocatedPaise)
    }

    @Test
    fun `available balance and share percent calculate accurately`() {
        val available = FinanceCalculator.availableBalancePaise(
            contributionsPaise = 20_000_000L,
            withdrawalsPaise = 2_000_000L,
            outstandingPrincipalFundedPaise = 8_000_000L
        )
        assertEquals(10_000_000L, available)
        assertEquals(25.0, FinanceCalculator.sharePercent(10_000_000L, 40_000_000L), 0.001)
    }

    @Test
    fun `full CRUD for partner, partner tx, customer with guardian, loan, and payment works cleanly`() {
        // Partner + Transaction CRUD
        val partner = VaultRepository.addPartner("Test Partner", "9999988888", "Salem", "2026-12-09", "", 5_000_000L)
        assertTrue(VaultRepository.updatePartner(partner.id, "Test Partner Edited", "9999977777", "Erode", "2026-12-09", "Updated").isSuccess)
        val extraTx = VaultRepository.recordPartnerTransaction(partner.id, com.example.vault.domain.PartnerTxType.CONTRIBUTION, 1_000_000L, "2026-12-09", "Topup")
        assertTrue(extraTx.isSuccess)
        val txToDelete = VaultRepository.partnerTransactions.value.first { it.partnerId == partner.id && it.note == "Topup" }
        assertTrue(VaultRepository.deletePartnerTransaction(txToDelete.id).isSuccess)

        // Customer + Guarantor CRUD (scoped under Partner)
        val customer = VaultRepository.addCustomer(partner.id, "Test Borrower", "9876500000", "Trichy", "Guardian One", "9876500001")
        assertTrue(VaultRepository.getCustomersForPartner(partner.id).any { it.id == customer.id })
        assertNotNull(VaultRepository.customers.value.find { it.id == customer.id && it.guarantorPhone == "9876500001" })
        assertTrue(VaultRepository.updateCustomer(customer.id, partner.id, "Test Borrower 2", "9876500002", "Trichy 2", "Guardian Two", "9876500003").isSuccess)

        // Loan + Guardian + Payment CRUD (create, update terms, record payment, reverse payment, delete loan)
        val loanRes = VaultRepository.createLoan(
            customer.id, partner.id, 1_000_000L, 2.0, 5, "2026-12-09", RepaymentType.MONTHLY_INTEREST_PRINCIPAL_END,
            guardianName = "Guardian Two", guardianPhone = "9876500003", guardianRelation = "Brother"
        )
        assertTrue(loanRes.isSuccess)
        val loan = loanRes.getOrThrow()
        assertEquals("Guardian Two", loan.guardianName)
        assertEquals("9876500003", loan.guardianPhone)
        assertTrue(VaultRepository.updateLoanTerms(loan.id, 1.5, 4, RepaymentType.EMI).isSuccess)
        val inst = VaultRepository.installments.value.first { it.loanId == loan.id }
        val pay = VaultRepository.recordPayment(inst.id, inst.totalDuePaise, "2026-12-09", com.example.vault.domain.PaymentMode.UPI, "Test pay").getOrThrow()
        VaultRepository.reversePayment(pay.id)
        assertTrue(VaultRepository.deleteLoan(loan.id).isSuccess)

        assertTrue(VaultRepository.deleteCustomer(customer.id).isSuccess)

        assertTrue(VaultRepository.deletePartner(partner.id).isSuccess)
    }

    @Test
    fun `overpayment is rejected without changing installment or payment history`() {
        val partner = VaultRepository.addPartner("Overpay Partner", "9999933333", "Salem", initialContributionPaise = MoneyFormatter.rupeesToPaise(50_000L))
        val customer = VaultRepository.addCustomer(partner.id, "Overpay Customer", "9999944444", "Salem", "", "")
        val loan = VaultRepository.createLoan(
            customerId = customer.id,
            partnerId = partner.id,
            principalPaise = MoneyFormatter.rupeesToPaise(10_000L),
            ratePercentMonthly = 2.0,
            tenureMonths = 5,
            startDate = "2026-12-09",
            repaymentType = RepaymentType.EMI
        ).getOrThrow()
        val installment = VaultRepository.installments.value.first { it.loanId == loan.id && it.remainingPaise > 0L }
        val paidBefore = installment.paidPaise
        val paymentCountBefore = VaultRepository.payments.value.size

        val result = VaultRepository.recordPayment(
            installmentId = installment.id,
            amountPaise = installment.remainingPaise + 1L,
            paidOn = "2026-12-09",
            mode = com.example.vault.domain.PaymentMode.UPI,
            note = "Overpayment regression test"
        )

        assertTrue(result.isFailure)
        assertEquals(paidBefore, VaultRepository.installments.value.first { it.id == installment.id }.paidPaise)
        assertEquals(paymentCountBefore, VaultRepository.payments.value.size)

        VaultRepository.deleteLoan(loan.id)
        VaultRepository.deleteCustomer(customer.id)
        VaultRepository.deletePartner(partner.id)
    }

    @Test
    fun `archiving customer retains loan history and counts collected interest only`() {
        val partner = VaultRepository.addPartner(
            "Archive Test Partner",
            "9999911111",
            "Salem",
            initialContributionPaise = MoneyFormatter.rupeesToPaise(50_000L)
        )
        val customer = VaultRepository.addCustomer(partner.id, "Archive Test Customer", "9999922222", "Salem", "", "")
        val loan = VaultRepository.createLoan(
            customerId = customer.id,
            partnerId = partner.id,
            principalPaise = MoneyFormatter.rupeesToPaise(10_000L),
            ratePercentMonthly = 2.0,
            tenureMonths = 5,
            startDate = "2026-12-09",
            repaymentType = RepaymentType.EMI
        ).getOrThrow()
        val installment = VaultRepository.installments.value.first { it.loanId == loan.id }
        val interestBefore = VaultRepository.getDashboardSummary().interestEarnedPaise
        val payment = VaultRepository.recordPayment(
            installment.id,
            installment.totalDuePaise,
            "2026-12-09",
            com.example.vault.domain.PaymentMode.UPI,
            "Interest accounting regression test"
        ).getOrThrow()

        assertEquals(
            interestBefore + installment.interestDuePaise,
            VaultRepository.getDashboardSummary().interestEarnedPaise
        )
        assertEquals(
            installment.interestDuePaise,
            VaultRepository.getPartnerSummaries().first { it.partner.id == partner.id }.interestEarnedPaise
        )

        val availableBeforeArchive = VaultRepository.getPartnerSummaries()
            .first { it.partner.id == partner.id }.availableBalancePaise
        assertTrue(VaultRepository.archiveCustomer(customer.id).isSuccess)
        assertTrue(VaultRepository.customers.value.first { it.id == customer.id }.archived)
        assertTrue(VaultRepository.getCustomersForPartner(partner.id).none { it.id == customer.id })
        assertTrue(VaultRepository.loans.value.any { it.id == loan.id })
        assertTrue(VaultRepository.installments.value.any { it.id == installment.id })
        assertTrue(VaultRepository.payments.value.any { it.id == payment.id })
        assertEquals(
            availableBeforeArchive,
            VaultRepository.getPartnerSummaries().first { it.partner.id == partner.id }.availableBalancePaise
        )
        assertTrue(
            VaultRepository.createLoan(
                customer.id,
                partner.id,
                MoneyFormatter.rupeesToPaise(1_000L),
                2.0,
                5,
                "2026-12-09",
                RepaymentType.EMI
            ).isFailure
        )

        assertTrue(VaultRepository.restoreCustomer(customer.id).isSuccess)
        assertTrue(VaultRepository.getCustomersForPartner(partner.id).any { it.id == customer.id })
        VaultRepository.reversePayment(payment.id)
        assertTrue(VaultRepository.deleteLoan(loan.id).isSuccess)
        assertTrue(VaultRepository.deleteCustomer(customer.id).isSuccess)
        assertTrue(VaultRepository.deletePartner(partner.id).isSuccess)
    }

    @Test
    fun `salted PBKDF2 PIN hashing, 5-minute auto-lock, and whitelist checks work`() {
        val salt = PinHasher.generateSaltHex()
        val hash = PinHasher.hashPinHex("4829", salt)
        assertTrue(PinHasher.verifyPin("4829", salt, hash))
        assertFalse(PinHasher.verifyPin("1234", salt, hash))

        assertFalse(AutoLockPolicy.shouldAutoLock(1_000L, 1_000L + 299_000L))
        assertTrue(AutoLockPolicy.shouldAutoLock(1_000L, 1_000L + 300_000L))

        assertTrue(OwnerWhitelist.isAllowedEmail("owner@vaultfinance.in"))
        assertFalse(OwnerWhitelist.isAllowedEmail("intruder@example.com"))
    }

    @Test
    fun `pie chart slices calculate exact share percent and 360 degree sweep for 40 partners in paise`() {
        val oneLakhPaise = MoneyFormatter.rupeesToPaise(100_000L) // 1,00,00,000 paise
        val fortyPartners = (1..40).map { idx ->
            Triple("p-$idx", "Partner $idx", oneLakhPaise)
        }
        val slices = FinanceCalculator.calculatePartnerShareSlices(fortyPartners)
        assertEquals(40, slices.size)
        slices.forEach { slice ->
            assertEquals(2.5, slice.sharePercent, 0.0001)
            assertEquals(9.0f, slice.sweepAngleDegrees, 0.001f)
        }
        assertEquals(100.0, slices.sumOf { it.sharePercent }, 0.001)
        assertEquals(360.0, slices.sumOf { it.sweepAngleDegrees.toDouble() }, 0.01)
        assertEquals("₹1,00,000.00", MoneyFormatter.formatPaise(oneLakhPaise, alwaysShowPaise = true))
    }
}
