package com.example.vault.data

import com.example.vault.domain.FinanceCalculator
import com.example.vault.domain.InstallmentStatus
import com.example.vault.domain.LoanStatus
import com.example.vault.domain.MoneyFormatter
import com.example.vault.domain.PartnerTxType
import com.example.vault.domain.PaymentMode
import com.example.vault.domain.RepaymentType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * In-memory reactive repository for Phase 1 MVP & Pilot.
 * Mirrors the exact PostgreSQL schema and FastAPI business rules.
 */
object VaultRepository {

    private val _partners = MutableStateFlow(seedPartners())
    val partners: StateFlow<List<Partner>> = _partners.asStateFlow()

    private val _partnerTransactions = MutableStateFlow(seedPartnerTransactions())
    val partnerTransactions: StateFlow<List<PartnerTransaction>> = _partnerTransactions.asStateFlow()

    private val _customers = MutableStateFlow(seedCustomers())
    val customers: StateFlow<List<Customer>> = _customers.asStateFlow()

    private val _loans = MutableStateFlow(seedLoans())
    val loans: StateFlow<List<Loan>> = _loans.asStateFlow()

    private val _installments = MutableStateFlow(seedInstallments())
    val installments: StateFlow<List<Installment>> = _installments.asStateFlow()

    private val _payments = MutableStateFlow(seedPayments())
    val payments: StateFlow<List<Payment>> = _payments.asStateFlow()

    private val _auditLogs = MutableStateFlow<List<AuditLogEntry>>(emptyList())
    val auditLogs: StateFlow<List<AuditLogEntry>> = _auditLogs.asStateFlow()

    var currentUserEmail: String = "owner@vaultfinance.in"

    fun getDashboardSummary(): DashboardSummary {
        val partnerSummaries = getPartnerSummaries()
        val totalPool = partnerSummaries.sumOf { it.holdingPaise }
        val totalLent = partnerSummaries.sumOf { it.lentOutPaise }
        val available = (totalPool - totalLent).coerceAtLeast(0L)
        val utilization = if (totalPool > 0) (totalLent.toDouble() / totalPool.toDouble()) * 100.0 else 0.0

        val allInstallments = _installments.value
        val activeLoans = _loans.value.filter { it.status == LoanStatus.ACTIVE }
        val closedLoans = _loans.value.filter { it.status == LoanStatus.CLOSED }
        val overdueInstallments = allInstallments.filter { it.status == InstallmentStatus.OVERDUE }
        val overdueLoanIds = overdueInstallments.map { it.loanId }.toSet()

        val interestEarned = _payments.value.filter { !it.reversed }.sumOf { it.amountPaise }
        val interestExpected = allInstallments.filter { it.status == InstallmentStatus.PENDING || it.status == InstallmentStatus.PARTIAL }
            .sumOf { it.interestDuePaise }
        val overdueAmount = overdueInstallments.sumOf { it.remainingPaise }

        val dueList = allInstallments.filter {
            it.status == InstallmentStatus.OVERDUE || it.status == InstallmentStatus.PENDING || it.status == InstallmentStatus.PARTIAL
        }.take(10)

        return DashboardSummary(
            totalPoolPaise = totalPool,
            totalLentPaise = totalLent,
            availableToLendPaise = available,
            utilizationPercent = utilization,
            interestEarnedPaise = interestEarned,
            interestExpectedPaise = interestExpected,
            overduePaise = overdueAmount,
            activeLoansCount = activeLoans.size,
            closedLoansCount = closedLoans.size,
            overdueLoansCount = overdueLoanIds.size,
            dueInstallments = dueList
        )
    }

