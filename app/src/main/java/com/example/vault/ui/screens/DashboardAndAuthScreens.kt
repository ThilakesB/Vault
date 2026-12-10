package com.example.vault.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.example.vault.R
import com.example.vault.data.VaultRepository
import com.example.vault.domain.FinanceCalculator
import com.example.vault.domain.InstallmentStatus
import com.example.vault.domain.MoneyFormatter
import com.example.vault.security.BiometricHelper
import com.example.vault.security.VaultSecurityStore
import com.example.vault.ui.components.*
import com.example.vault.ui.theme.*
import java.util.Locale

@Composable
fun AppLockScreen(
    securityStore: VaultSecurityStore,
    onUnlock: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    var isPinConfigured by remember { mutableStateOf(securityStore.isPinConfigured()) }
    var firstPin by remember { mutableStateOf<String?>(null) }
    var enteredPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val biometricAvailable = remember(context, isPinConfigured) {
        isPinConfigured && securityStore.isBiometricEnabled() && BiometricHelper.canAuthenticate(context)
    }

    LaunchedEffect(biometricAvailable) {
        if (biometricAvailable && activity != null) {
            BiometricHelper.authenticate(
                activity = activity,
                onSuccess = onUnlock,
                onError = { /* User chose PIN or cancelled */ }
            )
        }
    }

    fun onDigitPressed(digit: String) {
        if (enteredPin.length >= 4) return
        error = null
        val updated = enteredPin + digit
        enteredPin = updated
        if (updated.length == 4) {
            if (!isPinConfigured) {
                val initial = firstPin
                if (initial == null) {
                    firstPin = updated
                    enteredPin = ""
                } else if (initial == updated) {
                    if (securityStore.savePin(updated)) {
                        isPinConfigured = true
                        onUnlock()
                    } else {
                        error = "Failed to save PIN"
                        firstPin = null
                        enteredPin = ""
                    }
                } else {
                    error = "PINs did not match. Enter new PIN again."
                    firstPin = null
                    enteredPin = ""
                }
            } else {
                if (securityStore.verifyPin(updated)) {
                    onUnlock()
                } else {
                    error = "Incorrect PIN"
                    enteredPin = ""
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Header
        Column {
            Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.vault_logo),
                        contentDescription = "Vault Logo",
                        modifier = Modifier.size(32.dp)
                    )
                    Text("vault.", fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
                }
                Text("LOCKED · P1", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
        }

        // Main Lock Content
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            StitchPageHeader(
                eyebrow = when {
                    !isPinConfigured && firstPin == null -> "FIRST-RUN SETUP (4 DIGITS)"
                    !isPinConfigured && firstPin != null -> "CONFIRM YOUR 4-DIGIT PIN"
                    else -> "SESSION AUTO-LOCKED (5 MIN)"
                },
                title = when {
                    !isPinConfigured && firstPin == null -> "Create PIN"
                    !isPinConfigured && firstPin != null -> "Confirm PIN"
                    else -> "Unlock Vault"
                }
            )

            // Chamfered Fingerprint Card (when configured & supported)
            if (biometricAvailable && activity != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ChamferShape(24.dp))
                        .background(StitchVermilion)
                        .clickable {
                            BiometricHelper.authenticate(
                                activity = activity,
                                onSuccess = onUnlock,
                                onError = { msg -> error = msg }
                            )
                        }
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Fingerprint, contentDescription = "Fingerprint", modifier = Modifier.size(44.dp), tint = StitchInk)
                    Text("Touch Fingerprint Sensor", fontSize = 18.sp, fontWeight = FontWeight.Medium, color = StitchInk)
                    Text("TAP TO UNLOCK →", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StitchInk)
                }
            }

            // Built-in 4-Digit PIN Number Pad (04_app_lock_p1/code.html)
            StitchCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = when {
                            !isPinConfigured && firstPin == null -> "TAP 4 DIGITS TO SET PIN"
                            !isPinConfigured && firstPin != null -> "RE-ENTER 4 DIGITS TO CONFIRM"
                            else -> "OR ENTER 4-DIGIT PIN"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // 4 square PIN indicator dots
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        for (i in 0 until 4) {
                            val filled = i < enteredPin.length
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .background(if (filled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surface)
                                    .border(BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface))
                            )
                        }
                    }

                    error?.let {
                        Text(it, color = StatusRed, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }

                    // 3x4 Number Pad Grid
                    val rows = listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9"),
                        listOf("", "0", "BACK")
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        rows.forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { key ->
                                    when (key) {
                                        "" -> Spacer(Modifier.weight(1f).height(52.dp))
                                        "BACK" -> Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(52.dp)
                                                .clickable {
                                                    if (enteredPin.isNotEmpty()) {
                                                        enteredPin = enteredPin.dropLast(1)
                                                    }
                                                },
                                            shape = RectangleShape,
                                            color = MaterialTheme.colorScheme.background
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace", modifier = Modifier.size(20.dp))
                                            }
                                        }
                                        else -> Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(52.dp)
                                                .clickable { onDigitPressed(key) },
                                            shape = RectangleShape,
                                            color = MaterialTheme.colorScheme.background
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(key, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Footer
        Column {
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "VAULT OWNER MODE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("SCREENSHOTS BLOCKED", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun DashboardScreen(
    onLockClick: () -> Unit,
    onNewLoan: () -> Unit,
    onOpenPartnersTab: () -> Unit,
    onOpenPartner: (String) -> Unit = {},
    onOpenLoansList: () -> Unit,
    onOpenDuesCalendar: () -> Unit,
    onOpenLoanDetail: (String) -> Unit
) {
    val loans by VaultRepository.loans.collectAsState()
    val installments by VaultRepository.installments.collectAsState()
    val payments by VaultRepository.payments.collectAsState()
    val partners by VaultRepository.partners.collectAsState()
    val txs by VaultRepository.partnerTransactions.collectAsState()
    val customers by VaultRepository.customers.collectAsState()
    var showExportDialog by remember { mutableStateOf(false) }

    val summary = remember(loans, installments, payments, partners, txs) {
        VaultRepository.getDashboardSummary()
    }
    val partnerSlices = remember(partners, txs, loans) {
        FinanceCalculator.calculatePartnerShareSlices(
            VaultRepository.getPartnerSummaries().map {
                Triple(it.partner.id, it.partner.name, it.holdingPaise)
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StitchTopBar(onLockClick = onLockClick)

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 1. Page Title with Vermilion Accent Tick + New Loan button
            item {
                StitchPageHeader(
                    eyebrow = "FAMILY LENDING POOL",
                    title = "Dashboard",
                    actionLabel = "New loan",
                    actionIcon = Icons.AutoMirrored.Filled.ArrowForward,
                    onActionClick = onNewLoan
                )
            }

            // 2. Hero Focal Point: Chamfered Vermilion Card (exact paise precision)
            item {
                ChamferedHeroCard(
                    eyebrow = "TOTAL POOLED CAPITAL · ${partners.size} PARTNERS",
                    bigValue = MoneyFormatter.formatPaise(summary.totalPoolPaise, alwaysShowPaise = true),
                    subtitle = "${String.format(Locale.US, "%.0f", summary.utilizationPercent)}% utilization across ${summary.activeLoansCount} active loans.",
                    onClick = onOpenPartnersTab
                )
            }

            item {
                StitchCard(Modifier.fillMaxWidth().clickable { showExportDialog = true }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("EXPORT REPORT", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StitchVermilion)
                            Text("Download 6-sheet Excel (.xlsx) or Loans CSV", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                        Icon(Icons.Default.Download, contentDescription = "Export Report", tint = StitchVermilion)
                    }
                }
            }

            // 3. Secondary Capital Split: Lent Out (Mist) & Available (Surface)
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StitchCard(
                        modifier = Modifier.weight(1f).clickable(onClick = onOpenLoansList),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        hasBorder = false
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("LENT OUT", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            Column {
                                Text(MoneyFormatter.formatPaise(summary.totalLentPaise), fontSize = 20.sp, fontWeight = FontWeight.Medium)
                                Text("${summary.activeLoansCount} active", fontSize = 12.sp)
                            }
                        }
                    }
                    StitchCard(
                        modifier = Modifier.weight(1f).clickable(onClick = onOpenPartnersTab),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("AVAILABLE", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Column {
                                Text(MoneyFormatter.formatPaise(summary.availableToLendPaise), fontSize = 20.sp, fontWeight = FontWeight.Medium)
                                Text("Ready to lend", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // 4. Interest Summary & Loan Counts
            item {
                StitchCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("INTEREST THIS MONTH", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${summary.closedLoansCount} CLOSED · ${summary.overdueLoansCount} OVERDUE", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text("EARNED", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(MoneyFormatter.formatPaise(summary.interestEarnedPaise), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = StatusGreen)
                            }
                            Column(Modifier.weight(1f)) {
                                Text("EXPECTED", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(MoneyFormatter.formatPaise(summary.interestExpectedPaise), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                            Column(Modifier.weight(1f)) {
                                Text("OVERDUE", fontSize = 11.sp, color = StatusRed)
                                Text(MoneyFormatter.formatPaise(summary.overduePaise), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = StatusRed)
                            }
                        }
                    }
                }
            }

            // 5. Overall Partner Share Pie Chart (formula: Partner Holding / Total Pool * 100 in paise)
            item {
                PartnerSharePieChart(
                    slices = partnerSlices,
                    totalPoolPaise = summary.totalPoolPaise,
                    onPartnerClick = onOpenPartner
                )
            }

            // 6. Today's Dues & Overdue List
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("TODAY'S DUES & OVERDUE", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "VIEW ALL →",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable(onClick = onOpenDuesCalendar)
                    )
                }
            }

            if (summary.dueInstallments.isEmpty()) {
                item {
                    StitchCard(Modifier.fillMaxWidth()) {
                        Text("No pending dues.", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
                    }
                }
            } else {
                item {
                    StitchCard(Modifier.fillMaxWidth()) {
                        summary.dueInstallments.take(5).forEachIndexed { index, inst ->
                            val loan = loans.find { it.id == inst.loanId }
                            val customer = customers.find { it.id == loan?.customerId }
                            val partnerNames = loan?.funding?.mapNotNull { f ->
                                partners.find { it.id == f.partnerId }?.name
                            }?.joinToString(" + ") ?: "Pool"
                            val statusColor = if (inst.status == InstallmentStatus.OVERDUE) StatusRed else StatusAmber
                            val statusTag = if (inst.status == InstallmentStatus.OVERDUE) "OVERDUE" else "DUE ${inst.dueDate}"

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenLoanDetail(inst.loanId) }
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(customer?.name ?: "Loan #${inst.loanId}", fontSize = 18.sp, fontWeight = FontWeight.Medium)
                                    Text("$statusTag · VIA ${partnerNames.uppercase()}", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = statusColor)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(MoneyFormatter.formatPaise(inst.remainingPaise), fontSize = 18.sp, fontWeight = FontWeight.Medium)
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            }
                            if (index < summary.dueInstallments.take(5).lastIndex) {
                                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExportDialog) {
        ExportReportDialog(onDismiss = { showExportDialog = false })
    }
}
