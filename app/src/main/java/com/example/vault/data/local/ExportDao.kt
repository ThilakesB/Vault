package com.example.vault.data.local

import androidx.room.Dao
import androidx.room.Query

data class PartnerOptionRow(
    val id: String,
    val name: String
)

data class PartnerExportRow(
    val partnerId: String,
    val partnerName: String,
    val phone: String,
    val totalCustomers: Int,
    val activeLoans: Int,
    val closedLoans: Int,
    val totalLoanGivenPaise: Long,
    val totalInterestExpectedPaise: Long,
    val totalInterestPaidPaise: Long,
    val totalPrincipalPaidPaise: Long,
    val overdueCustomersCount: Int,
    val overdueAmountPaise: Long
)

data class LoanExportRow(
    val partnerId: String,
    val partnerName: String,
    val customerId: String,
    val customerName: String,
    val customerPhone: String,
    val customerAddress: String,
    val loanId: String,
    val principalPaise: Long,
    val ratePercentMonthly: Double,
    val tenureMonths: Int,
    val repaymentType: String,
    val startDate: String,
    val loanStatus: String,
    val totalInterestExpectedPaise: Long,
    val totalInterestPaidPaise: Long,
    val totalPrincipalPaidPaise: Long,
    val nextDueDate: String?,
    val overdueDueDate: String?,
    val lastPaymentDate: String?,
    val unpaidInstallmentCount: Int,
    val overdueInstallmentCount: Int,
    val partialInstallmentCount: Int
)

data class PaymentExportRow(
    val paymentId: String,
    val paidOn: String,
    val partnerId: String,
    val partnerName: String,
    val customerName: String,
    val loanId: String,
    val amountPaise: Long,
    val interestDuePaise: Long,
    val principalDuePaise: Long,
    val mode: String,
    val note: String
)

data class DueOverdueExportRow(
    val partnerId: String,
    val partnerName: String,
    val customerName: String,
    val phone: String,
    val loanId: String,
    val dueDate: String,
    val amountDuePaise: Long,
    val lastPaymentDate: String?
)

@Dao
interface ExportDao {

    @Query("SELECT id, name FROM partners ORDER BY name ASC")
    suspend fun getPartnerOptions(): List<PartnerOptionRow>