    fun getPartnerSummaries(): List<PartnerSummary> {
        val txs = _partnerTransactions.value
        val activeLoans = _loans.value.filter { it.status == LoanStatus.ACTIVE }
        val allInstallments = _installments.value

        val holdings = _partners.value.associate { partner ->
            val pTxs = txs.filter { it.partnerId == partner.id }
            val contrib = pTxs.filter { it.type == PartnerTxType.CONTRIBUTION }.sumOf { it.amountPaise }
            val withdraw = pTxs.filter { it.type == PartnerTxType.WITHDRAWAL }.sumOf { it.amountPaise }
            partner.id to (contrib - withdraw)
        }
        val totalPool = holdings.values.sum().coerceAtLeast(1L)

        return _partners.value.map { partner ->
            val holding = holdings[partner.id] ?: 0L
            val partnerLoans = activeLoans.filter { loan -> loan.funding.any { it.partnerId == partner.id } }
            val lentOut = partnerLoans.sumOf { loan ->
                loan.funding.filter { it.partnerId == partner.id }.sumOf { it.amountPaise }
            }
            val available = (holding - lentOut).coerceAtLeast(0L)
            val customerCount = partnerLoans.map { it.customerId }.distinct().size
            val overdue = allInstallments.filter { inst ->
                inst.status == InstallmentStatus.OVERDUE && partnerLoans.any { it.id == inst.loanId }
            }.sumOf { it.remainingPaise }

            PartnerSummary(
                partner = partner,
                holdingPaise = holding,
                sharePercent = FinanceCalculator.sharePercent(holding, totalPool),
                lentOutPaise = lentOut,
                availableBalancePaise = available,
                customerCount = customerCount,
                interestEarnedPaise = 0L,
                overduePaise = overdue
            )
        }
    }

    fun addPartner(name: String, phone: String, address: String, initialContributionPaise: Long) {
        val id = "p-${UUID.randomUUID().toString().take(8)}"
        val partner = Partner(id = id, name = name, phone = phone, address = address, joinedOn = "2026-12-09")
        _partners.value = _partners.value + partner
        logAudit("partner", id, "create", null, "name=$name")

        if (initialContributionPaise > 0L) {
            recordPartnerTransaction(id, PartnerTxType.CONTRIBUTION, initialContributionPaise, "2026-12-09", "Initial contribution")
        }
    }

    fun recordPartnerTransaction(
        partnerId: String,
        type: PartnerTxType,
        amountPaise: Long,
        date: String,
        note: String
    ): Result<Unit> {
        if (type == PartnerTxType.WITHDRAWAL) {
            val summary = getPartnerSummaries().find { it.partner.id == partnerId }
                ?: return Result.failure(IllegalArgumentException("Partner not found"))
            if (amountPaise > summary.availableBalancePaise) {
                return Result.failure(IllegalArgumentException("Withdrawal exceeds available balance (${MoneyFormatter.formatPaise(summary.availableBalancePaise)})"))
            }
        }
        val txId = "ptx-${UUID.randomUUID().toString().take(8)}"
        val tx = PartnerTransaction(txId, partnerId, type, amountPaise, date, note)
        _partnerTransactions.value = _partnerTransactions.value + tx
        logAudit("partner_transaction", txId, "create", null, "type=$type,amount=$amountPaise")
        return Result.success(Unit)
    }

    fun addCustomer(name: String, phone: String, address: String, guarantorName: String) {
        val id = "c-${UUID.randomUUID().toString().take(8)}"
        val customer = Customer(id = id, name = name, phone = phone, address = address, guarantorName = guarantorName)
        _customers.value = _customers.value + customer
        logAudit("customer", id, "create", null, "name=$name")
    }

