package com.example.vault.domain

import com.example.vault.data.local.DueOverdueExportRow
import com.example.vault.data.local.LoanExportRow
import com.example.vault.data.local.PartnerExportRow
import com.example.vault.data.local.PaymentExportRow
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ExportReportData(
    val generatedAtDisplay: String,
    val todayIso: String,
    val partners: List<PartnerExportRow>,
    val loans: List<LoanExportRow>,
    val payments: List<PaymentExportRow>,
    val dueOverdue: List<DueOverdueExportRow>
)

object ExcelGenerator {

    // Style indices in xl/styles.xml
    private const val STYLE_DEFAULT = 0
    private const val STYLE_HEADER = 1
    private const val STYLE_CURRENCY = 2
    private const val STYLE_PERCENT = 3
    private const val STYLE_TOTAL_TEXT = 4
    private const val STYLE_TOTAL_CURRENCY = 5
    private const val STYLE_OVERDUE_TEXT = 6
    private const val STYLE_OVERDUE_CURRENCY = 7
    private const val STYLE_PAID_TEXT = 8
    private const val STYLE_PAID_CURRENCY = 9
    private const val STYLE_PENDING_TEXT = 10
    private const val STYLE_PENDING_CURRENCY = 11
    private const val STYLE_BOLD_TEXT = 12
    private const val STYLE_TOTAL_INT = 13

    private data class CellSpec(
        val value: Any?,
        val style: Int = STYLE_DEFAULT,
        val formula: String? = null
    )

    private class SheetBuilder(
        val name: String,
        private val colCount: Int
    ) {
        val rows = mutableListOf<List<CellSpec>>()
        val maxWidths = IntArray(colCount) { 10 }

        fun addRow(cells: List<CellSpec>) {
            rows.add(cells)
            cells.forEachIndexed { idx, cell ->
                if (idx < colCount) {
                    val len = when (val v = cell.value) {
                        null -> 0
                        is Number -> String.format(Locale.US, "%.2f", v.toDouble()).length + 4
                        else -> v.toString().length + 3
                    }
                    if (len > maxWidths[idx]) {
                        maxWidths[idx] = len.coerceAtMost(42)
                    }
                }
            }
        }
    }

