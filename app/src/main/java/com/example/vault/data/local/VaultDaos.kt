package com.example.vault.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface PartnerDao {
    @Query("SELECT * FROM partners ORDER BY name ASC")
    suspend fun getAll(): List<PartnerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PartnerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<PartnerEntity>)

    @Query("DELETE FROM partners WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM partners")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(entities: List<PartnerEntity>) {
        clearAll()
        if (entities.isNotEmpty()) upsertAll(entities)
    }
}

@Dao
interface PartnerTransactionDao {
    @Query("SELECT * FROM partner_transactions ORDER BY date DESC")
    suspend fun getAll(): List<PartnerTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PartnerTransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<PartnerTransactionEntity>)

    @Query("DELETE FROM partner_transactions WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM partner_transactions")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(entities: List<PartnerTransactionEntity>) {
        clearAll()
        if (entities.isNotEmpty()) upsertAll(entities)
    }
}

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers ORDER BY name ASC")
    suspend fun getAll(): List<CustomerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CustomerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CustomerEntity>)

    @Query("DELETE FROM customers WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM customers")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(entities: List<CustomerEntity>) {
        clearAll()
        if (entities.isNotEmpty()) upsertAll(entities)
    }
}

@Dao
interface LoanDao {
    @Query("SELECT * FROM loans ORDER BY startDate DESC")
    suspend fun getAllLoans(): List<LoanEntity>

    @Query("SELECT * FROM loan_funding")
    suspend fun getAllFunding(): List<LoanFundingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLoan(entity: LoanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllLoans(entities: List<LoanEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFunding(entities: List<LoanFundingEntity>)

    @Query("DELETE FROM loan_funding WHERE loanId = :loanId")
    suspend fun deleteFundingByLoanId(loanId: String)

    @Query("DELETE FROM loans WHERE id = :loanId")
    suspend fun deleteLoanById(loanId: String)

    @Query("DELETE FROM loans")
    suspend fun clearAllLoans()

    @Query("DELETE FROM loan_funding")
    suspend fun clearAllFunding()

    @Transaction
    suspend fun upsertLoanWithFunding(loan: LoanEntity, funding: List<LoanFundingEntity>) {
        upsertLoan(loan)
        deleteFundingByLoanId(loan.id)
        upsertFunding(funding)
    }

    @Transaction
    suspend fun deleteLoanWithFunding(loanId: String) {
        deleteFundingByLoanId(loanId)
        deleteLoanById(loanId)
    }

    @Transaction
    suspend fun replaceAllLoansWithFunding(loans: List<LoanEntity>, funding: List<LoanFundingEntity>) {
        clearAllFunding()
        clearAllLoans()
        if (loans.isNotEmpty()) upsertAllLoans(loans)
        if (funding.isNotEmpty()) upsertFunding(funding)
    }
}

@Dao
interface InstallmentDao {
    @Query("SELECT * FROM installments ORDER BY dueDate ASC, installmentNo ASC")
    suspend fun getAll(): List<InstallmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: InstallmentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<InstallmentEntity>)

    @Query("DELETE FROM installments WHERE loanId = :loanId")
    suspend fun deleteByLoanId(loanId: String)

    @Query("DELETE FROM installments")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(entities: List<InstallmentEntity>) {
        clearAll()
        if (entities.isNotEmpty()) upsertAll(entities)
    }
}

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments ORDER BY paidOn DESC")
    suspend fun getAll(): List<PaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PaymentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<PaymentEntity>)

    @Query("DELETE FROM payments")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(entities: List<PaymentEntity>) {
        clearAll()
        if (entities.isNotEmpty()) upsertAll(entities)
    }
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC")
    suspend fun getAll(): List<AuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AuditLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<AuditLogEntity>)

    @Query("DELETE FROM audit_logs")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(entities: List<AuditLogEntity>) {
        clearAll()
        if (entities.isNotEmpty()) upsertAll(entities)
    }
}
