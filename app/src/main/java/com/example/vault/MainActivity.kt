package com.example.vault

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.vault.data.VaultRepository
import com.example.vault.ui.*
import com.example.vault.ui.theme.VaultTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var isDarkTheme by remember { mutableStateOf(false) }
            var isSignedIn by remember { mutableStateOf(false) }
            var isUnlocked by remember { mutableStateOf(false) }

            VaultTheme(darkTheme = isDarkTheme) {
                when {
                    !isSignedIn -> SignInScreen(onSignInSuccess = { email ->
                        VaultRepository.currentUserEmail = email
                        isSignedIn = true
                    })
                    !isUnlocked -> AppLockScreen(onUnlock = { isUnlocked = true })
                    else -> VaultMainApp(
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = { isDarkTheme = !isDarkTheme },
                        onSignOut = {
                            isSignedIn = false
                            isUnlocked = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun VaultMainApp(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onSignOut: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var activePartnerId by remember { mutableStateOf<String?>(null) }
    var activeCustomerId by remember { mutableStateOf<String?>(null) }
    var showNewLoan by remember { mutableStateOf(false) }
    var payInstallmentId by remember { mutableStateOf<String?>(null) }

    Scaffold(
        bottomBar = {
            if (activePartnerId == null && activeCustomerId == null && !showNewLoan && payInstallmentId == null) {
                NavigationBar {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.Dashboard, contentDescription = "Dashboard") },
                        label = { Text("Dashboard") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = "Partners") },
                        label = { Text("Partners") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Default.People, contentDescription = "Customers") },
                        label = { Text("Customers") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        icon = { Icon(Icons.Default.Menu, contentDescription = "More") },
                        label = { Text("More") }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(Modifier.padding(innerPadding)) {
            when {
                payInstallmentId != null -> RecordPaymentScreen(
                    installmentId = payInstallmentId!!,
                    onBack = { payInstallmentId = null },
                    onSaved = { payInstallmentId = null }
                )
                showNewLoan -> NewLoanScreen(
                    onBack = { showNewLoan = false },
                    onCreated = { showNewLoan = false }
                )
                activePartnerId != null -> PartnerProfileScreen(
                    partnerId = activePartnerId!!,
                    onBack = { activePartnerId = null }
                )
                activeCustomerId != null -> CustomerProfileScreen(
                    customerId = activeCustomerId!!,
                    onBack = { activeCustomerId = null },
                    onRecordPayment = { instId -> payInstallmentId = instId }
                )
                selectedTab == 0 -> DashboardScreen(
                    onOpenLoan = { /* Navigate to customer or loan */ },
                    onNewLoan = { showNewLoan = true }
                )
                selectedTab == 1 -> PartnerListScreen(onOpenPartner = { activePartnerId = it })
                selectedTab == 2 -> CustomerListScreen(onOpenCustomer = { activeCustomerId = it })
                selectedTab == 3 -> MoreScreen(
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = onToggleTheme,
                    onSignOut = onSignOut
                )
            }
        }
    }
}