    @Query(
        """
        SELECT
            p.id AS partnerId,
            p.name AS partnerName,
            p.phone AS phone,
            COUNT(DISTINCT c.id) AS totalCustomers,
            COUNT(DISTINCT CASE WHEN l.status = 'ACTIVE' THEN l.id END) AS activeLoans,
            COUNT(DISTINCT CASE WHEN l.status = 'CLOSED' THEN l.id END) AS closedLoans,
            COALESCE((
                SELECT SUM(l2.principalPaise)
                FROM loans l2
                INNER JOIN customers c2 ON c2.id = l2.customerId
                WHERE c2.partnerId = p.id
                  AND (:statusFilter IS NULL OR l2.status = :statusFilter)
                  AND (:startDate IS NULL OR l2.startDate >= :startDate)
                  AND (:endDate IS NULL OR l2.startDate <= :endDate)
            ), 0) AS totalLoanGivenPaise,
            COALESCE((
                SELECT SUM(i2.interestDuePaise)
                FROM installments i2
                INNER JOIN loans l2 ON l2.id = i2.loanId
                INNER JOIN customers c2 ON c2.id = l2.customerId
                WHERE c2.partnerId = p.id
                  AND (:statusFilter IS NULL OR l2.status = :statusFilter)
                  AND (:startDate IS NULL OR l2.startDate >= :startDate)
                  AND (:endDate IS NULL OR l2.startDate <= :endDate)
            ), 0) AS totalInterestExpectedPaise,
            COALESCE((
                SELECT SUM(MIN(i2.interestDuePaise, i2.paidPaise))
                FROM installments i2
                INNER JOIN loans l2 ON l2.id = i2.loanId
                INNER JOIN customers c2 ON c2.id = l2.customerId
                WHERE c2.partnerId = p.id
                  AND (:statusFilter IS NULL OR l2.status = :statusFilter)
                  AND (:startDate IS NULL OR l2.startDate >= :startDate)
                  AND (:endDate IS NULL OR l2.startDate <= :endDate)
            ), 0) AS totalInterestPaidPaise,
            COALESCE((
                SELECT SUM(MAX(0, i2.paidPaise - i2.interestDuePaise))
                FROM installments i2
                INNER JOIN loans l2 ON l2.id = i2.loanId
                INNER JOIN customers c2 ON c2.id = l2.customerId
                WHERE c2.partnerId = p.id
                  AND (:statusFilter IS NULL OR l2.status = :statusFilter)
                  AND (:startDate IS NULL OR l2.startDate >= :startDate)
                  AND (:endDate IS NULL OR l2.startDate <= :endDate)
            ), 0) AS totalPrincipalPaidPaise,
            COUNT(DISTINCT CASE
                WHEN l.status != 'CLOSED'
                 AND i.paidPaise < (i.principalDuePaise + i.interestDuePaise)
                 AND (i.status = 'OVERDUE' OR i.dueDate < :todayIso)
                THEN c.id
            END) AS overdueCustomersCount,
            COALESCE((
                SELECT SUM(MAX(0, (i2.principalDuePaise + i2.interestDuePaise) - i2.paidPaise))
                FROM installments i2
                INNER JOIN loans l2 ON l2.id = i2.loanId
                INNER JOIN customers c2 ON c2.id = l2.customerId
                WHERE c2.partnerId = p.id
                  AND l2.status != 'CLOSED'
                  AND i2.paidPaise < (i2.principalDuePaise + i2.interestDuePaise)
                  AND (i2.status = 'OVERDUE' OR i2.dueDate < :todayIso)
                  AND (:statusFilter IS NULL OR l2.status = :statusFilter)
                  AND (:startDate IS NULL OR l2.startDate >= :startDate)
                  AND (:endDate IS NULL OR l2.startDate <= :endDate)
            ), 0) AS overdueAmountPaise
        FROM partners p
        LEFT JOIN customers c ON c.partnerId = p.id
        LEFT JOIN loans l ON l.customerId = c.id
            AND (:statusFilter IS NULL OR l.status = :statusFilter)
            AND (:startDate IS NULL OR l.startDate >= :startDate)
            AND (:endDate IS NULL OR l.startDate <= :endDate)
        LEFT JOIN installments i ON i.loanId = l.id
        WHERE (:partnerId IS NULL OR p.id = :partnerId)
        GROUP BY p.id
        ORDER BY p.name ASC
        """
    )
    suspend fun getPartnerSummaries(
        partnerId: String?,
        statusFilter: String?,
        startDate: String?,
        endDate: String?,
        todayIso: String
    ): List<PartnerExportRow>

    @Query(
        """
        SELECT
            COALESCE(p.id, '') AS partnerId,
            COALESCE(p.name, 'Unassigned') AS partnerName,
            c.id AS customerId,
            c.name AS customerName,
            c.phone AS customerPhone,
            c.address AS customerAddress,
            l.id AS loanId,
            l.principalPaise AS principalPaise,
            l.ratePercentMonthly AS ratePercentMonthly,
            l.tenureMonths AS tenureMonths,
            l.repaymentType AS repaymentType,
            l.startDate AS startDate,
            l.status AS loanStatus,
            COALESCE(SUM(i.interestDuePaise), 0) AS totalInterestExpectedPaise,
            COALESCE(SUM(MIN(i.interestDuePaise, i.paidPaise)), 0) AS totalInterestPaidPaise,
            COALESCE(SUM(MAX(0, i.paidPaise - i.interestDuePaise)), 0) AS totalPrincipalPaidPaise,
            MIN(CASE WHEN i.paidPaise < (i.principalDuePaise + i.interestDuePaise) THEN i.dueDate END) AS nextDueDate,
            MIN(CASE
                WHEN l.status != 'CLOSED'
                 AND i.paidPaise < (i.principalDuePaise + i.interestDuePaise)
                 AND (i.status = 'OVERDUE' OR i.dueDate < :todayIso)
                THEN i.dueDate
            END) AS overdueDueDate,
            (
                SELECT MAX(pay.paidOn)
                FROM payments pay
                INNER JOIN installments i3 ON i3.id = pay.installmentId
                WHERE i3.loanId = l.id AND pay.reversed = 0
            ) AS lastPaymentDate,
            SUM(CASE WHEN i.paidPaise < (i.principalDuePaise + i.interestDuePaise) THEN 1 ELSE 0 END) AS unpaidInstallmentCount,
            SUM(CASE
                WHEN l.status != 'CLOSED'
                 AND i.paidPaise < (i.principalDuePaise + i.interestDuePaise)
                 AND (i.status = 'OVERDUE' OR i.dueDate < :todayIso)
                THEN 1 ELSE 0
            END) AS overdueInstallmentCount,
            SUM(CASE WHEN i.paidPaise > 0 AND i.paidPaise < (i.principalDuePaise + i.interestDuePaise) THEN 1 ELSE 0 END) AS partialInstallmentCount
        FROM loans l
        INNER JOIN customers c ON c.id = l.customerId
        LEFT JOIN partners p ON p.id = c.partnerId
        LEFT JOIN installments i ON i.loanId = l.id
        WHERE (:partnerId IS NULL OR c.partnerId = :partnerId)
          AND (:statusFilter IS NULL OR l.status = :statusFilter)
          AND (:startDate IS NULL OR l.startDate >= :startDate)
          AND (:endDate IS NULL OR l.startDate <= :endDate)
        GROUP BY l.id
        ORDER BY partnerName ASC, c.name ASC, l.startDate DESC
        """
    )
    suspend fun getLoanExportRows(
        partnerId: String?,
        statusFilter: String?,
        startDate: String?,
        endDate: String?,
        todayIso: String
    ): List<LoanExportRow>

