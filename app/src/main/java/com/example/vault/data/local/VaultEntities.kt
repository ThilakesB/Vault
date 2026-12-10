package com.example.vault.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.vault.data.*
import com.example.vault.domain.*

@Entity(tableName = "partners")
data class PartnerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phone: String,
    val address: String,
    val joinedOn: String,
    val active: Boolean,
    val notes: String,
    val photoUri: String,
    val photoPath: String? = null
) {
    fun toDomain() = Partner(
        id = id,
        name = name,
        phone = phone,
        address = address,
        joinedOn = joinedOn,
        active = active,
        notes = notes,
        photoUri = photoPath?.takeIf { it.isNotBlank() } ?: photoUri
    )

    companion object {
        fun fromDomain(p: Partner) = PartnerEntity(
            id = p.id,
            name = p.name,
            phone = p.phone,
            address = p.address,
            joinedOn = p.joinedOn,
            active = p.active,
            notes = p.notes,
            photoUri = p.photoUri,
            photoPath = p.photoUri.takeIf { it.isNotBlank() }
        )
    }
}

@Entity(
    tableName = "partner_transactions",
    indices = [Index(value = ["partnerId"])]
)
data class PartnerTransactionEntity(
    @PrimaryKey val id: String,
    val partnerId: String,
    val type: String,
    val amountPaise: Long,
    val date: String,
    val note: String
) {
    fun toDomain() = PartnerTransaction(
        id = id,
        partnerId = partnerId,
        type = runCatching { PartnerTxType.valueOf(type) }.getOrDefault(PartnerTxType.CONTRIBUTION),
        amountPaise = amountPaise,
        date = date,
        note = note
    )

    companion object {
        fun fromDomain(tx: PartnerTransaction) = PartnerTransactionEntity(
            tx.id, tx.partnerId, tx.type.name, tx.amountPaise, tx.date, tx.note
        )
    }
}

@Entity(
    tableName = "customers",
    indices = [Index(value = ["partnerId"])]
)
data class CustomerEntity(
    @PrimaryKey val id: String,
    val partnerId: String,
    val name: String,
    val phone: String,
    val address: String,
    val guarantorName: String,
    val guarantorPhone: String,
    val archived: Boolean,
    val photoUri: String,
    val photoPath: String? = null
) {
    fun toDomain() = Customer(
        id = id,
        partnerId = partnerId,
        name = name,
        phone = phone,
        address = address,
        guarantorName = guarantorName,
        guarantorPhone = guarantorPhone,
        archived = archived,
        photoUri = photoPath?.takeIf { it.isNotBlank() } ?: photoUri
    )

    companion object {
        fun fromDomain(c: Customer) = CustomerEntity(
            id = c.id,
            partnerId = c.partnerId,
            name = c.name,
            phone = c.phone,
            address = c.address,
            guarantorName = c.guarantorName,
            guarantorPhone = c.guarantorPhone,
            archived = c.archived,
            photoUri = c.photoUri,
            photoPath = c.photoUri.takeIf { it.isNotBlank() }
        )
    }
}

@Entity(
    tableName = "loans",
    indices = [Index(value = ["customerId"]), Index(value = ["status"])]
)
data class LoanEntity(
    @PrimaryKey val id: String,
    val customerId: String,
    val principalPaise: Long,
    val ratePercentMonthly: Double,
    val tenureMonths: Int,
    val repaymentType: String,
    val startDate: String,
    val status: String,
    val guardianName: String,
    val guardianPhone: String,
    val guardianRelation: String
) {
    fun toDomain(fundingRows: List<LoanFundingEntity>) = Loan(
        id = id,
        customerId = customerId,
        principalPaise = principalPaise,
        ratePercentMonthly = ratePercentMonthly,
        tenureMonths = tenureMonths,
        repaymentType = runCatching { RepaymentType.valueOf(repaymentType) }.getOrDefault(RepaymentType.MONTHLY_INTEREST_PRINCIPAL_END),
        startDate = startDate,
        status = runCatching { LoanStatus.valueOf(status) }.getOrDefault(LoanStatus.ACTIVE),
        funding = fundingRows.map { LoanFunding(it.partnerId, it.amountPaise) },
        guardianName = guardianName,
        guardianPhone = guardianPhone,
        guardianRelation = guardianRelation
    )

    companion object {
        fun fromDomain(l: Loan) = LoanEntity(
            l.id, l.customerId, l.principalPaise, l.ratePercentMonthly, l.tenureMonths,
            l.repaymentType.name, l.startDate, l.status.name, l.guardianName, l.guardianPhone, l.guardianRelation
        )
    }
}

@Entity(
    tableName = "loan_funding",
    primaryKeys = ["loanId", "partnerId"],
    indices = [Index(value = ["partnerId"])]
)
data class LoanFundingEntity(
    val loanId: String,
    val partnerId: String,
    val amountPaise: Long
)

@Entity(
    tableName = "installments",
    indices = [Index(value = ["loanId"]), Index(value = ["dueDate", "status"])]
)
data class InstallmentEntity(
    @PrimaryKey val id: String,
    val loanId: String,
    val installmentNo: Int,
    val dueDate: String,
    val principalDuePaise: Long,
    val interestDuePaise: Long,
    val paidPaise: Long,
    val status: String
) {
    fun toDomain() = Installment(
        id = id,
        loanId = loanId,
        installmentNo = installmentNo,
        dueDate = dueDate,
        principalDuePaise = principalDuePaise,
        interestDuePaise = interestDuePaise,
        paidPaise = paidPaise,
        status = runCatching { InstallmentStatus.valueOf(status) }.getOrDefault(InstallmentStatus.PENDING)
    )

    companion object {
        fun fromDomain(i: Installment) = InstallmentEntity(
            i.id, i.loanId, i.installmentNo, i.dueDate, i.principalDuePaise, i.interestDuePaise, i.paidPaise, i.status.name
        )
    }
}

@Entity(
    tableName = "payments",
    indices = [Index(value = ["installmentId"])]
)
data class PaymentEntity(
    @PrimaryKey val id: String,
    val installmentId: String,
    val paidOn: String,
    val amountPaise: Long,
    val mode: String,
    val note: String,
    val reversed: Boolean
) {
    fun toDomain() = Payment(
        id = id,
        installmentId = installmentId,
        paidOn = paidOn,
        amountPaise = amountPaise,
        mode = runCatching { PaymentMode.valueOf(mode) }.getOrDefault(PaymentMode.UPI),
        note = note,
        reversed = reversed
    )

    companion object {
        fun fromDomain(p: Payment) = PaymentEntity(
            p.id, p.installmentId, p.paidOn, p.amountPaise, p.mode.name, p.note, p.reversed
        )
    }
}

@Entity(
    tableName = "audit_logs",
    indices = [Index(value = ["entity", "entityId"])]
)
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val userEmail: String,
    val entity: String,
    val entityId: String,
    val action: String,
    val oldValue: String?,
    val newValue: String?,
    val timestamp: String
) {
    fun toDomain() = AuditLogEntry(id, userEmail, entity, entityId, action, oldValue, newValue, timestamp)

    companion object {
        fun fromDomain(a: AuditLogEntry) = AuditLogEntity(
            a.id, a.userEmail, a.entity, a.entityId, a.action, a.oldValue, a.newValue, a.timestamp
        )
    }
}
