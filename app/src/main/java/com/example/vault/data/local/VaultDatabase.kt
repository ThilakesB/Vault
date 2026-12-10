package com.example.vault.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PartnerEntity::class,
        PartnerTransactionEntity::class,
        CustomerEntity::class,
        LoanEntity::class,
        LoanFundingEntity::class,
        InstallmentEntity::class,
        PaymentEntity::class,
        AuditLogEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class VaultDatabase : RoomDatabase() {
    abstract fun partnerDao(): PartnerDao
    abstract fun partnerTransactionDao(): PartnerTransactionDao
    abstract fun customerDao(): CustomerDao
    abstract fun loanDao(): LoanDao
    abstract fun installmentDao(): InstallmentDao
    abstract fun paymentDao(): PaymentDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun exportDao(): ExportDao

    companion object {
        @Volatile
        private var INSTANCE: VaultDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE partners ADD COLUMN photoPath TEXT")
                db.execSQL("ALTER TABLE customers ADD COLUMN photoPath TEXT")
                db.execSQL("UPDATE partners SET photoPath = photoUri WHERE photoUri != ''")
                db.execSQL("UPDATE customers SET photoPath = photoUri WHERE photoUri != ''")
            }
        }

        fun getInstance(context: Context): VaultDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VaultDatabase::class.java,
                    "vault_finance.db"
                ).addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
