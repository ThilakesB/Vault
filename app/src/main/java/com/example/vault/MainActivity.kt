package com.example.vault

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.vault.data.FirebaseSync
import com.example.vault.data.VaultRepository
import com.example.vault.security.AutoLockPolicy
import com.example.vault.security.VaultSecurityStore
import com.example.vault.ui.components.StitchBottomBar
import com.example.vault.ui.screens.*
import com.example.vault.ui.theme.VaultTheme

private sealed interface VaultRoute {
    data object MainTabs : VaultRoute
    data class PartnerProfile(val partnerId: String) : VaultRoute
    data class AddEditPartner(val partnerId: String? = null) : VaultRoute
    data class CustomerProfile(val customerId: String) : VaultRoute
    data class AddEditCustomer(val customerId: String? = null, val preselectedPartnerId: String? = null) : VaultRoute
    data object LoansList : VaultRoute
    data class LoanDetail(val loanId: String) : VaultRoute
    data class NewLoan(val preselectedCustomerId: String? = null) : VaultRoute
    data class RecordPayment(val installmentId: String) : VaultRoute
    data object DuesCalendar : VaultRoute
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // SRS 10.1: Disable screenshots and recents previews on money screens
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        enableEdgeToEdge()
        VaultRepository.initialize(applicationContext)
        FirebaseSync.initialize(applicationContext)
        val securityStore = VaultSecurityStore(this)

        setContent {
            var isDarkTheme by remember { mutableStateOf(false) }
            var isUnlocked by remember { mutableStateOf(false) }
            var lastBackgroundAtMs by remember { mutableLongStateOf(0L) }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_STOP -> {
                            lastBackgroundAtMs = System.currentTimeMillis()
                        }
                        Lifecycle.Event.ON_START -> {
                            if (AutoLockPolicy.shouldAutoLock(lastBackgroundAtMs, System.currentTimeMillis())) {
                                isUnlocked = false
                            }
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            VaultTheme(darkTheme = isDarkTheme) {
                if (!isUnlocked) {
                    AppLockScreen(
                        securityStore = securityStore,
                        onUnlock = {
                            lastBackgroundAtMs = 0L
                            isUnlocked = true
                        }
                    )
                } else {
                    VaultMainApp(
                        isDarkTheme = isDarkTheme,
                        securityStore = securityStore,
                        onToggleTheme = { isDarkTheme = !isDarkTheme },
                        onLockApp = { isUnlocked = false }
                    )
                }
            }
        }
    }
}

@Composable
fun VaultMainApp(
    isDarkTheme: Boolean,
    securityStore: VaultSecurityStore,
    onToggleTheme: () -> Unit,
    onLockApp: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val backStack = remember { mutableStateListOf<VaultRoute>(VaultRoute.MainTabs) }
    val currentRoute = backStack.lastOrNull() ?: VaultRoute.MainTabs

    fun push(route: VaultRoute) { backStack.add(route) }
    fun pop() { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }

    BackHandler(enabled = backStack.size > 1 || selectedTab != 0) {
        if (backStack.size > 1) {
            pop()
        } else {
            selectedTab = 0
        }
    }

    Scaffold(
        bottomBar = {
            if (currentRoute is VaultRoute.MainTabs) {
                StitchBottomBar(selectedTab = selectedTab, onSelectTab = { selectedTab = it })
            }
        }
    ) { innerPadding ->
        Box(Modifier.padding(bottom = innerPadding.calculateBottomPadding())) {
            when (currentRoute) {
                VaultRoute.MainTabs -> when (selectedTab) {
                    0 -> DashboardScreen(
                        onLockClick = onLockApp,
                        onNewLoan = { push(VaultRoute.NewLoan()) },
                        onOpenPartnersTab = { selectedTab = 1 },
                        onOpenPartner = { push(VaultRoute.PartnerProfile(it)) },
                        onOpenLoansList = { push(VaultRoute.LoansList) },
                        onOpenDuesCalendar = { push(VaultRoute.DuesCalendar) },
                        onOpenLoanDetail = { push(VaultRoute.LoanDetail(it)) }
                    )
                    1 -> PartnerListScreen(
                        onLockClick = onLockApp,
                        onOpenPartner = { push(VaultRoute.PartnerProfile(it)) },
                        onAddPartner = { push(VaultRoute.AddEditPartner()) }
                    )
                    2 -> CustomerListScreen(
                        onLockClick = onLockApp,
                        onOpenCustomer = { push(VaultRoute.CustomerProfile(it)) },
                        onAddCustomer = { push(VaultRoute.AddEditCustomer()) }
                    )
                    else -> MoreScreen(
                        isDarkTheme = isDarkTheme,
                        securityStore = securityStore,
                        onToggleTheme = onToggleTheme,
                        onLockClick = onLockApp,
                        onOpenLoansList = { push(VaultRoute.LoansList) },
                        onOpenDuesCalendar = { push(VaultRoute.DuesCalendar) }
                    )
                }
                is VaultRoute.PartnerProfile -> PartnerProfileScreen(
                    partnerId = currentRoute.partnerId,
                    onBack = ::pop,
                    onEditPartner = { push(VaultRoute.AddEditPartner(it)) },
                    onOpenCustomer = { push(VaultRoute.CustomerProfile(it)) },
                    onAddCustomerForPartner = { pid -> push(VaultRoute.AddEditCustomer(customerId = null, preselectedPartnerId = pid)) }
                )
                is VaultRoute.AddEditPartner -> AddEditPartnerScreen(
                    partnerId = currentRoute.partnerId,
                    onBack = ::pop,
                    onSaved = ::pop
                )
                is VaultRoute.CustomerProfile -> CustomerProfileScreen(
                    customerId = currentRoute.customerId,
                    onBack = ::pop,
                    onEditCustomer = { push(VaultRoute.AddEditCustomer(it)) },
                    onNewLoanForCustomer = { push(VaultRoute.NewLoan(it)) },
                    onOpenLoanDetail = { push(VaultRoute.LoanDetail(it)) },
                    onRecordPayment = { push(VaultRoute.RecordPayment(it)) }
                )
                is VaultRoute.AddEditCustomer -> AddEditCustomerScreen(
                    customerId = currentRoute.customerId,
                    preselectedPartnerId = currentRoute.preselectedPartnerId,
                    onBack = ::pop,
                    onSaved = ::pop
                )
                VaultRoute.LoansList -> LoansListScreen(
                    onBack = ::pop,
                    onOpenLoan = { push(VaultRoute.LoanDetail(it)) },
                    onNewLoan = { push(VaultRoute.NewLoan()) }
                )
                is VaultRoute.LoanDetail -> LoanDetailScreen(
                    loanId = currentRoute.loanId,
                    onBack = ::pop,
                    onOpenCustomer = { push(VaultRoute.CustomerProfile(it)) },
                    onRecordPayment = { push(VaultRoute.RecordPayment(it)) }
                )
                is VaultRoute.NewLoan -> NewLoanScreen(
                    preselectedCustomerId = currentRoute.preselectedCustomerId,
                    onAddCustomerForPartner = { pid -> push(VaultRoute.AddEditCustomer(customerId = null, preselectedPartnerId = pid)) },
                    onBack = ::pop,
                    onCreated = ::pop
                )
                is VaultRoute.RecordPayment -> RecordPaymentScreen(
                    installmentId = currentRoute.installmentId,
                    onBack = ::pop,
                    onSaved = ::pop
                )
                VaultRoute.DuesCalendar -> DuesCalendarScreen(
                    onBack = ::pop,
                    onOpenLoan = { push(VaultRoute.LoanDetail(it)) }
                )
            }
        }
    }
}