    fun writeXlsx(
        data: ExportReportData,
        output: OutputStream,
        onProgress: (Float) -> Unit = {}
    ) {
        onProgress(0.05f)
        val sheets = listOf(
            buildSummarySheet(data),
            buildPartnersSheet(data),
            buildCustomersLoansSheet(data),
            buildPaymentHistorySheet(data),
            buildDueOverdueSheet(data),
            buildPartnerCountSheet(data)
        )
        onProgress(0.45f)

        ZipOutputStream(output).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", buildContentTypesXml(sheets.size))
            writeZipEntry(zip, "_rels/.rels", buildRootRelsXml())
            writeZipEntry(zip, "xl/workbook.xml", buildWorkbookXml(sheets))
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", buildWorkbookRelsXml(sheets.size))
            writeZipEntry(zip, "xl/styles.xml", buildStylesXml())

            sheets.forEachIndexed { index, sheet ->
                writeZipEntry(zip, "xl/worksheets/sheet${index + 1}.xml", buildWorksheetXml(sheet))
                onProgress(0.45f + 0.50f * ((index + 1).toFloat() / sheets.size))
            }
        }
        onProgress(1f)
    }

    fun writeLoansCsv(
        data: ExportReportData,
        output: OutputStream
    ) {
        val sheet = buildCustomersLoansSheet(data)
        val writer = output.bufferedWriter(Charsets.UTF_8)
        sheet.rows.forEach { row ->
            val line = row.joinToString(",") { cell ->
                val raw = when (val v = cell.value) {
                    null -> ""
                    is Double -> String.format(Locale.US, "%.2f", v)
                    else -> v.toString()
                }
                csvEscape(raw)
            }
            writer.write(line)
            writer.newLine()
        }
        writer.flush()
    }

    private fun csvEscape(value: String): String {
        return if (value.contains(',') || value.contains('"') || value.contains('\n')) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
    }

    private fun buildSummarySheet(data: ExportReportData): SheetBuilder {
        val sheet = SheetBuilder("Summary", 2)
        sheet.addRow(listOf(CellSpec("Metric", STYLE_HEADER), CellSpec("Value", STYLE_HEADER)))

        val totalPartners = data.partners.size
        val totalCustomers = data.partners.sumOf { it.totalCustomers }
        val activeLoans = data.loans.count { it.loanStatus == "ACTIVE" }
        val closedLoans = data.loans.count { it.loanStatus == "CLOSED" }
        val totalGivenRupees = paiseToRupees(data.loans.sumOf { it.principalPaise })
        val totalInterestExpectedRupees = paiseToRupees(data.loans.sumOf { it.totalInterestExpectedPaise })
        val totalInterestPaidRupees = paiseToRupees(data.loans.sumOf { it.totalInterestPaidPaise })
        val totalInterestPendingRupees = (totalInterestExpectedRupees - totalInterestPaidRupees).coerceAtLeast(0.0)
        val totalPrincipalPaidRupees = paiseToRupees(data.loans.sumOf { it.totalPrincipalPaidPaise })
        val totalPrincipalOutstandingRupees = (totalGivenRupees - totalPrincipalPaidRupees).coerceAtLeast(0.0)
        val overdueCustomerCount = data.partners.sumOf { it.overdueCustomersCount }
        val totalOverdueRupees = paiseToRupees(data.dueOverdue.filter { daysBetween(it.dueDate, data.todayIso) > 0 }.sumOf { it.amountDuePaise })
        val collectionFraction = if (totalInterestExpectedRupees > 0.0) totalInterestPaidRupees / totalInterestExpectedRupees else 0.0

        sheet.addRow(listOf(CellSpec("Report Generated", STYLE_BOLD_TEXT), CellSpec(data.generatedAtDisplay)))
        sheet.addRow(listOf(CellSpec("Total Partners", STYLE_BOLD_TEXT), CellSpec(totalPartners)))
        sheet.addRow(listOf(CellSpec("Total Customers", STYLE_BOLD_TEXT), CellSpec(totalCustomers)))
        sheet.addRow(listOf(CellSpec("Total Active Loans", STYLE_BOLD_TEXT), CellSpec(activeLoans)))
        sheet.addRow(listOf(CellSpec("Total Closed Loans", STYLE_BOLD_TEXT), CellSpec(closedLoans)))
        sheet.addRow(listOf(CellSpec("Total Loan Amount Given", STYLE_BOLD_TEXT), CellSpec(totalGivenRupees, STYLE_CURRENCY)))
        sheet.addRow(listOf(CellSpec("Total Interest Expected", STYLE_BOLD_TEXT), CellSpec(totalInterestExpectedRupees, STYLE_CURRENCY)))
        sheet.addRow(listOf(CellSpec("Total Interest Paid", STYLE_BOLD_TEXT), CellSpec(totalInterestPaidRupees, STYLE_CURRENCY)))
        sheet.addRow(listOf(CellSpec("Total Interest Pending", STYLE_BOLD_TEXT), CellSpec(totalInterestPendingRupees, STYLE_CURRENCY)))
        sheet.addRow(listOf(CellSpec("Total Principal Collected", STYLE_BOLD_TEXT), CellSpec(totalPrincipalPaidRupees, STYLE_CURRENCY)))
        sheet.addRow(listOf(CellSpec("Total Principal Outstanding", STYLE_BOLD_TEXT), CellSpec(totalPrincipalOutstandingRupees, STYLE_CURRENCY)))
        sheet.addRow(listOf(CellSpec("Overdue Customers Count", STYLE_BOLD_TEXT), CellSpec(overdueCustomerCount)))
        sheet.addRow(listOf(CellSpec("Total Overdue Amount", STYLE_BOLD_TEXT), CellSpec(totalOverdueRupees, STYLE_OVERDUE_CURRENCY)))
        sheet.addRow(listOf(CellSpec("Collection Percentage", STYLE_BOLD_TEXT), CellSpec(collectionFraction, STYLE_PERCENT)))
        return sheet
    }

    private fun buildPartnersSheet(data: ExportReportData): SheetBuilder {
        val headers = listOf(
            "S.No", "Partner ID", "Partner Name", "Phone", "Total Customers Handled",
            "Active Loans", "Closed Loans", "Total Loan Amount Given", "Total Principal Outstanding",
            "Total Interest Expected", "Total Interest Paid", "Total Interest Pending",
            "Overdue Customers Count", "Overdue Amount", "Collection %"
        )
        val sheet = SheetBuilder("Partners", headers.size)
        sheet.addRow(headers.map { CellSpec(it, STYLE_HEADER) })

        data.partners.forEachIndexed { idx, p ->
            val r = idx + 2
            val loanGiven = paiseToRupees(p.totalLoanGivenPaise)
            val principalOut = (loanGiven - paiseToRupees(p.totalPrincipalPaidPaise)).coerceAtLeast(0.0)
            val intExpected = paiseToRupees(p.totalInterestExpectedPaise)
            val intPaid = paiseToRupees(p.totalInterestPaidPaise)
            val intPending = (intExpected - intPaid).coerceAtLeast(0.0)
            val overdueAmt = paiseToRupees(p.overdueAmountPaise)
            val collectionPct = if (intExpected > 0.0) intPaid / intExpected else 0.0

            sheet.addRow(
                listOf(
                    CellSpec(idx + 1),
                    CellSpec(p.partnerId),
                    CellSpec(p.partnerName),
                    CellSpec(p.phone),
                    CellSpec(p.totalCustomers),
                    CellSpec(p.activeLoans),
                    CellSpec(p.closedLoans),
                    CellSpec(loanGiven, STYLE_CURRENCY),
                    CellSpec(principalOut, STYLE_CURRENCY),
                    CellSpec(intExpected, STYLE_CURRENCY),
                    CellSpec(intPaid, STYLE_CURRENCY),
                    CellSpec(intPending, STYLE_CURRENCY, formula = "MAX(0,J$r-K$r)"),
                    CellSpec(p.overdueCustomersCount),
                    CellSpec(overdueAmt, STYLE_CURRENCY),
                    CellSpec(collectionPct, STYLE_PERCENT, formula = "IF(J$r>0,K$r/J$r,0)")
                )
            )
        }

        if (data.partners.isNotEmpty()) {
            val endRow = data.partners.size + 1
            val sumGiven = paiseToRupees(data.partners.sumOf { it.totalLoanGivenPaise })
            val sumPrincipalOut = data.partners.sumOf {
                (paiseToRupees(it.totalLoanGivenPaise) - paiseToRupees(it.totalPrincipalPaidPaise)).coerceAtLeast(0.0)
            }
            val sumIntExp = paiseToRupees(data.partners.sumOf { it.totalInterestExpectedPaise })
            val sumIntPaid = paiseToRupees(data.partners.sumOf { it.totalInterestPaidPaise })
            val sumIntPend = (sumIntExp - sumIntPaid).coerceAtLeast(0.0)
            val sumOverdueAmt = paiseToRupees(data.partners.sumOf { it.overdueAmountPaise })
            val totalCollection = if (sumIntExp > 0.0) sumIntPaid / sumIntExp else 0.0

            sheet.addRow(
                listOf(
                    CellSpec("TOTAL", STYLE_TOTAL_TEXT),
                    CellSpec("", STYLE_TOTAL_TEXT),
                    CellSpec("", STYLE_TOTAL_TEXT),
                    CellSpec("", STYLE_TOTAL_TEXT),
                    CellSpec(data.partners.sumOf { it.totalCustomers }, STYLE_TOTAL_INT, formula = "SUM(E2:E$endRow)"),
                    CellSpec(data.partners.sumOf { it.activeLoans }, STYLE_TOTAL_INT, formula = "SUM(F2:F$endRow)"),
                    CellSpec(data.partners.sumOf { it.closedLoans }, STYLE_TOTAL_INT, formula = "SUM(G2:G$endRow)"),
                    CellSpec(sumGiven, STYLE_TOTAL_CURRENCY, formula = "SUM(H2:H$endRow)"),
                    CellSpec(sumPrincipalOut, STYLE_TOTAL_CURRENCY, formula = "SUM(I2:I$endRow)"),
                    CellSpec(sumIntExp, STYLE_TOTAL_CURRENCY, formula = "SUM(J2:J$endRow)"),
                    CellSpec(sumIntPaid, STYLE_TOTAL_CURRENCY, formula = "SUM(K2:K$endRow)"),
                    CellSpec(sumIntPend, STYLE_TOTAL_CURRENCY, formula = "SUM(L2:L$endRow)"),
                    CellSpec(data.partners.sumOf { it.overdueCustomersCount }, STYLE_TOTAL_INT, formula = "SUM(M2:M$endRow)"),
                    CellSpec(sumOverdueAmt, STYLE_TOTAL_CURRENCY, formula = "SUM(N2:N$endRow)"),
                    CellSpec(totalCollection, STYLE_PERCENT, formula = "IF(J${endRow + 1}>0,K${endRow + 1}/J${endRow + 1},0)")
                )
            )
        }
        return sheet
    }

    private fun buildCustomersLoansSheet(data: ExportReportData): SheetBuilder {
        val headers = listOf(
            "S.No", "Partner ID", "Partner Name", "Customer ID", "Customer Name",
            "Customer Phone", "Address", "Loan ID", "Loan Amount (Principal)", "Interest Rate (%)",
            "Interest Type", "Loan Start Date", "Tenure / Loan End Date", "Total Interest Expected",
            "Total Interest Paid", "Interest Pending", "Principal Paid", "Principal Outstanding",
            "Next Due Date", "Days Overdue", "Payment Status", "Last Payment Date"
        )
        val sheet = SheetBuilder("Customers & Loans", headers.size)
        sheet.addRow(headers.map { CellSpec(it, STYLE_HEADER) })

        var sumPrincipal = 0.0
        var sumIntExp = 0.0
        var sumIntPaid = 0.0
        var sumIntPend = 0.0
        var sumPrinPaid = 0.0
        var sumPrinOut = 0.0

        data.loans.forEachIndexed { idx, l ->
            val r = idx + 2
            val principal = paiseToRupees(l.principalPaise)
            val intExp = paiseToRupees(l.totalInterestExpectedPaise)
            val intPaid = paiseToRupees(l.totalInterestPaidPaise)
            val intPend = (intExp - intPaid).coerceAtLeast(0.0)
            val prinPaid = paiseToRupees(l.totalPrincipalPaidPaise)
            val prinOut = (principal - prinPaid).coerceAtLeast(0.0)

            sumPrincipal += principal
            sumIntExp += intExp
            sumIntPaid += intPaid
            sumIntPend += intPend
            sumPrinPaid += prinPaid
            sumPrinOut += prinOut

            val daysOverdue = if (l.loanStatus != "CLOSED" && l.overdueDueDate != null) {
                daysBetween(l.overdueDueDate, data.todayIso).coerceAtLeast(0)
            } else 0

            val paymentStatus = when {
                l.loanStatus == "CLOSED" -> "Closed"
                l.overdueInstallmentCount > 0 || daysOverdue > 0 -> "Overdue"
                l.unpaidInstallmentCount == 0 -> "Paid on time"
                l.partialInstallmentCount > 0 || intPaid > 0.0 -> "Partially paid"
                else -> "Pending"
            }

            val textStyle = when (paymentStatus) {
                "Overdue" -> STYLE_OVERDUE_TEXT
                "Closed", "Paid on time" -> STYLE_PAID_TEXT
                else -> STYLE_PENDING_TEXT
            }
            val currencyStyle = when (paymentStatus) {
                "Overdue" -> STYLE_OVERDUE_CURRENCY
                "Closed", "Paid on time" -> STYLE_PAID_CURRENCY
                else -> STYLE_PENDING_CURRENCY
            }

            val interestTypeLabel = when (l.repaymentType) {
                "EMI" -> "EMI"
                else -> "Monthly Interest"
            }
            val endDateFormatted = formatIsoToDisplay(addMonthsIso(l.startDate, l.tenureMonths))
            val tenureDisplay = "${l.tenureMonths}m ($endDateFormatted)"

            sheet.addRow(
                listOf(
                    CellSpec(idx + 1, textStyle),
                    CellSpec(l.partnerId, textStyle),
                    CellSpec(l.partnerName, textStyle),
                    CellSpec(l.customerId, textStyle),
                    CellSpec(l.customerName, textStyle),
                    CellSpec(l.customerPhone, textStyle),
                    CellSpec(l.customerAddress, textStyle),
                    CellSpec(l.loanId, textStyle),
                    CellSpec(principal, currencyStyle),
                    CellSpec(l.ratePercentMonthly, textStyle),
                    CellSpec(interestTypeLabel, textStyle),
                    CellSpec(formatIsoToDisplay(l.startDate), textStyle),
                    CellSpec(tenureDisplay, textStyle),
                    CellSpec(intExp, currencyStyle),
                    CellSpec(intPaid, currencyStyle),
                    CellSpec(intPend, currencyStyle, formula = "MAX(0,N$r-O$r)"),
                    CellSpec(prinPaid, currencyStyle),
                    CellSpec(prinOut, currencyStyle, formula = "MAX(0,I$r-Q$r)"),
                    CellSpec(l.nextDueDate?.let(::formatIsoToDisplay) ?: "-", textStyle),
                    CellSpec(daysOverdue, textStyle),
                    CellSpec(paymentStatus, textStyle),
                    CellSpec(l.lastPaymentDate?.let(::formatIsoToDisplay) ?: "-", textStyle)
                )
            )
        }

        if (data.loans.isNotEmpty()) {
            val endRow = data.loans.size + 1
            sheet.addRow(
                listOf(
                    CellSpec("TOTAL", STYLE_TOTAL_TEXT),
                    CellSpec("", STYLE_TOTAL_TEXT),
                    CellSpec("", STYLE_TOTAL_TEXT),
                    CellSpec("", STYLE_TOTAL_TEXT),
                    CellSpec("", STYLE_TOTAL_TEXT),
                    CellSpec("", STYLE_TOTAL_TEXT),
                    CellSpec("", STYLE_TOTAL_TEXT),
                    CellSpec("", STYLE_TOTAL_TEXT),
                    CellSpec(sumPrincipal, STYLE_TOTAL_CURRENCY, formula = "SUM(I2:I$endRow)"),
                    CellSpec("", STYLE_TOTAL_TEXT),
                    CellSpec("", STYLE_TOTAL_TEXT),
                    CellSpec("", STYLE_TOTAL_TEXT),
                    CellSpec("", STYLE_TOTAL_TEXT),
                    CellSpec(sumIntExp, STYLE_TOTAL_CURRENCY, formula = "SUM(N2:N$endRow)"),
                    CellSpec(sumIntPaid, STYLE_TOTAL_CURRENCY, formula = "SUM(O2:O$endRow)"),
                    CellSpec(sumIntPend, STYLE_TOTAL_CURRENCY, formula = "SUM(P2:P$endRow)"),
                    CellSpec(sumPrinPaid, STYLE_TOTAL_CURRENCY, formula = "SUM(Q2:Q$endRow)"),
                    CellSpec(sumPrinOut, STYLE_TOTAL_CURRENCY, formula = "SUM(R2:R$endRow)"),
                    CellSpec("", STYLE_TOTAL_TEXT),
                    CellSpec("", STYLE_TOTAL_TEXT),
                    CellSpec("", STYLE_TOTAL_TEXT),
                    CellSpec("", STYLE_TOTAL_TEXT)
                )
            )
        }
        return sheet
    }

    private fun buildPaymentHistorySheet(data: ExportReportData): SheetBuilder {
        val headers = listOf(
            "Payment ID", "Date", "Partner Name", "Customer Name",
            "Loan ID", "Amount Paid", "Payment Type", "Payment Mode", "Notes"
        )
        val sheet = SheetBuilder("Payment History", headers.size)
        sheet.addRow(headers.map { CellSpec(it, STYLE_HEADER) })

        data.payments.forEach { pay ->
            val paymentType = when {
                pay.principalDuePaise > 0L && pay.interestDuePaise > 0L -> "Interest + Principal"
                pay.principalDuePaise > 0L -> "Principal"
                else -> "Interest"
            }
            val modeLabel = when (pay.mode.uppercase(Locale.US)) {
                "UPI" -> "UPI"
                "BANK" -> "Bank"
                else -> "Cash"
            }
            sheet.addRow(
                listOf(
                    CellSpec(pay.paymentId),
                    CellSpec(formatIsoToDisplay(pay.paidOn)),
                    CellSpec(pay.partnerName),
                    CellSpec(pay.customerName),
                    CellSpec(pay.loanId),
                    CellSpec(paiseToRupees(pay.amountPaise), STYLE_PAID_CURRENCY),
                    CellSpec(paymentType),
                    CellSpec(modeLabel),
                    CellSpec(pay.note)
                )
            )
        }
        return sheet
    }

    private fun buildDueOverdueSheet(data: ExportReportData): SheetBuilder {
        val headers = listOf(
            "Partner Name", "Customer Name", "Phone", "Loan ID",
            "Due Date", "Amount Due", "Days Overdue", "Last Payment Date"
        )
        val sheet = SheetBuilder("Due & Overdue", headers.size)
        sheet.addRow(headers.map { CellSpec(it, STYLE_HEADER) })

        val sorted = data.dueOverdue
            .map { row -> row to daysBetween(row.dueDate, data.todayIso).coerceAtLeast(0) }
            .sortedByDescending { it.second }

        sorted.forEach { (row, daysOverdue) ->
            val isOverdue = daysOverdue > 0
            val textStyle = if (isOverdue) STYLE_OVERDUE_TEXT else STYLE_PENDING_TEXT
            val currencyStyle = if (isOverdue) STYLE_OVERDUE_CURRENCY else STYLE_PENDING_CURRENCY
            sheet.addRow(
                listOf(
                    CellSpec(row.partnerName, textStyle),
                    CellSpec(row.customerName, textStyle),
                    CellSpec(row.phone, textStyle),
                    CellSpec(row.loanId, textStyle),
                    CellSpec(formatIsoToDisplay(row.dueDate), textStyle),
                    CellSpec(paiseToRupees(row.amountDuePaise), currencyStyle),
                    CellSpec(daysOverdue, textStyle),
                    CellSpec(row.lastPaymentDate?.let(::formatIsoToDisplay) ?: "-", textStyle)
                )
            )
        }
        return sheet
    }

    private fun buildPartnerCountSheet(data: ExportReportData): SheetBuilder {
        val headers = listOf("Partner Name", "Number of Customers", "Total Loan Given", "Interest Pending")
        val sheet = SheetBuilder("Partner-wise Customer Count", headers.size)
        sheet.addRow(headers.map { CellSpec(it, STYLE_HEADER) })

        var sumCust = 0
        var sumGiven = 0.0
        var sumIntPend = 0.0

        data.partners.forEach { p ->
            val given = paiseToRupees(p.totalLoanGivenPaise)
            val intPend = (paiseToRupees(p.totalInterestExpectedPaise) - paiseToRupees(p.totalInterestPaidPaise)).coerceAtLeast(0.0)
            sumCust += p.totalCustomers
            sumGiven += given
            sumIntPend += intPend
            sheet.addRow(
                listOf(
                    CellSpec(p.partnerName),
                    CellSpec(p.totalCustomers),
                    CellSpec(given, STYLE_CURRENCY),
                    CellSpec(intPend, STYLE_CURRENCY)
                )
            )
        }

        if (data.partners.isNotEmpty()) {
            val endRow = data.partners.size + 1
            sheet.addRow(
                listOf(
                    CellSpec("TOTAL", STYLE_TOTAL_TEXT),
                    CellSpec(sumCust, STYLE_TOTAL_INT, formula = "SUM(B2:B$endRow)"),
                    CellSpec(sumGiven, STYLE_TOTAL_CURRENCY, formula = "SUM(C2:C$endRow)"),
                    CellSpec(sumIntPend, STYLE_TOTAL_CURRENCY, formula = "SUM(D2:D$endRow)")
                )
            )
        }
        return sheet
    }

    private fun paiseToRupees(paise: Long): Double = paise.toDouble() / 100.0

    fun formatIsoToDisplay(isoDate: String): String {
        val parts = isoDate.trim().split("-")
        return if (parts.size == 3 && parts[0].length == 4) {
            "${parts[2]}-${parts[1]}-${parts[0]}"
        } else {
            isoDate
        }
    }

    private fun addMonthsIso(isoDate: String, months: Int): String {
        return runCatching {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val date = sdf.parse(isoDate.trim()) ?: return isoDate
            val cal = Calendar.getInstance().apply {
                time = date
                add(Calendar.MONTH, months)
            }
            sdf.format(cal.time)
        }.getOrDefault(isoDate)
    }

    fun daysBetween(fromIso: String, toIso: String): Int {
        return runCatching {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val d1: Date = sdf.parse(fromIso.trim()) ?: return 0
            val d2: Date = sdf.parse(toIso.trim()) ?: return 0
            TimeUnit.MILLISECONDS.toDays(d2.time - d1.time).toInt()
        }.getOrDefault(0)
    }

    private fun writeZipEntry(zip: ZipOutputStream, path: String, content: String) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun buildContentTypesXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..sheetCount) {
            append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("""</Types>""")
    }

    private fun buildRootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun buildWorkbookXml(sheets: List<SheetBuilder>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        append("""<sheets>""")
        sheets.forEachIndexed { idx, s ->
            append("""<sheet name="${xmlEscape(s.name)}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>""")
        }
        append("""</sheets></workbook>""")
    }

    private fun buildWorkbookRelsXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..sheetCount) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("""</Relationships>""")
    }

    private fun buildStylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <numFmts count="2">
    <numFmt numFmtId="164" formatCode="&quot;₹&quot;#,##0.00"/>
    <numFmt numFmtId="165" formatCode="0.00%"/>
  </numFmts>
  <fonts count="3">
    <font><sz val="11"/><color rgb="FF141414"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF141414"/><name val="Calibri"/></font>
  </fonts>
  <fills count="7">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF141414"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFECEAE4"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFDE8E8"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFE6F4EA"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFEF7E0"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border>
      <left style="thin"><color rgb="FFD8D4CC"/></left>
      <right style="thin"><color rgb="FFD8D4CC"/></right>
      <top style="thin"><color rgb="FFD8D4CC"/></top>
      <bottom style="thin"><color rgb="FFD8D4CC"/></bottom>
      <diagonal/>
    </border>
  </borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="14">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" applyBorder="1"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="1" applyFont="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="164" fontId="0" fillId="0" borderId="1" applyNumberFormat="1" applyBorder="1"/>
    <xf numFmtId="165" fontId="0" fillId="0" borderId="1" applyNumberFormat="1" applyBorder="1"/>
    <xf numFmtId="0" fontId="2" fillId="3" borderId="1" applyFont="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="164" fontId="2" fillId="3" borderId="1" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="0" fontId="0" fillId="4" borderId="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="164" fontId="0" fillId="4" borderId="1" applyNumberFormat="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="0" fontId="0" fillId="5" borderId="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="164" fontId="0" fillId="5" borderId="1" applyNumberFormat="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="0" fontId="0" fillId="6" borderId="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="164" fontId="0" fillId="6" borderId="1" applyNumberFormat="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="0" fontId="2" fillId="0" borderId="1" applyFont="1" applyBorder="1"/>
    <xf numFmtId="0" fontId="2" fillId="3" borderId="1" applyFont="1" applyFill="1" applyBorder="1"/>
  </cellXfs>