    @Query(
        """
        SELECT
            pay.id AS paymentId,
            pay.paidOn AS paidOn,
            COALESCE(p.id, '') AS partnerId,
            COALESCE(p.name, 'Unassigned') AS partnerName,
            c.name AS customerName,
            l.id AS loanId,
            pay.amountPaise AS amountPaise,
            i.interestDuePaise AS interestDuePaise,
            i.principalDuePaise AS principalDuePaise,
            pay.mode AS mode,
            pay.note AS note
        FROM payments pay
        INNER JOIN installments i ON i.id = pay.installmentId
        INNER JOIN loans l ON l.id = i.loanId
        INNER JOIN customers c ON c.id = l.customerId
        LEFT JOIN partners p ON p.id = c.partnerId
        WHERE pay.reversed = 0
          AND (:partnerId IS NULL OR c.partnerId = :partnerId)
          AND (:statusFilter IS NULL OR l.status = :statusFilter)
          AND (:startDate IS NULL OR pay.paidOn >= :startDate)
          AND (:endDate IS NULL OR pay.paidOn <= :endDate)
        ORDER BY pay.paidOn DESC, partnerName ASC, c.name ASC
        """
    )
    suspend fun getPaymentExportRows(
        partnerId: String?,
        statusFilter: String?,
        startDate: String?,
        endDate: String?
    ): List<PaymentExportRow>

    @Query(
        """
        SELECT
            COALESCE(p.id, '') AS partnerId,
            COALESCE(p.name, 'Unassigned') AS partnerName,
            c.name AS customerName,
            c.phone AS phone,
            l.id AS loanId,
            MIN(i.dueDate) AS dueDate,
            SUM(MAX(0, (i.principalDuePaise + i.interestDuePaise) - i.paidPaise)) AS amountDuePaise,
            (
                SELECT MAX(pay.paidOn)
                FROM payments pay
                INNER JOIN installments i3 ON i3.id = pay.installmentId
                WHERE i3.loanId = l.id AND pay.reversed = 0
            ) AS lastPaymentDate
        FROM installments i
        INNER JOIN loans l ON l.id = i.loanId
        INNER JOIN customers c ON c.id = l.customerId
        LEFT JOIN partners p ON p.id = c.partnerId
        WHERE l.status != 'CLOSED'
          AND i.paidPaise < (i.principalDuePaise + i.interestDuePaise)
          AND (:partnerId IS NULL OR c.partnerId = :partnerId)
          AND (:startDate IS NULL OR i.dueDate >= :startDate)
          AND (:endDate IS NULL OR i.dueDate <= :endDate)
        GROUP BY l.id
        ORDER BY dueDate ASC, partnerName ASC, c.name ASC
        """
    )
    suspend fun getDueAndOverdueRows(
        partnerId: String?,
        startDate: String?,
        endDate: String?
    ): List<DueOverdueExportRow>
}
