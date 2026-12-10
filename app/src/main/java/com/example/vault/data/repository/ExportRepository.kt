package com.example.vault.data.repository

import android.content.Context
import com.example.vault.data.local.ExportDao
import com.example.vault.data.local.PartnerOptionRow
import com.example.vault.data.local.VaultDatabase
import com.example.vault.domain.ExcelGenerator
import com.example.vault.domain.ExportReportData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ExportStatusFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    CLOSED("Closed"),
    OVERDUE("Overdue")
}

enum class ExportFormat(val label: String, val extension: String, val mimeType: String) {
    XLSX("Excel (.xlsx)", "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
    CSV("Loans CSV (.csv)", "csv", "text/csv")
}

data class ExportFilter(
    val partnerId: String? = null,
    val status: ExportStatusFilter = ExportStatusFilter.ALL,
    val startDateIso: String? = null,
    val endDateIso: String? = null
)

class ExportRepository(private val exportDao: ExportDao) {

    suspend fun getPartnerOptions(): List<PartnerOptionRow> = withContext(Dispatchers.IO) {
        exportDao.getPartnerOptions()
    }

    suspend fun loadReportData(filter: ExportFilter): ExportReportData = withContext(Dispatchers.IO) {
        val now = Date()
        val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now)
        val generatedDisplay = SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.US).format(now)

        val dbStatusFilter = when (filter.status) {
            ExportStatusFilter.ALL -> null
            ExportStatusFilter.ACTIVE -> "ACTIVE"
            ExportStatusFilter.CLOSED -> "CLOSED"
            ExportStatusFilter.OVERDUE -> "ACTIVE"
        }
        val start = filter.startDateIso?.trim()?.takeIf { it.isNotBlank() }
        val end = filter.endDateIso?.trim()?.takeIf { it.isNotBlank() }

        val partners = exportDao.getPartnerSummaries(
            partnerId = filter.partnerId,
            statusFilter = dbStatusFilter,
            startDate = start,
            endDate = end,
            todayIso = todayIso
        )

        var loans = exportDao.getLoanExportRows(
            partnerId = filter.partnerId,
            statusFilter = dbStatusFilter,
            startDate = start,
            endDate = end,
            todayIso = todayIso
        )

        var dueOverdue = exportDao.getDueAndOverdueRows(
            partnerId = filter.partnerId,
            startDate = start,
            endDate = end
        )

        if (filter.status == ExportStatusFilter.OVERDUE) {
            loans = loans.filter {
                it.overdueInstallmentCount > 0 ||
                    (it.overdueDueDate != null && ExcelGenerator.daysBetween(it.overdueDueDate, todayIso) > 0)
            }
            val overdueLoanIds = loans.map { it.loanId }.toSet()
            dueOverdue = dueOverdue.filter {
                it.loanId in overdueLoanIds && ExcelGenerator.daysBetween(it.dueDate, todayIso) > 0
            }
        }

        val payments = exportDao.getPaymentExportRows(
            partnerId = filter.partnerId,
            statusFilter = dbStatusFilter,
            startDate = start,
            endDate = end
        ).let { list ->
            if (filter.status == ExportStatusFilter.OVERDUE) {
                val overdueLoanIds = loans.map { it.loanId }.toSet()
                list.filter { it.loanId in overdueLoanIds }
            } else {
                list
            }
        }

        ExportReportData(
            generatedAtDisplay = generatedDisplay,
            todayIso = todayIso,
            partners = partners,
            loans = loans,
            payments = payments,
            dueOverdue = dueOverdue
        )
    }

    companion object {
        @Volatile
        private var INSTANCE: ExportRepository? = null

        fun getInstance(context: Context): ExportRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ExportRepository(
                    VaultDatabase.getInstance(context).exportDao()
                ).also { INSTANCE = it }
            }
        }
    }
}