    fun createLoan(
        customerId: String,
        partnerId: String,
        principalPaise: Long,
        ratePercentMonthly: Double,
        tenureMonths: Int,
        startDate: String,
        repaymentType: RepaymentType
    ): Result<Loan> {
        val partnerSummary = getPartnerSummaries().find { it.partner.id == partnerId }
            ?: return Result.failure(IllegalArgumentException("Partner not found"))

        if (principalPaise > partnerSummary.availableBalancePaise) {
            return Result.failure(
                IllegalArgumentException(
                    "Loan exceeds ${partnerSummary.partner.name}'s available balance (${MoneyFormatter.formatPaise(partnerSummary.availableBalancePaise)})"
                )
            )
        }

        val loanId = "l-${UUID.randomUUID().toString().take(8)}"
        val loan = Loan(
            id = loanId,
            customerId = customerId,
            principalPaise = principalPaise,
            ratePercentMonthly = ratePercentMonthly,
            tenureMonths = tenureMonths,
            repaymentType = repaymentType,
            startDate = startDate,
            status = LoanStatus.ACTIVE,
            funding = listOf(LoanFunding(partnerId, principalPaise))
        )
        _loans.value = _loans.value + loan

        val schedule = FinanceCalculator.generateSchedule(
            principalPaise = principalPaise,
            ratePercentMonthly = ratePercentMonthly,
            tenureMonths = tenureMonths,
            startDateIso = startDate,
            repaymentType = repaymentType
        ).map { s ->
            Installment(
                id = "inst-${UUID.randomUUID().toString().take(8)}",
                loanId = loanId,
                installmentNo = s.installmentNo,
                dueDate = s.dueDateIso,
                principalDuePaise = s.principalDuePaise,
                interestDuePaise = s.interestDuePaise
            )
        }
        _installments.value = _installments.value + schedule
        logAudit("loan", loanId, "create", null, "principal=$principalPaise,partner=$partnerId")
        return Result.success(loan)
    }

    fun recordPayment(
        installmentId: String,
        amountPaise: Long,
        paidOn: String,
        mode: PaymentMode,
        note: String
    ): Result<Payment> {
        val inst = _installments.value.find { it.id == installmentId }
            ?: return Result.failure(IllegalArgumentException("Installment not found"))

        val payId = "pay-${UUID.randomUUID().toString().take(8)}"
        val payment = Payment(payId, installmentId, paidOn, amountPaise, mode, note, reversed = false)
        _payments.value = _payments.value + payment

        val newPaid = inst.paidPaise + amountPaise
        val newStatus = if (newPaid >= inst.totalDuePaise) InstallmentStatus.PAID else InstallmentStatus.PARTIAL
        _installments.value = _installments.value.map {
            if (it.id == installmentId) it.copy(paidPaise = newPaid, status = newStatus) else it
        }
        logAudit("payment", payId, "create", null, "amount=$amountPaise,mode=$mode")
        return Result.success(payment)
    }

    fun reversePayment(paymentId: String) {
        val payment = _payments.value.find { it.id == paymentId } ?: return
        if (payment.reversed) return

        _payments.value = _payments.value.map {
            if (it.id == paymentId) it.copy(reversed = true) else it
        }
        _installments.value = _installments.value.map { inst ->
            if (inst.id == payment.installmentId) {
                val newPaid = (inst.paidPaise - payment.amountPaise).coerceAtLeast(0L)
                val newStatus = if (newPaid == 0L) InstallmentStatus.PENDING else InstallmentStatus.PARTIAL
                inst.copy(paidPaise = newPaid, status = newStatus)
            } else inst
        }
        logAudit("payment", paymentId, "reverse", "reversed=false", "reversed=true")
    }

    fun exportBackupJson(): String {
        return buildString {
            append("{\n")
            append("  \"exported_at\": \"2026-12-09\",\n")
            append("  \"partners_count\": ${_partners.value.size},\n")
            append("  \"customers_count\": ${_customers.value.size},\n")
            append("  \"loans_count\": ${_loans.value.size},\n")
            append("  \"payments_count\": ${_payments.value.size},\n")
            append("  \"audit_logs_count\": ${_auditLogs.value.size}\n")
            append("}")
        }
    }

    private fun logAudit(entity: String, entityId: String, action: String, oldVal: String?, newVal: String?) {
        val entry = AuditLogEntry(
            id = "aud-${UUID.randomUUID().toString().take(8)}",
            userEmail = currentUserEmail,
            entity = entity,
            entityId = entityId,
            action = action,
            oldValue = oldVal,
            newValue = newVal,
            timestamp = "2026-12-09 15:30"
        )
        _auditLogs.value = listOf(entry) + _auditLogs.value
    }

