package com.example.vault.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vault.data.*
import com.example.vault.domain.*
import com.example.vault.ui.theme.*
import java.util.Locale

@Composable
private fun StitchCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RectangleShape,
        color = containerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(content = content)
    }
}

@Composable
fun SignInScreen(onSignInSuccess: (String) -> Unit) {
    var email by remember { mutableStateOf("owner@vaultfinance.in") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(StitchVermilion),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.AccountBalance, contentDescription = null, tint = StitchInk)
        }
        Spacer(Modifier.height(20.dp))
        Text("VAULT", fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text("PARTNER FINANCE MANAGER • OWNER ACCESS", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.sp)
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(
            value = email,
            onValueChange = { email = it; error = null },
            label = { Text("Whitelisted Google Email") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RectangleShape
        )
        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = StatusRed, fontSize = 14.sp)
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = {
                if (email.trim().equals("owner@vaultfinance.in", ignoreCase = true)) {
                    onSignInSuccess(email.trim())
                } else {
                    error = "Access Denied: Email is not on the owner whitelist."
                }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RectangleShape
        ) {
            Text("SIGN IN WITH GOOGLE", fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
    }
}

@Composable
fun AppLockScreen(onUnlock: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start
    ) {
        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(48.dp), tint = StitchVermilion)
        Spacer(Modifier.height(16.dp))
        Text("VAULT LOCKED", fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Text("Enter 4-digit PIN (default 1234)", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = pin,
            onValueChange = { if (it.length <= 4) pin = it; error = null },
            label = { Text("4-Digit PIN") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RectangleShape
        )
        error?.let { Text(it, color = StatusRed, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp)) }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = {
                if (pin == "1234") onUnlock() else error = "Incorrect PIN"
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RectangleShape
        ) {
            Text("UNLOCK VAULT", fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
    }
}

@Composable
fun DashboardScreen(
    onOpenLoan: (String) -> Unit,
    onNewLoan: () -> Unit
) {
    val loans by VaultRepository.loans.collectAsState()
    val installments by VaultRepository.installments.collectAsState()
    val payments by VaultRepository.payments.collectAsState()
    val partners by VaultRepository.partners.collectAsState()

    val summary = remember(loans, installments, payments, partners) {
        VaultRepository.getDashboardSummary()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("VAULT", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = StitchVermilion, letterSpacing = 1.5.sp)
                    Text("Owner Dashboard", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onNewLoan,
                    shape = RectangleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = StitchVermilion, contentColor = StitchInk)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("NEW LOAN", fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("TOTAL POOL", MoneyFormatter.formatPaise(summary.totalPoolPaise), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                StatCard("TOTAL LENT", MoneyFormatter.formatPaise(summary.totalLentPaise), StatusAmber, Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("AVAILABLE", MoneyFormatter.formatPaise(summary.availableToLendPaise), StatusGreen, Modifier.weight(1f))
                StatCard("UTILIZATION", String.format(Locale.US, "%.1f%%", summary.utilizationPercent), MaterialTheme.colorScheme.onSurfaceVariant, Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("INTEREST EARNED", MoneyFormatter.formatPaise(summary.interestEarnedPaise), StatusGreen, Modifier.weight(1f))
                StatCard("OVERDUE", MoneyFormatter.formatPaise(summary.overduePaise), StatusRed, Modifier.weight(1f))
            }
        }
        item {
            StitchCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${summary.activeLoansCount}", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("ACTIVE", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.sp)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${summary.closedLoansCount}", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = StatusGreen)
                        Text("CLOSED", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.sp)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${summary.overdueLoansCount}", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = StatusRed)
                        Text("OVERDUE", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.sp)
                    }
                }
            }
        }
        item {
            Text("DUES & OVERDUE", fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        }
        if (summary.dueInstallments.isEmpty()) {
            item { Text("No pending dues.", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(summary.dueInstallments) { inst ->
                val color = if (inst.status == InstallmentStatus.OVERDUE) StatusRed else StatusAmber
                StitchCard(modifier = Modifier.fillMaxWidth().clickable { onOpenLoan(inst.loanId) }) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("Installment #${inst.installmentNo} • ${inst.dueDate}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text("Status: ${inst.status.name}", fontSize = 13.sp, color = color, fontWeight = FontWeight.Bold)
                        }
                        Text(MoneyFormatter.formatPaise(inst.remainingPaise), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = color)
                    }
                }
            }
        }
    }
}

@Composable
fun StatCard(label: String, value: String, accentColor: Color, modifier: Modifier = Modifier) {
    StitchCard(modifier = modifier) {
        Column(Modifier.padding(16.dp)) {
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = accentColor)
            Spacer(Modifier.height(4.dp))
            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun PartnerListScreen(onOpenPartner: (String) -> Unit) {
    val partners by VaultRepository.partners.collectAsState()
    val txs by VaultRepository.partnerTransactions.collectAsState()
    val loans by VaultRepository.loans.collectAsState()
    var search by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }

    val summaries = remember(partners, txs, loans, search) {
        VaultRepository.getPartnerSummaries().filter {
            it.partner.name.contains(search, ignoreCase = true)
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Partners (${summaries.size})", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Button(
                onClick = { showAddDialog = true },
                shape = RectangleShape,
                colors = ButtonDefaults.buttonColors(containerColor = StitchVermilion, contentColor = StitchInk)
            ) { Text("+ ADD", fontWeight = FontWeight.Bold) }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Search partner by name") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RectangleShape
        )
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(summaries) { item ->
                StitchCard(Modifier.fillMaxWidth().clickable { onOpenPartner(item.partner.id) }) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text(item.partner.name, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("Share: ${String.format(Locale.US, "%.1f%%", item.sharePercent)} • ${item.customerCount} customers", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(MoneyFormatter.formatPaise(item.availableBalancePaise), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = StatusGreen)
                            Text("AVAILABLE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var amountRupees by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            shape = RectangleShape,
            title = { Text("Add Partner") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, shape = RectangleShape)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, shape = RectangleShape)
                    OutlinedTextField(value = amountRupees, onValueChange = { amountRupees = it }, label = { Text("Initial Contribution (₹)") }, shape = RectangleShape)
                }
            },
            confirmButton = {
                Button(shape = RectangleShape, onClick = {
                    val rupees = amountRupees.toLongOrNull() ?: 0L
                    if (name.isNotBlank()) {
                        VaultRepository.addPartner(name.trim(), phone.trim(), "", MoneyFormatter.rupeesToPaise(rupees))
                        showAddDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun PartnerProfileScreen(partnerId: String, onBack: () -> Unit) {
    val summary = VaultRepository.getPartnerSummaries().find { it.partner.id == partnerId }
    if (summary == null) {
        Text("Partner not found")
        return
    }
    var showTxDialog by remember { mutableStateOf(false) }
    var txError by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text(summary.partner.name, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("HOLDING", MoneyFormatter.formatPaise(summary.holdingPaise), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
            StatCard("SHARE %", String.format(Locale.US, "%.1f%%", summary.sharePercent), MaterialTheme.colorScheme.onSurfaceVariant, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("LENT OUT", MoneyFormatter.formatPaise(summary.lentOutPaise), StatusAmber, Modifier.weight(1f))
            StatCard("AVAILABLE", MoneyFormatter.formatPaise(summary.availableBalancePaise), StatusGreen, Modifier.weight(1f))
        }
        Button(onClick = { showTxDialog = true }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RectangleShape) {
            Text("RECORD CONTRIBUTION / WITHDRAWAL", fontWeight = FontWeight.Bold)
        }
    }

    if (showTxDialog) {
        var amountRupees by remember { mutableStateOf("") }
        var isWithdrawal by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showTxDialog = false },
            shape = RectangleShape,
            title = { Text("Partner Transaction") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isWithdrawal, onCheckedChange = { isWithdrawal = it })
                        Text("Withdrawal (unchecked = Contribution)")
                    }
                    OutlinedTextField(value = amountRupees, onValueChange = { amountRupees = it }, label = { Text("Amount (₹)") }, shape = RectangleShape)
                    txError?.let { Text(it, color = StatusRed, fontSize = 14.sp) }
                }
            },
            confirmButton = {
                Button(shape = RectangleShape, onClick = {
                    val paise = MoneyFormatter.rupeesToPaise(amountRupees.toLongOrNull() ?: 0L)
                    val res = VaultRepository.recordPartnerTransaction(
                        partnerId,
                        if (isWithdrawal) PartnerTxType.WITHDRAWAL else PartnerTxType.CONTRIBUTION,
                        paise,
                        "2026-12-09",
                        "Manual entry"
                    )
                    res.onSuccess { showTxDialog = false; txError = null }
                        .onFailure { txError = it.message }
                }) { Text("Submit") }
            },
            dismissButton = { TextButton(onClick = { showTxDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun CustomerListScreen(onOpenCustomer: (String) -> Unit) {
    val customers by VaultRepository.customers.collectAsState()
    var search by remember { mutableStateOf("") }
    var showAdd by remember { mutableStateOf(false) }

    val filtered = customers.filter {
        it.name.contains(search, ignoreCase = true) || it.phone.contains(search)
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Customers (${filtered.size})", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Button(
                onClick = { showAdd = true },
                shape = RectangleShape,
                colors = ButtonDefaults.buttonColors(containerColor = StitchVermilion, contentColor = StitchInk)
            ) { Text("+ ADD", fontWeight = FontWeight.Bold) }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Search by name or phone") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RectangleShape
        )
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(filtered) { c ->
                StitchCard(Modifier.fillMaxWidth().clickable { onOpenCustomer(c.id) }) {
                    Column(Modifier.padding(16.dp)) {
                        Text(c.name, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("${c.phone} • ${c.address}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var address by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            shape = RectangleShape,
            title = { Text("Add Customer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, shape = RectangleShape)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, shape = RectangleShape)
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, shape = RectangleShape)
                }
            },
            confirmButton = {
                Button(shape = RectangleShape, onClick = {
                    if (name.isNotBlank()) {
                        VaultRepository.addCustomer(name.trim(), phone.trim(), address.trim(), "")
                        showAdd = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun CustomerProfileScreen(
    customerId: String,
    onBack: () -> Unit,
    onRecordPayment: (String) -> Unit
) {
    val customer = VaultRepository.customers.collectAsState().value.find { it.id == customerId }
    val loans = VaultRepository.loans.collectAsState().value.filter { it.customerId == customerId }
    val installments = VaultRepository.installments.collectAsState().value

    if (customer == null) {
        Text("Customer not found")
        return
    }

    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Column {
                    Text(customer.name, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(customer.phone, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        items(loans) { loan ->
            StitchCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Loan ${MoneyFormatter.formatPaise(loan.principalPaise)} @ ${loan.ratePercentMonthly}%/mo", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Tenure: ${loan.tenureMonths} months • ${loan.repaymentType.name}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val loanInsts = installments.filter { it.loanId == loan.id }
                    loanInsts.take(4).forEach { inst ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("#${inst.installmentNo} (${inst.dueDate}) - ${inst.status.name}", fontSize = 14.sp)
                            if (inst.status != InstallmentStatus.PAID) {
                                TextButton(onClick = { onRecordPayment(inst.id) }) { Text("PAY", color = StitchVermilion, fontWeight = FontWeight.Bold) }
                            } else {
                                Text("PAID", color = StatusGreen, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NewLoanScreen(onBack: () -> Unit, onCreated: () -> Unit) {
    val customers by VaultRepository.customers.collectAsState()
    val partnerSummaries = VaultRepository.getPartnerSummaries()

    val selectedCustomerId = customers.firstOrNull()?.id ?: ""
    val selectedPartnerId = partnerSummaries.firstOrNull()?.partner?.id ?: ""
    var principalRupees by remember { mutableStateOf("50000") }
    var ratePercent by remember { mutableStateOf("2.0") }
    var tenureMonths by remember { mutableStateOf("10") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text("Create New Loan", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        OutlinedTextField(value = principalRupees, onValueChange = { principalRupees = it; error = null }, label = { Text("Principal (₹)") }, modifier = Modifier.fillMaxWidth(), shape = RectangleShape)
        OutlinedTextField(value = ratePercent, onValueChange = { ratePercent = it }, label = { Text("Monthly Interest Rate (%)") }, modifier = Modifier.fillMaxWidth(), shape = RectangleShape)
        OutlinedTextField(value = tenureMonths, onValueChange = { tenureMonths = it }, label = { Text("Tenure (Months)") }, modifier = Modifier.fillMaxWidth(), shape = RectangleShape)
        error?.let { Text(it, color = StatusRed, fontSize = 14.sp) }
        Button(
            onClick = {
                val p = MoneyFormatter.rupeesToPaise(principalRupees.toLongOrNull() ?: 0L)
                val r = ratePercent.toDoubleOrNull() ?: 0.0
                val n = tenureMonths.toIntOrNull() ?: 0
                val res = VaultRepository.createLoan(
                    customerId = selectedCustomerId,
                    partnerId = selectedPartnerId,
                    principalPaise = p,
                    ratePercentMonthly = r,
                    tenureMonths = n,
                    startDate = "2026-12-09",
                    repaymentType = RepaymentType.MONTHLY_INTEREST_PRINCIPAL_END
                )
                res.onSuccess { onCreated() }.onFailure { error = it.message }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RectangleShape
        ) {
            Text("CREATE LOAN & SCHEDULE", fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun RecordPaymentScreen(installmentId: String, onBack: () -> Unit, onSaved: () -> Unit) {
    val inst = VaultRepository.installments.collectAsState().value.find { it.id == installmentId }
    var amountRupees by remember { mutableStateOf(((inst?.remainingPaise ?: 0L) / 100L).toString()) }
    var note by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text("Record Payment", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        if (inst != null) {
            Text("Remaining Due: ${MoneyFormatter.formatPaise(inst.remainingPaise)}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = StatusAmber)
        }
        OutlinedTextField(value = amountRupees, onValueChange = { amountRupees = it }, label = { Text("Amount (₹)") }, modifier = Modifier.fillMaxWidth(), shape = RectangleShape)
        OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth(), shape = RectangleShape)
        Button(
            onClick = {
                val paise = MoneyFormatter.rupeesToPaise(amountRupees.toLongOrNull() ?: 0L)
                VaultRepository.recordPayment(installmentId, paise, "2026-12-09", PaymentMode.UPI, note)
                onSaved()
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RectangleShape
        ) {
            Text("SAVE PAYMENT", fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun MoreScreen(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onSignOut: () -> Unit
) {
    val auditLogs by VaultRepository.auditLogs.collectAsState()
    var backupPreview by remember { mutableStateOf<String?>(null) }

    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("More & Settings", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
        item {
            StitchCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Dark Theme", fontSize = 16.sp)
                        Switch(checked = isDarkTheme, onCheckedChange = { onToggleTheme() })
                    }
                    Button(onClick = { backupPreview = VaultRepository.exportBackupJson() }, modifier = Modifier.fillMaxWidth(), shape = RectangleShape) {
                        Text("EXPORT BACKUP JSON", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth(), shape = RectangleShape) {
                        Text("SIGN OUT", color = StatusRed, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        backupPreview?.let { json ->
            item {
                StitchCard(Modifier.fillMaxWidth()) {
                    Text(json, modifier = Modifier.padding(12.dp), fontSize = 12.sp)
                }
            }
        }
        item { Text("AUDIT LOG (${auditLogs.size})", fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(auditLogs) { log ->
            StitchCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("${log.action.uppercase()} • ${log.entity}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("${log.newValue ?: ""} (${log.timestamp})", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
