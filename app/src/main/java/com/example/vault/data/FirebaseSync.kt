package com.example.vault.data

import android.content.Context
import android.os.Bundle
import android.util.Log
import com.example.vault.domain.InstallmentStatus
import com.example.vault.domain.LoanStatus
import com.example.vault.domain.PartnerTxType
import com.example.vault.domain.PaymentMode
import com.example.vault.domain.RepaymentType
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Handles Cloud Firestore persistence & privacy-safe (no-PII) Firebase Analytics.
 * All calls guard against uninitialized FirebaseApp so JVM unit tests remain hermetic.
 */
object FirebaseSync {
    @Volatile
    private var initialized = false
    @Volatile
    private var analyticsInstance: FirebaseAnalytics? = null

    private fun isAvailable(): Boolean {
        return initialized && try {
            FirebaseApp.getInstance()
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun initialize(context: Context, onRemoteUpdate: () -> Unit = {}) {
        try {
            val appCtx = context.applicationContext
            if (FirebaseApp.getApps(appCtx).isEmpty()) {
                FirebaseApp.initializeApp(appCtx)
            }
            analyticsInstance = FirebaseAnalytics.getInstance(appCtx)
            initialized = true
            startListeners(onRemoteUpdate)
        } catch (_: Throwable) {
            initialized = false
        }
    }

    /**
     * Logs a non-PII product analytics event (object_action format per /analytics plan).
     * Never pass customer names, phone numbers, emails, or rupee amounts.
     */
    fun logEvent(name: String, vararg pairs: Pair<String, String>) {
        if (!isAvailable()) return
        try {
            val bundle = Bundle().apply {
                pairs.forEach { (k, v) -> putString(k, v) }
            }
            analyticsInstance?.logEvent(name, bundle)
        } catch (_: Throwable) {
            // Analytics is best-effort
        }
    }

    private fun db(): FirebaseFirestore = FirebaseFirestore.getInstance()

    private fun startListeners(onRemoteUpdate: () -> Unit) {
        if (!isAvailable()) return
        val db = db()

        db.collection("partners").get().addOnSuccessListener { snap ->
            if (snap.isEmpty) {
                VaultRepository.pushAllLocalDataToFirebase()
            }
        }

        db.collection("partners").addSnapshotListener { snap, err ->
            if (err != null) {
                Log.w("FirebaseSync", "partners listener error", err)
                return@addSnapshotListener
            }
            if (snap != null && !snap.isEmpty) {
                val list = snap.documents.mapNotNull { doc ->
                    val name = doc.getString("name") ?: return@mapNotNull null
                    Partner(
                        id = doc.id,
                        name = name,
                        phone = doc.getString("phone") ?: "",
                        address = doc.getString("address") ?: "",
                        joinedOn = doc.getString("joinedOn") ?: "2026-12-09",
                        active = doc.getBoolean("active") ?: true,
                        notes = doc.getString("notes") ?: "",
                        photoUri = doc.getString("photoUri") ?: ""
                    )
                }
                VaultRepository.replacePartnersFromRemote(list)
                onRemoteUpdate()
            }
        }

        db.collection("partner_transactions").addSnapshotListener { snap, err ->
            if (err != null) {
                Log.w("FirebaseSync", "partner_transactions listener error", err)
                return@addSnapshotListener
            }
            if (snap != null && !snap.isEmpty) {
                val list = snap.documents.mapNotNull { doc ->
                    val partnerId = doc.getString("partnerId") ?: return@mapNotNull null
                    val typeStr = doc.getString("type") ?: "CONTRIBUTION"
                    PartnerTransaction(
                        id = doc.id,
                        partnerId = partnerId,
                        type = runCatching { PartnerTxType.valueOf(typeStr) }.getOrDefault(PartnerTxType.CONTRIBUTION),
                        amountPaise = doc.getLong("amountPaise") ?: 0L,
                        date = doc.getString("date") ?: "2026-12-09",
                        note = doc.getString("note") ?: ""
                    )
                }
                VaultRepository.replacePartnerTransactionsFromRemote(list)
                onRemoteUpdate()
            }
        }

        db.collection("customers").addSnapshotListener { snap, err ->
            if (err != null) {
                Log.w("FirebaseSync", "customers listener error", err)
                return@addSnapshotListener
            }
            if (snap != null && !snap.isEmpty) {
                val list = snap.documents.mapNotNull { doc ->
                    val name = doc.getString("name") ?: return@mapNotNull null
                    Customer(
                        id = doc.id,
                        partnerId = doc.getString("partnerId") ?: "",
                        name = name,
                        phone = doc.getString("phone") ?: "",
                        address = doc.getString("address") ?: "",
                        guarantorName = doc.getString("guarantorName") ?: "",
                        guarantorPhone = doc.getString("guarantorPhone") ?: "",
                        archived = doc.getBoolean("archived") ?: false,
                        photoUri = doc.getString("photoUri") ?: ""
                    )
                }
                VaultRepository.replaceCustomersFromRemote(list)
                onRemoteUpdate()
            }
        }

        db.collection("loans").addSnapshotListener { snap, _ ->
            if (snap != null && !snap.isEmpty) {
                val list = snap.documents.mapNotNull { doc ->
                    val customerId = doc.getString("customerId") ?: return@mapNotNull null
                    val rawFunding = doc.get("funding") as? List<*>
                    val fundingList = rawFunding?.mapNotNull { item ->
                        val m = item as? Map<*, *> ?: return@mapNotNull null
                        val pid = m["partnerId"] as? String ?: return@mapNotNull null
                        val amt = (m["amountPaise"] as? Number)?.toLong() ?: 0L
                        LoanFunding(pid, amt)
                    } ?: emptyList()

                    Loan(
                        id = doc.id,
                        customerId = customerId,
                        principalPaise = doc.getLong("principalPaise") ?: 0L,
                        ratePercentMonthly = doc.getDouble("ratePercentMonthly") ?: 0.0,
                        tenureMonths = (doc.getLong("tenureMonths") ?: 1L).toInt(),
                        repaymentType = runCatching {
                            RepaymentType.valueOf(doc.getString("repaymentType") ?: "MONTHLY_INTEREST_PRINCIPAL_END")
                        }.getOrDefault(RepaymentType.MONTHLY_INTEREST_PRINCIPAL_END),
                        startDate = doc.getString("startDate") ?: "2026-12-09",
                        status = runCatching {
                            LoanStatus.valueOf(doc.getString("status") ?: "ACTIVE")
                        }.getOrDefault(LoanStatus.ACTIVE),
                        funding = fundingList,
                        guardianName = doc.getString("guardianName") ?: "",
                        guardianPhone = doc.getString("guardianPhone") ?: "",
                        guardianRelation = doc.getString("guardianRelation") ?: ""
                    )
                }
                VaultRepository.replaceLoansFromRemote(list)
                onRemoteUpdate()
            }
        }

        db.collection("installments").addSnapshotListener { snap, _ ->
            if (snap != null && !snap.isEmpty) {
                val list = snap.documents.mapNotNull { doc ->
                    val loanId = doc.getString("loanId") ?: return@mapNotNull null
                    Installment(
                        id = doc.id,
                        loanId = loanId,
                        installmentNo = (doc.getLong("installmentNo") ?: 1L).toInt(),
                        dueDate = doc.getString("dueDate") ?: "2026-12-09",
                        principalDuePaise = doc.getLong("principalDuePaise") ?: 0L,
                        interestDuePaise = doc.getLong("interestDuePaise") ?: 0L,
                        paidPaise = doc.getLong("paidPaise") ?: 0L,
                        status = runCatching {
                            InstallmentStatus.valueOf(doc.getString("status") ?: "PENDING")
                        }.getOrDefault(InstallmentStatus.PENDING)
                    )
                }
                VaultRepository.replaceInstallmentsFromRemote(list)
                onRemoteUpdate()
            }
        }

        db.collection("payments").addSnapshotListener { snap, _ ->
            if (snap != null && !snap.isEmpty) {
                val list = snap.documents.mapNotNull { doc ->
                    val instId = doc.getString("installmentId") ?: return@mapNotNull null
                    Payment(
                        id = doc.id,
                        installmentId = instId,
                        paidOn = doc.getString("paidOn") ?: "2026-12-09",
                        amountPaise = doc.getLong("amountPaise") ?: 0L,
                        mode = runCatching {
                            PaymentMode.valueOf(doc.getString("mode") ?: "UPI")
                        }.getOrDefault(PaymentMode.UPI),
                        note = doc.getString("note") ?: "",
                        reversed = doc.getBoolean("reversed") ?: false
                    )
                }
                VaultRepository.replacePaymentsFromRemote(list)
                onRemoteUpdate()
            }
        }

        db.collection("audit_logs").addSnapshotListener { snap, _ ->
            if (snap != null && !snap.isEmpty) {
                val list = snap.documents.mapNotNull { doc ->
                    val entity = doc.getString("entity") ?: return@mapNotNull null
                    AuditLogEntry(
                        id = doc.id,
                        userEmail = doc.getString("userEmail") ?: "",
                        entity = entity,
                        entityId = doc.getString("entityId") ?: "",
                        action = doc.getString("action") ?: "",
                        oldValue = doc.getString("oldValue"),
                        newValue = doc.getString("newValue"),
                        timestamp = doc.getString("timestamp") ?: ""
                    )
                }.sortedByDescending { it.timestamp }
                VaultRepository.replaceAuditLogsFromRemote(list)
                onRemoteUpdate()
            }
        }
    }

    fun pushAllToCloud(
        partners: List<Partner>,
        transactions: List<PartnerTransaction>,
        customers: List<Customer>,
        loans: List<Loan>,
        installments: List<Installment>,
        payments: List<Payment>,
        auditLogs: List<AuditLogEntry>,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (!isAvailable()) {
            onComplete(false, "Firebase is not initialized.")
            return
        }
        try {
            partners.forEach { savePartner(it) }
            transactions.forEach { savePartnerTransaction(it) }
            customers.forEach { saveCustomer(it) }
            loans.forEach { saveLoan(it) }
            installments.forEach { saveInstallment(it) }
            payments.forEach { savePayment(it) }
            auditLogs.forEach { saveAuditLog(it) }
            logEvent("firebase_sync_pushed")
            onComplete(true, "Synced ${partners.size} partners, ${customers.size} customers, ${loans.size} loans to Firebase (vault-2da66).")
        } catch (e: Throwable) {
            onComplete(false, e.message ?: "Firebase sync failed.")
        }
    }

    fun savePartner(p: Partner) {
        if (!isAvailable()) return
        db().collection("partners").document(p.id).set(
            mapOf(
                "name" to p.name,
                "phone" to p.phone,
                "address" to p.address,
                "joinedOn" to p.joinedOn,
                "active" to p.active,
                "notes" to p.notes,
                "photoUri" to p.photoUri
            )
        )
    }

    fun deletePartner(id: String) {
        if (!isAvailable()) return
        db().collection("partners").document(id).delete()
    }

    fun savePartnerTransaction(tx: PartnerTransaction) {
        if (!isAvailable()) return
        db().collection("partner_transactions").document(tx.id).set(
            mapOf(
                "partnerId" to tx.partnerId,
                "type" to tx.type.name,
                "amountPaise" to tx.amountPaise,
                "date" to tx.date,
                "note" to tx.note
            )
        )
    }

    fun deletePartnerTransaction(id: String) {
        if (!isAvailable()) return
        db().collection("partner_transactions").document(id).delete()
    }

    fun saveCustomer(c: Customer) {
        if (!isAvailable()) return
        db().collection("customers").document(c.id).set(
            mapOf(
                "partnerId" to c.partnerId,
                "name" to c.name,
                "phone" to c.phone,
                "address" to c.address,
                "guarantorName" to c.guarantorName,
                "guarantorPhone" to c.guarantorPhone,
                "archived" to c.archived,
                "photoUri" to c.photoUri
            )
        )
    }

    fun deleteCustomer(id: String) {
        if (!isAvailable()) return
        db().collection("customers").document(id).delete()
    }

    fun saveLoan(l: Loan) {
        if (!isAvailable()) return
        db().collection("loans").document(l.id).set(
            mapOf(
                "customerId" to l.customerId,
                "principalPaise" to l.principalPaise,
                "ratePercentMonthly" to l.ratePercentMonthly,
                "tenureMonths" to l.tenureMonths,
                "repaymentType" to l.repaymentType.name,
                "startDate" to l.startDate,
                "status" to l.status.name,
                "funding" to l.funding.map { mapOf("partnerId" to it.partnerId, "amountPaise" to it.amountPaise) },
                "guardianName" to l.guardianName,
                "guardianPhone" to l.guardianPhone,
                "guardianRelation" to l.guardianRelation
            )
        )
    }

    fun deleteLoan(id: String) {
        if (!isAvailable()) return
        db().collection("loans").document(id).delete()
    }

    fun saveInstallment(i: Installment) {
        if (!isAvailable()) return
        db().collection("installments").document(i.id).set(
            mapOf(
                "loanId" to i.loanId,
                "installmentNo" to i.installmentNo,
                "dueDate" to i.dueDate,
                "principalDuePaise" to i.principalDuePaise,
                "interestDuePaise" to i.interestDuePaise,
                "paidPaise" to i.paidPaise,
                "status" to i.status.name
            )
        )
    }

    fun deleteInstallment(id: String) {
        if (!isAvailable()) return
        db().collection("installments").document(id).delete()
    }

    fun savePayment(p: Payment) {
        if (!isAvailable()) return
        db().collection("payments").document(p.id).set(
            mapOf(
                "installmentId" to p.installmentId,
                "paidOn" to p.paidOn,
                "amountPaise" to p.amountPaise,
                "mode" to p.mode.name,
                "note" to p.note,
                "reversed" to p.reversed
            )
        )
    }

    fun deletePayment(id: String) {
        if (!isAvailable()) return
        db().collection("payments").document(id).delete()
    }

    fun saveAuditLog(entry: AuditLogEntry) {
        if (!isAvailable()) return
        db().collection("audit_logs").document(entry.id).set(
            mapOf(
                "userEmail" to entry.userEmail,
                "entity" to entry.entity,
                "entityId" to entry.entityId,
                "action" to entry.action,
                "oldValue" to entry.oldValue,
                "newValue" to entry.newValue,
                "timestamp" to entry.timestamp
            )
        )
    }
}