    private fun seedPartners() = listOf(
        Partner("p-1", "Ramasamy K", "9876543210", "Madurai", "2024-01-10"),
        Partner("p-2", "Murugan S", "9876543211", "Coimbatore", "2024-02-15"),
        Partner("p-3", "Lakshmi N", "9876543212", "Trichy", "2024-03-01")
    )

    private fun seedPartnerTransactions() = listOf(
        PartnerTransaction("ptx-1", "p-1", PartnerTxType.CONTRIBUTION, MoneyFormatter.rupeesToPaise(200_000L), "2024-01-10", "Initial pool"),
        PartnerTransaction("ptx-2", "p-2", PartnerTxType.CONTRIBUTION, MoneyFormatter.rupeesToPaise(150_000L), "2024-02-15", "Initial pool"),
        PartnerTransaction("ptx-3", "p-3", PartnerTxType.CONTRIBUTION, MoneyFormatter.rupeesToPaise(100_000L), "2024-03-01", "Initial pool")
    )

    private fun seedCustomers() = listOf(
        Customer("c-1", "Karthik Raja", "9123456780", "Anna Nagar", "Senthil", "9123456789"),
        Customer("c-2", "Meena Devi", "9123456781", "KK Nagar", "Ravi", "9123456788")
    )

    private fun seedLoans() = listOf(
        Loan("l-1", "c-1", MoneyFormatter.rupeesToPaise(100_000L), 2.0, 10, RepaymentType.MONTHLY_INTEREST_PRINCIPAL_END, "2026-10-01", LoanStatus.ACTIVE, listOf(LoanFunding("p-1", MoneyFormatter.rupeesToPaise(100_000L)))),
        Loan("l-2", "c-2", MoneyFormatter.rupeesToPaise(50_000L), 2.0, 6, RepaymentType.EMI, "2026-11-01", LoanStatus.ACTIVE, listOf(LoanFunding("p-2", MoneyFormatter.rupeesToPaise(50_000L))))
    )

    private fun seedInstallments(): List<Installment> {
        val l1 = FinanceCalculator.generateSchedule(MoneyFormatter.rupeesToPaise(100_000L), 2.0, 10, "2026-10-01", RepaymentType.MONTHLY_INTEREST_PRINCIPAL_END)
            .mapIndexed { idx, s ->
                Installment(
                    id = "inst-l1-${idx + 1}",
                    loanId = "l-1",
                    installmentNo = s.installmentNo,
                    dueDate = s.dueDateIso,
                    principalDuePaise = s.principalDuePaise,
                    interestDuePaise = s.interestDuePaise,
                    paidPaise = if (idx == 0) s.totalDuePaise else 0L,
                    status = when (idx) {
                        0 -> InstallmentStatus.PAID
                        1 -> InstallmentStatus.OVERDUE
                        else -> InstallmentStatus.PENDING
                    }
                )
            }
        val l2 = FinanceCalculator.generateSchedule(MoneyFormatter.rupeesToPaise(50_000L), 2.0, 6, "2026-11-01", RepaymentType.EMI)
            .mapIndexed { idx, s ->
                Installment(
                    id = "inst-l2-${idx + 1}",
                    loanId = "l-2",
                    installmentNo = s.installmentNo,
                    dueDate = s.dueDateIso,
                    principalDuePaise = s.principalDuePaise,
                    interestDuePaise = s.interestDuePaise,
                    status = InstallmentStatus.PENDING
                )
            }
        return l1 + l2
    }

    private fun seedPayments() = listOf(
        Payment("pay-1", "inst-l1-1", "2026-11-01", MoneyFormatter.rupeesToPaise(2_000L), PaymentMode.UPI, "On time")
    )
}
