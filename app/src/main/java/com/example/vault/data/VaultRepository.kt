package com.example.vault.data

import android.content.Context
import com.example.vault.data.local.*
import com.example.vault.domain.FinanceCalculator
import com.example.vault.domain.InstallmentStatus
import com.example.vault.domain.LoanStatus
import com.example.vault.domain.MoneyFormatter
import com.example.vault.domain.PartnerTxType
import com.example.vault.domain.PaymentMode
import com.example.vault.domain.RepaymentType
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

/**
 * Offline-first reactive repository backed by Android Room SQLite + Cloud Firestore sync.
 */
@OptIn(ExperimentalCoroutinesApi::class)
object VaultRepository {

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val ioExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        _lastError.value = throwable.message ?: "Database synchronization error"
    }

    // Serializes Room writes in FIFO order to prevent concurrent clear/upsert interleaving.
    private val dbWriteDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val ioScope = CoroutineScope(SupervisorJob() + dbWriteDispatcher + ioExceptionHandler)

    @Volatile
    private var roomDb: VaultDatabase? = null

    fun initialize(context: Context) {
        val db = VaultDatabase.getInstance(context)
        roomDb = db
        ioScope.launch {
            val partnersList = db.partnerDao().getAll().map { it.toDomain() }
            val txList = db.partnerTransactionDao().getAll().map { it.toDomain() }
            val custList = db.customerDao().getAll().map { it.toDomain() }
            val fundingByLoan = db.loanDao().getAllFunding().groupBy { it.loanId }
            val loanList = db.loanDao().getAllLoans().map { it.toDomain(fundingByLoan[it.id].orEmpty()) }
            val instList = db.installmentDao().getAll().map { it.toDomain() }
            val payList = db.paymentDao().getAll().map { it.toDomain() }
            val auditList = db.auditLogDao().getAll().map { it.toDomain() }

            if (_partners.value.isEmpty() && partnersList.isNotEmpty()) _partners.value = partnersList
            if (_partnerTransactions.value.isEmpty() && txList.isNotEmpty()) _partnerTransactions.value = txList
            if (_customers.value.isEmpty() && custList.isNotEmpty()) _customers.value = custList
            if (_loans.value.isEmpty() && loanList.isNotEmpty()) _loans.value = loanList
            if (_installments.value.isEmpty() && instList.isNotEmpty()) _installments.value = instList
            if (_payments.value.isEmpty() && payList.isNotEmpty()) _payments.value = payList
            if (_auditLogs.value.isEmpty() && auditList.isNotEmpty()) _auditLogs.value = auditList
        }
    }

    private val _partners = MutableStateFlow<List<Partner>>(emptyList())
    val partners: StateFlow<List<Partner>> = _partners.asStateFlow()

    private val _partnerTransactions = MutableStateFlow<List<PartnerTransaction>>(emptyList())
    val partnerTransactions: StateFlow<List<PartnerTransaction>> = _partnerTransactions.asStateFlow()

    private val _customers = MutableStateFlow<List<Customer>>(emptyList())
    val customers: StateFlow<List<Customer>> = _customers.asStateFlow()

    private val _loans = MutableStateFlow<List<Loan>>(emptyList())
    val loans: StateFlow<List<Loan>> = _loans.asStateFlow()

    private val _installments = MutableStateFlow<List<Installment>>(emptyList())
    val installments: StateFlow<List<Installment>> = _installments.asStateFlow()

    private val _payments = MutableStateFlow<List<Payment>>(emptyList())
    val payments: StateFlow<List<Payment>> = _payments.asStateFlow()

    private val _auditLogs = MutableStateFlow<List<AuditLogEntry>>(emptyList())
    val auditLogs: StateFlow<List<AuditLogEntry>> = _auditLogs.asStateFlow()

    var currentUserEmail: String = "owner@vaultfinance.in"

    internal fun replacePartnersFromRemote(list: List<Partner>) {
        val localById = _partners.value.associateBy { it.id }
        val merged = list.map { remote ->
            if (remote.photoUri.isBlank()) {
                val localPhoto = localById[remote.id]?.photoUri.orEmpty()
                if (localPhoto.isNotBlank() && File(localPhoto).exists()) remote.copy(photoUri = localPhoto) else remote
            } else remote
        }
        _partners.value = merged
        roomDb?.let { db -> ioScope.launch { db.partnerDao().replaceAll(merged.map(PartnerEntity::fromDomain)) } }
    }

    internal fun replacePartnerTransactionsFromRemote(list: List<PartnerTransaction>) {
        _partnerTransactions.value = list
        roomDb?.let { db -> ioScope.launch { db.partnerTransactionDao().replaceAll(list.map(PartnerTransactionEntity::fromDomain)) } }
    }

    internal fun replaceCustomersFromRemote(list: List<Customer>) {
        val localById = _customers.value.associateBy { it.id }
        val merged = list.map { remote ->
            if (remote.photoUri.isBlank()) {
                val localPhoto = localById[remote.id]?.photoUri.orEmpty()
                if (localPhoto.isNotBlank() && File(localPhoto).exists()) remote.copy(photoUri = localPhoto) else remote
            } else remote
        }
        _customers.value = merged
        roomDb?.let { db -> ioScope.launch { db.customerDao().replaceAll(merged.map(CustomerEntity::fromDomain)) } }
    }

    internal fun replaceLoansFromRemote(list: List<Loan>) {
        _loans.value = list
        roomDb?.let { db ->
            ioScope.launch {
                val allFunding = list.flatMap { l -> l.funding.map { f -> LoanFundingEntity(l.id, f.partnerId, f.amountPaise) } }
                db.loanDao().replaceAllLoansWithFunding(list.map(LoanEntity::fromDomain), allFunding)
            }
        }
    }

    internal fun replaceInstallmentsFromRemote(list: List<Installment>) {
        _installments.value = list
        roomDb?.let { db -> ioScope.launch { db.installmentDao().replaceAll(list.map(InstallmentEntity::fromDomain)) } }
    }

    internal fun replacePaymentsFromRemote(list: List<Payment>) {
        _payments.value = list
        roomDb?.let { db -> ioScope.launch { db.paymentDao().replaceAll(list.map(PaymentEntity::fromDomain)) } }
    }

    internal fun replaceAuditLogsFromRemote(list: List<AuditLogEntry>) {
        _auditLogs.value = list
        roomDb?.let { db -> ioScope.launch { db.auditLogDao().replaceAll(list.map(AuditLogEntity::fromDomain)) } }
    }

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
        val interestPaidByInstallment = interestPaidByInstallment(allInstallments, _payments.value)

        val interestEarned = interestPaidByInstallment.values.sum()
        val interestExpected = allInstallments.filter {
            it.status == InstallmentStatus.PENDING || it.status == InstallmentStatus.PARTIAL
        }.sumOf { installment ->
            (installment.interestDuePaise - (interestPaidByInstallment[installment.id] ?: 0L)).coerceAtLeast(0L)
        }
        val overdueAmount = overdueInstallments.sumOf { it.remainingPaise }

        val dueList = allInstallments.filter {
            it.status == InstallmentStatus.OVERDUE || it.status == InstallmentStatus.PENDING || it.status == InstallmentStatus.PARTIAL
        }.sortedBy { it.dueDate }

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

    fun getPartnerSummaries(includeInactive: Boolean = false): List<PartnerSummary> {
        val txs = _partnerTransactions.value
        val activeLoans = _loans.value.filter { it.status == LoanStatus.ACTIVE }
        val allLoans = _loans.value
        val allInstallments = _installments.value
        val interestPaidByInstallment = interestPaidByInstallment(allInstallments, _payments.value)
        val activePartners = _partners.value.filter { includeInactive || it.active }

        val holdings = activePartners.associate { partner ->
            val pTxs = txs.filter { it.partnerId == partner.id }
            val contrib = pTxs.filter { it.type == PartnerTxType.CONTRIBUTION }.sumOf { it.amountPaise }
            val withdraw = pTxs.filter { it.type == PartnerTxType.WITHDRAWAL }.sumOf { it.amountPaise }
            partner.id to (contrib - withdraw).coerceAtLeast(0L)
        }
        val totalPool = holdings.values.sum().coerceAtLeast(1L)

        return activePartners.map { partner ->
            val holding = holdings[partner.id] ?: 0L
            val partnerActiveLoans = activeLoans.filter { loan -> loan.funding.any { it.partnerId == partner.id } }
            val partnerAllLoans = allLoans.filter { loan -> loan.funding.any { it.partnerId == partner.id } }
            val lentOut = partnerActiveLoans.sumOf { loan ->
                loan.funding.filter { it.partnerId == partner.id }.sumOf { it.amountPaise }
            }
            val available = (holding - lentOut).coerceAtLeast(0L)
            val customerCount = _customers.value.count { it.partnerId == partner.id && !it.archived }

            val partnerLoanIds = partnerAllLoans.map { it.id }.toSet()
            val partnerInsts = allInstallments.filter { it.loanId in partnerLoanIds }
            val overdue = partnerInsts.filter { it.status == InstallmentStatus.OVERDUE }.sumOf { it.remainingPaise }
            val earned = partnerAllLoans.sumOf { loan ->
                val loanInterestPaid = partnerInsts
                    .filter { it.loanId == loan.id }
                    .sumOf { interestPaidByInstallment[it.id] ?: 0L }
                val partnerFundedPaise = loan.funding
                    .filter { it.partnerId == partner.id }
                    .sumOf { it.amountPaise }
                FinanceCalculator.partnerInterestSharePaise(
                    interestReceivedPaise = loanInterestPaid,
                    partnerFundedPaise = partnerFundedPaise,
                    loanPrincipalPaise = loan.principalPaise
                )
            }

            PartnerSummary(
                partner = partner,
                holdingPaise = holding,
                sharePercent = FinanceCalculator.sharePercent(holding, totalPool),
                lentOutPaise = lentOut,
                availableBalancePaise = available,
                customerCount = customerCount,
                interestEarnedPaise = earned,
                overduePaise = overdue
            )
        }
    }

    // --- Partner CRUD ---

    fun addPartner(
        name: String,
        phone: String,
        address: String,
        joinedOn: String = "2026-12-09",
        notes: String = "",
        initialContributionPaise: Long = 0L,
        photoUri: String = ""
    ): Partner {
        val id = "p-${UUID.randomUUID().toString().take(8)}"
        val partner = Partner(
            id = id,
            name = name.trim(),
            phone = phone.trim(),
            address = address.trim(),
            joinedOn = joinedOn.ifBlank { "2026-12-09" },
            active = true,
            notes = notes.trim(),
            photoUri = photoUri.trim()
        )
        _partners.value = _partners.value + partner
        roomDb?.let { db -> ioScope.launch { db.partnerDao().upsert(PartnerEntity.fromDomain(partner)) } }
        FirebaseSync.savePartner(partner)
        FirebaseSync.logEvent("partner_created")
        logAudit("partner", id, "create", null, "name=${partner.name}")

        if (initialContributionPaise > 0L) {
            recordPartnerTransaction(
                partnerId = id,
                type = PartnerTxType.CONTRIBUTION,
                amountPaise = initialContributionPaise,
                date = partner.joinedOn,
                note = "Initial contribution"
            )
        }
        return partner
    }

    fun updatePartner(
        partnerId: String,
        name: String,
        phone: String,
        address: String,
        joinedOn: String,
        notes: String,
        photoUri: String? = null
    ): Result<Unit> {
        val existing = _partners.value.find { it.id == partnerId }
            ?: return Result.failure(IllegalArgumentException("Partner not found"))
        val newPhotoUri = photoUri?.trim() ?: existing.photoUri
        if (photoUri != null && existing.photoUri.isNotBlank() && existing.photoUri != newPhotoUri) {
            PhotoStorageManager.deletePhotoFileAsync(ioScope, existing.photoUri)
        }
        val updated = existing.copy(
            name = name.trim(),
            phone = phone.trim(),
            address = address.trim(),
            joinedOn = joinedOn.ifBlank { existing.joinedOn },
            notes = notes.trim(),
            photoUri = newPhotoUri
        )
        _partners.value = _partners.value.map { if (it.id == partnerId) updated else it }
        roomDb?.let { db -> ioScope.launch { db.partnerDao().upsert(PartnerEntity.fromDomain(updated)) } }
        FirebaseSync.savePartner(updated)
        logAudit("partner", partnerId, "update", "name=${existing.name},phone=${existing.phone}", "name=${updated.name},phone=${updated.phone}")
        return Result.success(Unit)
    }

    fun deletePartner(partnerId: String): Result<Unit> {
        val existing = _partners.value.find { it.id == partnerId }
            ?: return Result.failure(IllegalArgumentException("Partner not found"))
        val hasActiveLoans = _loans.value.any { loan ->
            loan.status == LoanStatus.ACTIVE && loan.funding.any { it.partnerId == partnerId }
        }
        if (hasActiveLoans) {
            return Result.failure(IllegalArgumentException("Cannot delete partner with active loans. Close active loans first."))
        }
        _partners.value = _partners.value.filterNot { it.id == partnerId }
        PhotoStorageManager.deletePhotoFileAsync(ioScope, existing.photoUri)
        roomDb?.let { db -> ioScope.launch { db.partnerDao().deleteById(partnerId) } }
        FirebaseSync.deletePartner(partnerId)
        logAudit("partner", partnerId, "delete", "name=${existing.name}", "deleted")
        return Result.success(Unit)
    }

    fun recordPartnerTransaction(
        partnerId: String,
        type: PartnerTxType,
        amountPaise: Long,
        date: String,
        note: String
    ): Result<Unit> {
        if (amountPaise <= 0L) {
            return Result.failure(IllegalArgumentException("Amount must be greater than zero"))
        }
        if (type == PartnerTxType.WITHDRAWAL) {
            val summary = getPartnerSummaries().find { it.partner.id == partnerId }
                ?: return Result.failure(IllegalArgumentException("Partner not found"))
            if (amountPaise > summary.availableBalancePaise) {
                return Result.failure(
                    IllegalArgumentException(
                        "Withdrawal exceeds available balance (${MoneyFormatter.formatPaise(summary.availableBalancePaise)})"
                    )
                )
            }
        }
        val txId = "ptx-${UUID.randomUUID().toString().take(8)}"
        val tx = PartnerTransaction(txId, partnerId, type, amountPaise, date, note.trim())
        _partnerTransactions.value = listOf(tx) + _partnerTransactions.value
        roomDb?.let { db -> ioScope.launch { db.partnerTransactionDao().upsert(PartnerTransactionEntity.fromDomain(tx)) } }
        FirebaseSync.savePartnerTransaction(tx)
        FirebaseSync.logEvent("partner_tx_recorded", "type" to type.name)
        logAudit("partner_transaction", txId, "create", null, "type=$type,amount=$amountPaise")
        return Result.success(Unit)
    }

    fun deletePartnerTransaction(txId: String): Result<Unit> {
        val tx = _partnerTransactions.value.find { it.id == txId }
            ?: return Result.failure(IllegalArgumentException("Transaction not found"))
        if (tx.type == PartnerTxType.CONTRIBUTION) {
            val summary = getPartnerSummaries().find { it.partner.id == tx.partnerId }
            if (summary != null && tx.amountPaise > summary.availableBalancePaise) {
                return Result.failure(
                    IllegalArgumentException(
                        "Cannot remove contribution: funds are currently lent out (available ${MoneyFormatter.formatPaise(summary.availableBalancePaise)})."
                    )
                )
            }
        }
        _partnerTransactions.value = _partnerTransactions.value.filterNot { it.id == txId }
        roomDb?.let { db -> ioScope.launch { db.partnerTransactionDao().deleteById(txId) } }
        FirebaseSync.deletePartnerTransaction(txId)
        logAudit("partner_transaction", txId, "delete", "type=${tx.type},amount=${tx.amountPaise}", "deleted")
        return Result.success(Unit)
    }

    // --- Customer CRUD ---

    fun getCustomersForPartner(partnerId: String): List<Customer> {
        return _customers.value.filter { it.partnerId == partnerId && !it.archived }
    }

    fun addCustomer(
        partnerId: String,
        name: String,
        phone: String,
        address: String,
        guarantorName: String,
        guarantorPhone: String,
        photoUri: String = ""
    ): Customer {
        val id = "c-${UUID.randomUUID().toString().take(8)}"
        val customer = Customer(
            id = id,
            partnerId = partnerId,
            name = name.trim(),
            phone = phone.trim(),
            address = address.trim(),
            guarantorName = guarantorName.trim(),
            guarantorPhone = guarantorPhone.trim(),
            archived = false,
            photoUri = photoUri.trim()
        )
        _customers.value = _customers.value + customer
        roomDb?.let { db -> ioScope.launch { db.customerDao().upsert(CustomerEntity.fromDomain(customer)) } }
        FirebaseSync.saveCustomer(customer)
        FirebaseSync.logEvent("customer_created")
        logAudit("customer", id, "create", null, "partner=$partnerId,name=${customer.name},guarantor=${customer.guarantorName}")
        return customer
    }

    fun updateCustomer(
        customerId: String,
        partnerId: String,
        name: String,
        phone: String,
        address: String,
        guarantorName: String,
        guarantorPhone: String,
        photoUri: String? = null
    ): Result<Unit> {
        val existing = _customers.value.find { it.id == customerId }
            ?: return Result.failure(IllegalArgumentException("Customer not found"))
        val newPhotoUri = photoUri?.trim() ?: existing.photoUri
        if (photoUri != null && existing.photoUri.isNotBlank() && existing.photoUri != newPhotoUri) {
            PhotoStorageManager.deletePhotoFileAsync(ioScope, existing.photoUri)
        }
        val updated = existing.copy(
            partnerId = partnerId.ifBlank { existing.partnerId },
            name = name.trim(),
            phone = phone.trim(),
            address = address.trim(),
            guarantorName = guarantorName.trim(),
            guarantorPhone = guarantorPhone.trim(),
            photoUri = newPhotoUri
        )
        _customers.value = _customers.value.map { if (it.id == customerId) updated else it }
        roomDb?.let { db -> ioScope.launch { db.customerDao().upsert(CustomerEntity.fromDomain(updated)) } }
        FirebaseSync.saveCustomer(updated)
        logAudit("customer", customerId, "update", "name=${existing.name}", "partner=${updated.partnerId},name=${updated.name},guarantor=${updated.guarantorName}")
        return Result.success(Unit)
    }

    fun deleteCustomer(customerId: String): Result<Unit> {
        val existing = _customers.value.find { it.id == customerId }
            ?: return Result.failure(IllegalArgumentException("Customer not found"))
        if (_loans.value.any { it.customerId == customerId }) {
            return Result.failure(IllegalArgumentException("Customer has loan history. Archive the customer to retain its records."))
        }
        _customers.value = _customers.value.filterNot { it.id == customerId }
        PhotoStorageManager.deletePhotoFileAsync(ioScope, existing.photoUri)
        roomDb?.let { db -> ioScope.launch { db.customerDao().deleteById(customerId) } }
        FirebaseSync.deleteCustomer(customerId)
        logAudit("customer", customerId, "delete", "name=${existing.name}", "deleted")
        return Result.success(Unit)
    }

    fun archiveCustomer(customerId: String): Result<Unit> {
        val existing = _customers.value.find { it.id == customerId }
            ?: return Result.failure(IllegalArgumentException("Customer not found"))
        if (existing.archived) return Result.success(Unit)
        val updated = existing.copy(archived = true)
        _customers.value = _customers.value.map {
            if (it.id == customerId) updated else it
        }
        roomDb?.let { db -> ioScope.launch { db.customerDao().upsert(CustomerEntity.fromDomain(updated)) } }
        FirebaseSync.saveCustomer(updated)
        logAudit("customer", customerId, "archive", "name=${existing.name}", "archived")
        return Result.success(Unit)
    }

    fun restoreCustomer(customerId: String): Result<Unit> {
        val existing = _customers.value.find { it.id == customerId }
            ?: return Result.failure(IllegalArgumentException("Customer not found"))
        if (!existing.archived) return Result.success(Unit)
        val updated = existing.copy(archived = false)
        _customers.value = _customers.value.map {
            if (it.id == customerId) updated else it
        }
        roomDb?.let { db -> ioScope.launch { db.customerDao().upsert(CustomerEntity.fromDomain(updated)) } }
        FirebaseSync.saveCustomer(updated)
        logAudit("customer", customerId, "restore", "name=${existing.name}", "active")
        return Result.success(Unit)
    }

    // --- Loan CRUD ---

    fun createLoan(
        customerId: String,
        partnerId: String,
        principalPaise: Long,
        ratePercentMonthly: Double,
        tenureMonths: Int,
        startDate: String,
        repaymentType: RepaymentType,
        guardianName: String = "",
        guardianPhone: String = "",
        guardianRelation: String = ""
    ): Result<Loan> {
        if (partnerId.isBlank()) return Result.failure(IllegalArgumentException("Please select a funding partner"))
        return createSplitLoan(
            customerId = customerId,
            funding = listOf(LoanFunding(partnerId, principalPaise)),
            ratePercentMonthly = ratePercentMonthly,
            tenureMonths = tenureMonths,
            startDate = startDate,
            repaymentType = repaymentType,
            guardianName = guardianName,
            guardianPhone = guardianPhone,
            guardianRelation = guardianRelation
        )
    }

    fun createSplitLoan(
        customerId: String,
        funding: List<LoanFunding>,
        ratePercentMonthly: Double,
        tenureMonths: Int,
        startDate: String,
        repaymentType: RepaymentType,
        guardianName: String = "",
        guardianPhone: String = "",
        guardianRelation: String = ""
    ): Result<Loan> {
        if (customerId.isBlank()) return Result.failure(IllegalArgumentException("Please select a customer"))
        val customer = _customers.value.find { it.id == customerId }
            ?: return Result.failure(IllegalArgumentException("Customer not found"))
        if (customer.archived) return Result.failure(IllegalArgumentException("Restore this archived customer before creating a loan"))
        if (funding.isEmpty()) return Result.failure(IllegalArgumentException("Please select at least one funding partner"))
        if (!ratePercentMonthly.isFinite() || ratePercentMonthly < 0.0) {
            return Result.failure(IllegalArgumentException("Monthly interest rate must be a finite, non-negative value"))
        }
        if (tenureMonths <= 0) return Result.failure(IllegalArgumentException("Tenure must be at least 1 month"))

        val principalPaise = funding.sumOf { it.amountPaise }
        if (principalPaise <= 0L) return Result.failure(IllegalArgumentException("Principal must be greater than zero"))

        val summaries = getPartnerSummaries()
        funding.forEach { split ->
            if (split.amountPaise <= 0L) {
                return Result.failure(IllegalArgumentException("Each partner's funding amount must be positive"))
            }
            val partnerSummary = summaries.find { it.partner.id == split.partnerId }
                ?: return Result.failure(IllegalArgumentException("Partner not found"))
            if (split.amountPaise > partnerSummary.availableBalancePaise) {
                return Result.failure(
                    IllegalArgumentException(
                        "Loan exceeds ${partnerSummary.partner.name}'s available balance (${MoneyFormatter.formatPaise(partnerSummary.availableBalancePaise)})"
                    )
                )
            }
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
            funding = funding,
            guardianName = guardianName.trim(),
            guardianPhone = guardianPhone.trim(),
            guardianRelation = guardianRelation.trim()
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
        roomDb?.let { db ->
            ioScope.launch {
                db.loanDao().upsertLoanWithFunding(
                    LoanEntity.fromDomain(loan),
                    loan.funding.map { LoanFundingEntity(loan.id, it.partnerId, it.amountPaise) }
                )
                db.installmentDao().upsertAll(schedule.map(InstallmentEntity::fromDomain))
            }
        }
        FirebaseSync.saveLoan(loan)
        schedule.forEach { FirebaseSync.saveInstallment(it) }
        FirebaseSync.logEvent("loan_created", "repayment_type" to repaymentType.name)
        logAudit("loan", loanId, "create", null, "principal=$principalPaise,partners=${funding.size}")
        return Result.success(loan)
    }

    fun updateLoanTerms(
        loanId: String,
        ratePercentMonthly: Double,
        tenureMonths: Int,
        repaymentType: RepaymentType
    ): Result<Unit> {
        val existing = _loans.value.find { it.id == loanId }
            ?: return Result.failure(IllegalArgumentException("Loan not found"))
        if (!ratePercentMonthly.isFinite() || ratePercentMonthly < 0.0) {
            return Result.failure(IllegalArgumentException("Monthly interest rate must be a finite, non-negative value"))
        }
        if (tenureMonths <= 0) return Result.failure(IllegalArgumentException("Tenure must be at least 1 month"))
        val loanInstIds = _installments.value.filter { it.loanId == loanId }.map { it.id }.toSet()
        val hasActivePayments = _payments.value.any { it.installmentId in loanInstIds && !it.reversed }
        if (hasActivePayments) {
            return Result.failure(IllegalArgumentException("Reverse recorded payments before editing loan terms."))
        }
        val updated = existing.copy(
            ratePercentMonthly = ratePercentMonthly,
            tenureMonths = tenureMonths,
            repaymentType = repaymentType
        )
        _loans.value = _loans.value.map { if (it.id == loanId) updated else it }
        val newSchedule = FinanceCalculator.generateSchedule(
            principalPaise = updated.principalPaise,
            ratePercentMonthly = ratePercentMonthly,
            tenureMonths = tenureMonths,
            startDateIso = updated.startDate,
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
        val oldInstIds = _installments.value.filter { it.loanId == loanId }.map { it.id }
        _installments.value = _installments.value.filterNot { it.loanId == loanId } + newSchedule
        roomDb?.let { db ->
            ioScope.launch {
                db.loanDao().upsertLoanWithFunding(
                    LoanEntity.fromDomain(updated),
                    updated.funding.map { LoanFundingEntity(updated.id, it.partnerId, it.amountPaise) }
                )
                db.installmentDao().deleteByLoanId(loanId)
                db.installmentDao().upsertAll(newSchedule.map(InstallmentEntity::fromDomain))
            }
        }
        FirebaseSync.saveLoan(updated)
        oldInstIds.forEach { FirebaseSync.deleteInstallment(it) }
        newSchedule.forEach { FirebaseSync.saveInstallment(it) }
        logAudit("loan", loanId, "update", "rate=${existing.ratePercentMonthly},tenure=${existing.tenureMonths}", "rate=$ratePercentMonthly,tenure=$tenureMonths")
        return Result.success(Unit)
    }

    fun closeLoan(loanId: String): Result<Unit> {
        val loan = _loans.value.find { it.id == loanId }
            ?: return Result.failure(IllegalArgumentException("Loan not found"))
        val unpaid = _installments.value.filter { it.loanId == loanId && it.remainingPaise > 0L }
        if (unpaid.isNotEmpty()) {
            val totalRemaining = unpaid.sumOf { it.remainingPaise }
            return Result.failure(
                IllegalArgumentException("Cannot close loan: ${MoneyFormatter.formatPaise(totalRemaining)} still unpaid across ${unpaid.size} installment(s).")
            )
        }
        val closed = loan.copy(status = LoanStatus.CLOSED)
        _loans.value = _loans.value.map { if (it.id == loanId) closed else it }
        roomDb?.let { db -> ioScope.launch { db.loanDao().upsertLoan(LoanEntity.fromDomain(closed)) } }
        FirebaseSync.saveLoan(closed)
        FirebaseSync.logEvent("loan_closed")
        logAudit("loan", loanId, "update", "status=${loan.status}", "status=CLOSED")
        return Result.success(Unit)
    }

    fun deleteLoan(loanId: String): Result<Unit> {
        val loan = _loans.value.find { it.id == loanId }
            ?: return Result.failure(IllegalArgumentException("Loan not found"))
        val loanInstIds = _installments.value.filter { it.loanId == loanId }.map { it.id }.toSet()
        val hasActivePayments = _payments.value.any { it.installmentId in loanInstIds && !it.reversed }
        if (hasActivePayments) {
            return Result.failure(IllegalArgumentException("Reverse recorded payments before deleting this loan."))
        }
        _installments.value = _installments.value.filterNot { it.loanId == loanId }
        _loans.value = _loans.value.filterNot { it.id == loanId }
        roomDb?.let { db ->
            ioScope.launch {
                db.installmentDao().deleteByLoanId(loanId)
                db.loanDao().deleteLoanWithFunding(loanId)
            }
        }
        loanInstIds.forEach { FirebaseSync.deleteInstallment(it) }
        FirebaseSync.deleteLoan(loanId)
        logAudit("loan", loanId, "delete", "principal=${loan.principalPaise}", "deleted")
        return Result.success(Unit)
    }

    // --- Payment CRUD ---

    fun recordPayment(
        installmentId: String,
        amountPaise: Long,
        paidOn: String,
        mode: PaymentMode,
        note: String
    ): Result<Payment> {
        if (amountPaise <= 0L) {
            return Result.failure(IllegalArgumentException("Payment amount must be greater than zero"))
        }
        val inst = _installments.value.find { it.id == installmentId }
            ?: return Result.failure(IllegalArgumentException("Installment not found"))
        if (amountPaise > inst.remainingPaise) {
            return Result.failure(IllegalArgumentException("Payment cannot exceed the remaining installment balance"))
        }

        val payId = "pay-${UUID.randomUUID().toString().take(8)}"
        val payment = Payment(payId, installmentId, paidOn, amountPaise, mode, note.trim(), reversed = false)
        _payments.value = listOf(payment) + _payments.value

        val newPaid = inst.paidPaise + amountPaise
        val newStatus = if (newPaid >= inst.totalDuePaise) InstallmentStatus.PAID else InstallmentStatus.PARTIAL
        val updatedInst = inst.copy(paidPaise = newPaid, status = newStatus)
        _installments.value = _installments.value.map {
            if (it.id == installmentId) updatedInst else it
        }
        roomDb?.let { db ->
            ioScope.launch {
                db.paymentDao().upsert(PaymentEntity.fromDomain(payment))
                db.installmentDao().upsert(InstallmentEntity.fromDomain(updatedInst))
            }
        }
        FirebaseSync.savePayment(payment)
        FirebaseSync.saveInstallment(updatedInst)
        FirebaseSync.logEvent("payment_recorded", "mode" to mode.name)
        logAudit("payment", payId, "create", null, "amount=$amountPaise,mode=$mode")
        return Result.success(payment)
    }

    fun reversePayment(paymentId: String) {
        val payment = _payments.value.find { it.id == paymentId } ?: return
        if (payment.reversed) return

        val reversedPay = payment.copy(reversed = true)
        _payments.value = _payments.value.map {
            if (it.id == paymentId) reversedPay else it
        }
        var updatedInst: Installment? = null
        _installments.value = _installments.value.map { inst ->
            if (inst.id == payment.installmentId) {
                val newPaid = (inst.paidPaise - payment.amountPaise).coerceAtLeast(0L)
                val newStatus = if (newPaid == 0L) InstallmentStatus.PENDING else InstallmentStatus.PARTIAL
                inst.copy(paidPaise = newPaid, status = newStatus).also { updatedInst = it }
            } else inst
        }
        roomDb?.let { db ->
            ioScope.launch {
                db.paymentDao().upsert(PaymentEntity.fromDomain(reversedPay))
                updatedInst?.let { db.installmentDao().upsert(InstallmentEntity.fromDomain(it)) }
            }
        }
        FirebaseSync.savePayment(reversedPay)
        updatedInst?.let { FirebaseSync.saveInstallment(it) }
        FirebaseSync.logEvent("payment_reversed")
        logAudit("payment", paymentId, "reverse", "reversed=false", "reversed=true")
    }

    fun pushAllLocalDataToFirebase(onComplete: (Boolean, String) -> Unit = { _, _ -> }) {
        FirebaseSync.pushAllToCloud(
            partners = _partners.value,
            transactions = _partnerTransactions.value,
            customers = _customers.value,
            loans = _loans.value,
            installments = _installments.value,
            payments = _payments.value,
            auditLogs = _auditLogs.value,
            onComplete = onComplete
        )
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
            timestamp = "2026-12-09 17:15"
        )
        _auditLogs.value = listOf(entry) + _auditLogs.value
        roomDb?.let { db -> ioScope.launch { db.auditLogDao().upsert(AuditLogEntity.fromDomain(entry)) } }
        FirebaseSync.saveAuditLog(entry)
    }

    private fun interestPaidByInstallment(
        installments: List<Installment>,
        payments: List<Payment>
    ): Map<String, Long> {
        val paidByInstallment = payments
            .asSequence()
            .filterNot { it.reversed }
            .groupBy { it.installmentId }
            .mapValues { (_, installmentPayments) -> installmentPayments.sumOf { it.amountPaise } }

        return installments.associate { installment ->
            installment.id to minOf(
                installment.interestDuePaise.coerceAtLeast(0L),
                paidByInstallment[installment.id] ?: 0L
            )
        }
    }
}
