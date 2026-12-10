package com.example.vault

import com.example.vault.data.local.DueOverdueExportRow
import com.example.vault.data.local.LoanExportRow
import com.example.vault.data.local.PartnerExportRow
import com.example.vault.data.local.PaymentExportRow
import com.example.vault.domain.ExcelGenerator
import com.example.vault.domain.ExportReportData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipFile

class ExcelGeneratorTest {

    @Test
    fun `export handles 40 partners with many customers, zero-customer partner, zero-payment, overdue, and closed loans`() {
        val partners = mutableListOf<PartnerExportRow>()
        val loans = mutableListOf<LoanExportRow>()
        val payments = mutableListOf<PaymentExportRow>()
        val dueOverdue = mutableListOf<DueOverdueExportRow>()

        // Partner 1: 0 customers
        partners += PartnerExportRow(
            partnerId = "p-01",
            partnerName = "Partner 01 ZeroCust",
            phone = "9000000001",
            totalCustomers = 0,
            activeLoans = 0,
            closedLoans = 0,
            totalLoanGivenPaise = 0L,
            totalInterestExpectedPaise = 0L,
            totalInterestPaidPaise = 0L,
            totalPrincipalPaidPaise = 0L,
            overdueCustomersCount = 0,
            overdueAmountPaise = 0L
        )

        // Partners 2..40: 5 customers & loans each (195 loans total)
        for (pIdx in 2..40) {
            val pid = "p-${pIdx.toString().padStart(2, '0')}"
            val pName = "Partner ${pIdx.toString().padStart(2, '0')}"
            partners += PartnerExportRow(
                partnerId = pid,
                partnerName = pName,
                phone = "90000000${pIdx.toString().padStart(2, '0')}",
                totalCustomers = 5,
                activeLoans = 4,
                closedLoans = 1,
                totalLoanGivenPaise = 500_000_00L,
                totalInterestExpectedPaise = 60_000_00L,
                totalInterestPaidPaise = 20_000_00L,
                totalPrincipalPaidPaise = 100_000_00L,
                overdueCustomersCount = 1,
                overdueAmountPaise = 12_000_00L
            )

            for (cIdx in 1..5) {
                val cid = "$pid-c$cIdx"
                val lid = "$pid-l$cIdx"
                val isOverdue = cIdx == 1
                val isClosed = cIdx == 5
                val isZeroPayment = cIdx == 2

                loans += LoanExportRow(
                    partnerId = pid,
                    partnerName = pName,
                    customerId = cid,
                    customerName = "Customer $pIdx-$cIdx",
                    customerPhone = "987650$pIdx$cIdx",
                    customerAddress = "Address $cIdx",
                    loanId = lid,
                    principalPaise = 100_000_00L,
                    ratePercentMonthly = 2.0,
                    tenureMonths = 12,
                    repaymentType = if (cIdx % 2 == 0) "EMI" else "MONTHLY_INTEREST_PRINCIPAL_END",
                    startDate = "2026-01-01",
                    loanStatus = if (isClosed) "CLOSED" else "ACTIVE",
                    totalInterestExpectedPaise = 12_000_00L,
                    totalInterestPaidPaise = if (isClosed) 12_000_00L else if (isZeroPayment) 0L else 4_000_00L,
                    totalPrincipalPaidPaise = if (isClosed) 100_000_00L else 0L,
                    nextDueDate = if (isClosed) null else if (isOverdue) "2026-11-01" else "2027-01-01",
                    overdueDueDate = if (isOverdue) "2026-11-01" else null,
                    lastPaymentDate = if (isZeroPayment) null else "2026-10-05",
                    unpaidInstallmentCount = if (isClosed) 0 else 8,
                    overdueInstallmentCount = if (isOverdue) 1 else 0,
                    partialInstallmentCount = if (!isClosed && !isZeroPayment && !isOverdue) 1 else 0
                )

                if (!isZeroPayment) {
                    payments += PaymentExportRow(
                        paymentId = "pay-$lid",
                        paidOn = "2026-10-05",
                        partnerId = pid,
                        partnerName = pName,
                        customerName = "Customer $pIdx-$cIdx",
                        loanId = lid,
                        amountPaise = 4_000_00L,
                        interestDuePaise = 4_000_00L,
                        principalDuePaise = if (isClosed) 100_000_00L else 0L,
                        mode = if (cIdx % 2 == 0) "UPI" else "CASH",
                        note = "Installment"
                    )
                }

                if (isOverdue || isZeroPayment) {
                    dueOverdue += DueOverdueExportRow(
                        partnerId = pid,
                        partnerName = pName,
                        customerName = "Customer $pIdx-$cIdx",
                        phone = "987650$pIdx$cIdx",
                        loanId = lid,
                        dueDate = if (isOverdue) "2026-11-01" else "2027-01-01",
                        amountDuePaise = if (isOverdue) 12_000_00L else 2_000_00L,
                        lastPaymentDate = if (isZeroPayment) null else "2026-10-05"
                    )
                }
            }
        }

        val data = ExportReportData(
            generatedAtDisplay = "10-12-2026 23:45",
            todayIso = "2026-12-10",
            partners = partners,
            loans = loans,
            payments = payments,
            dueOverdue = dueOverdue
        )

        val tempFile = File.createTempFile("vault_export_test", ".xlsx")
        try {
            var lastProgress = 0f
            tempFile.outputStream().use { out ->
                ExcelGenerator.writeXlsx(data, out) { p -> lastProgress = p }
            }
            assertEquals(1f, lastProgress, 0.001f)
            assertTrue(tempFile.length() > 5_000L)

            ZipFile(tempFile).use { zip ->
                val workbookXml = zip.getInputStream(zip.getEntry("xl/workbook.xml")).bufferedReader().readText()
                assertTrue(workbookXml.contains("""name="Summary""""))
                assertTrue(workbookXml.contains("""name="Partners""""))
                assertTrue(workbookXml.contains("""name="Customers &amp; Loans""""))
                assertTrue(workbookXml.contains("""name="Payment History""""))
                assertTrue(workbookXml.contains("""name="Due &amp; Overdue""""))
                assertTrue(workbookXml.contains("""name="Partner-wise Customer Count""""))

                val partnersXml = zip.getInputStream(zip.getEntry("xl/worksheets/sheet2.xml")).bufferedReader().readText()
                assertTrue(partnersXml.contains("Partner 01 ZeroCust"))
                assertTrue(partnersXml.contains("SUM(H2:H41)"))
                assertTrue(partnersXml.contains("""<pane ySplit="1""""))
                assertTrue(partnersXml.contains("""<autoFilter"""))

                val loansXml = zip.getInputStream(zip.getEntry("xl/worksheets/sheet3.xml")).bufferedReader().readText()
                assertTrue(loansXml.contains("Overdue"))
                assertTrue(loansXml.contains("Closed"))
                assertTrue(loansXml.contains("Pending"))
                assertTrue(loansXml.contains("MAX(0,N2-O2)"))

                val dueXml = zip.getInputStream(zip.getEntry("xl/worksheets/sheet5.xml")).bufferedReader().readText()
                assertFalse(dueXml.contains("p-02-l5")) // closed loan excluded
            }

            val csvOut = ByteArrayOutputStream()
            ExcelGenerator.writeLoansCsv(data, csvOut)
            val csvText = csvOut.toString(Charsets.UTF_8.name())
            assertTrue(csvText.startsWith("S.No,Partner ID,Partner Name,"))
            assertTrue(csvText.contains("Partner 40"))
        } finally {
            tempFile.delete()
        }
    }
}
