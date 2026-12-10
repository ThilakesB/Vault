package com.example.vault.data

import com.example.vault.domain.InstallmentStatus
import com.example.vault.domain.LoanStatus
import com.example.vault.domain.PartnerTxType
import com.example.vault.domain.PaymentMode
import com.example.vault.domain.RepaymentType

data class Partner(
    val id: String,
    val name: String,
    val phone: String,
    val address: String = "",
    val joinedOn: String,
    val active: Boolean = true,
    val notes: String = "",
    val photoUri: String = ""
)

data class PartnerTransaction(
    val id: String,
    val partnerId: String,
    val type: PartnerTxType,
    val amountPaise: Long,
    val date: String,
    val note: String = ""
)

data class Customer(
    val id: String,
    val partnerId: String = "",
    val name: String,
    val phone: String,
    val address: String = "",
    val guarantorName: String = "",
    val guarantorPhone: String = "",
    val archived: Boolean = false,
    val photoUri: String = ""
)

data class LoanFunding(
    val partnerId: String,
    val amountPaise: Long
)

data class Loan(
    val id: String,
    val customerId: String,
    val principalPaise: Long,
    val ratePercentMonthly: Double,
    val tenureMonths: Int,
    val repaymentType: RepaymentType,
    val startDate: String,
    val status: LoanStatus = LoanStatus.ACTIVE,
    val funding: List<LoanFunding>,
    val guardianName: String = "",
    val guardianPhone: String = "",
    val guardianRelation: String = ""
)

data class Installment(
    val id: String,
    val loanId: String,
    val installmentNo: Int,
    val dueDate: String,
    val principalDuePaise: Long,
    val interestDuePaise: Long,
    val paidPaise: Long = 0L,
    val status: InstallmentStatus = InstallmentStatus.PENDING
) {
    val totalDuePaise: Long get() = principalDuePaise + interestDuePaise
    val remainingPaise: Long get() = (totalDuePaise - paidPaise).coerceAtLeast(0L)
}

data class Payment(
    val id: String,
    val installmentId: String,
    val paidOn: String,
    val amountPaise: Long,
    val mode: PaymentMode,
    val note: String = "",
    val reversed: Boolean = false
)

data class AuditLogEntry(
    val id: String,
    val userEmail: String,
    val entity: String,
    val entityId: String,
    val action: String,
    val oldValue: String?,
    val newValue: String?,
    val timestamp: String
)

data class PartnerSummary(
    val partner: Partner,
    val holdingPaise: Long,
    val sharePercent: Double,
    val lentOutPaise: Long,
    val availableBalancePaise: Long,
    val customerCount: Int,
    val interestEarnedPaise: Long,
    val overduePaise: Long
)

data class DashboardSummary(
    val totalPoolPaise: Long,
    val totalLentPaise: Long,
    val availableToLendPaise: Long,
    val utilizationPercent: Double,
    val interestEarnedPaise: Long,
    val interestExpectedPaise: Long,
    val overduePaise: Long,
    val activeLoansCount: Int,
    val closedLoansCount: Int,
    val overdueLoansCount: Int,
    val dueInstallments: List<Installment>
)