</styleSheet>"""

    private fun buildWorksheetXml(sheet: SheetBuilder): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        append("""<cols>""")
        sheet.maxWidths.forEachIndexed { idx, w ->
            val colNum = idx + 1
            append("""<col min="$colNum" max="$colNum" width="$w" customWidth="1"/>""")
        }
        append("""</cols>""")
        append("""<sheetData>""")
        sheet.rows.forEachIndexed { rIdx, row ->
            val rowNum = rIdx + 1
            append("""<row r="$rowNum">""")
            row.forEachIndexed { cIdx, cell ->
                val ref = "${colLetter(cIdx)}$rowNum"
                val v = cell.value
                if (cell.formula != null) {
                    val numVal = (v as? Number)?.toDouble() ?: 0.0
                    append("""<c r="$ref" s="${cell.style}"><f>${xmlEscape(cell.formula)}</f><v>$numVal</v></c>""")
                } else if (v is Number) {
                    append("""<c r="$ref" s="${cell.style}"><v>$v</v></c>""")
                } else {
                    val text = xmlEscape(v?.toString().orEmpty())
                    append("""<c r="$ref" t="inlineStr" s="${cell.style}"><is><t>$text</t></is></c>""")
                }
            }
            append("""</row>""")
        }
        append("""</sheetData>""")
        if (sheet.rows.isNotEmpty()) {
            val lastCol = colLetter(sheet.maxWidths.size - 1)
            append("""<autoFilter ref="A1:$lastCol${sheet.rows.size}"/>""")
        }
        append("""</worksheet>""")
    }

    private fun colLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return sb.reverse().toString()
    }

    private fun xmlEscape(text: String): String = buildString(text.length) {
        for (ch in text) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> if (ch >= ' ' || ch == '\t' || ch == '\n' || ch == '\r') append(ch)
            }
        }
    }
}
