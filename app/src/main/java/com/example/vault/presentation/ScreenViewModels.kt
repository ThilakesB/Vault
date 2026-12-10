package com.example.vault.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vault.data.AuditLogEntry
import com.example.vault.data.Customer
import com.example.vault.data.Installment
import com.example.vault.data.Loan
import com.example.vault.data.Partner
import com.example.vault.data.PartnerTransaction
import com.example.vault.data.Payment
import com.example.vault.data.DashboardSummary
import com.example.vault.data.VaultRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class VaultScreenData(
    val partners: List<Partner> = emptyList(),
    val partnerTransactions: List<PartnerTransaction> = emptyList(),
    val customers: List<Customer> = emptyList(),
    val loans: List<Loan> = emptyList(),
    val installments: List<Installment> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val auditLogs: List<AuditLogEntry> = emptyList()
)

data class DashboardUiState(
    val data: VaultScreenData = VaultScreenData(),
    val summary: DashboardSummary? = null
)

data class PartnersUiState(val data: VaultScreenData = VaultScreenData())
data class CustomersUiState(val data: VaultScreenData = VaultScreenData())
data class LoansUiState(val data: VaultScreenData = VaultScreenData())
data class PaymentsUiState(val data: VaultScreenData = VaultScreenData())
data class MoreUiState(val data: VaultScreenData = VaultScreenData())

sealed interface DashboardUiEvent {
    data object Refresh : DashboardUiEvent
}

sealed interface PartnersUiEvent {
    data object Refresh : PartnersUiEvent
}

sealed interface CustomersUiEvent {
    data object Refresh : CustomersUiEvent
}

sealed interface LoansUiEvent {
    data object Refresh : LoansUiEvent
}

sealed interface PaymentsUiEvent {
    data object Refresh : PaymentsUiEvent
}

sealed interface MoreUiEvent {
    data object Refresh : MoreUiEvent
}

private data class CoreData(
    val partners: List<Partner>,
    val partnerTransactions: List<PartnerTransaction>,
    val customers: List<Customer>,
    val loans: List<Loan>
)

private data class RemainingData(
    val installments: List<Installment>,
    val payments: List<Payment>,
    val auditLogs: List<AuditLogEntry>
)

abstract class VaultScreenViewModel : ViewModel() {
    protected val data: StateFlow<VaultScreenData> = combine(
        combine(
            VaultRepository.partners,
            VaultRepository.partnerTransactions,
            VaultRepository.customers,
            VaultRepository.loans
        ) { partners, transactions, customers, loans ->
            CoreData(partners, transactions, customers, loans)
        },
        combine(
            VaultRepository.installments,
            VaultRepository.payments,
            VaultRepository.auditLogs
        ) { installments, payments, auditLogs ->
            RemainingData(installments, payments, auditLogs)
        }
    ) { core, remaining ->
        VaultScreenData(
            partners = core.partners,
            partnerTransactions = core.partnerTransactions,
            customers = core.customers,
            loans = core.loans,
            installments = remaining.installments,
            payments = remaining.payments,
            auditLogs = remaining.auditLogs
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = VaultScreenData()
    )
}

class DashboardViewModel : VaultScreenViewModel() {
    val uiState: StateFlow<DashboardUiState> = data.map { snapshot ->
        DashboardUiState(snapshot, VaultRepository.getDashboardSummary())
    }.stateIn(viewModelScope, SharingStarted.Eagerly, DashboardUiState())

    fun onEvent(event: DashboardUiEvent) {
        when (event) {
            DashboardUiEvent.Refresh -> Unit
        }
    }
}

class PartnersViewModel : VaultScreenViewModel() {
    val uiState: StateFlow<PartnersUiState> =
        data.map(::PartnersUiState).stateIn(viewModelScope, SharingStarted.Eagerly, PartnersUiState())

    fun onEvent(event: PartnersUiEvent) {
        when (event) {
            PartnersUiEvent.Refresh -> Unit
        }
    }
}

class CustomersViewModel : VaultScreenViewModel() {
    val uiState: StateFlow<CustomersUiState> =
        data.map(::CustomersUiState).stateIn(viewModelScope, SharingStarted.Eagerly, CustomersUiState())

    fun onEvent(event: CustomersUiEvent) {
        when (event) {
            CustomersUiEvent.Refresh -> Unit
        }
    }
}

class LoansViewModel : VaultScreenViewModel() {
    val uiState: StateFlow<LoansUiState> =
        data.map(::LoansUiState).stateIn(viewModelScope, SharingStarted.Eagerly, LoansUiState())

    fun onEvent(event: LoansUiEvent) {
        when (event) {
            LoansUiEvent.Refresh -> Unit
        }
    }
}

class PaymentsViewModel : VaultScreenViewModel() {
    val uiState: StateFlow<PaymentsUiState> =
        data.map(::PaymentsUiState).stateIn(viewModelScope, SharingStarted.Eagerly, PaymentsUiState())

    fun onEvent(event: PaymentsUiEvent) {
        when (event) {
            PaymentsUiEvent.Refresh -> Unit
        }
    }
}

class MoreViewModel : VaultScreenViewModel() {
    val uiState: StateFlow<MoreUiState> =
        data.map(::MoreUiState).stateIn(viewModelScope, SharingStarted.Eagerly, MoreUiState())

    fun onEvent(event: MoreUiEvent) {
        when (event) {
            MoreUiEvent.Refresh -> Unit
        }
    }
}
