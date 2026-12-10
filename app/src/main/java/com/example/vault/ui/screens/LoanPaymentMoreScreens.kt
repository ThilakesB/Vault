package com.example.vault.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vault.data.VaultRepository
import com.example.vault.domain.*
import com.example.vault.security.VaultSecurityStore
import com.example.vault.ui.components.*
import com.example.vault.ui.theme.*

@Composable
fun LoansListScreen(
    onBack: () -> Unit,
    onOpenLoan: (String) -> Unit,
    onNewLoan: () -> Unit
) {
    val loans by VaultRepository.loans.collectAsState()
    val customers by VaultRepository.customers.collectAsState()

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StitchSubHeader(backLabel = "Back", metaText = "LOANS · P1", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StitchPageHeader(
                    eyebrow = "${loans.size} LOANS",
                    title = "Loans",
                    actionLabel = "New loan",
                    actionIcon = Icons.Default.Add,
                    onActionClick = onNewLoan
                )
            }
            items(loans) { loan ->
                val customer = customers.find { it.id == loan.customerId }
                val statusColor = when (loan.status) {
                    LoanStatus.ACTIVE -> StitchVermilion
                    LoanStatus.CLOSED -> StatusGreen
                    LoanStatus.DEFAULTED -> StatusRed
                }
                StitchCard(Modifier.fillMaxWidth().clickable { onOpenLoan(loan.id) }) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text(customer?.name ?: "Customer", fontSize = 18.sp, fontWeight = FontWeight.Medium)
                            Text("${loan.ratePercentMonthly}%/MO · ${loan.tenureMonths} MO · ${loan.status.name}", fontSize = 11.sp, color = statusColor, fontWeight = FontWeight.Bold)
                        }
                        Text("${MoneyFormatter.formatPaise(loan.principalPaise)} →", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun LoanDetailScreen(
    loanId: String,
    onBack: () -> Unit,
    onOpenCustomer: (String) -> Unit,
    onRecordPayment: (String) -> Unit
) {
    val loans by VaultRepository.loans.collectAsState()
    val installments by VaultRepository.installments.collectAsState()
    val payments by VaultRepository.payments.collectAsState()
    val customers by VaultRepository.customers.collectAsState()
    val partners by VaultRepository.partners.collectAsState()

    val loan = loans.find { it.id == loanId }
    if (loan == null) {
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            StitchSubHeader("Loans", "NOT FOUND", onBack)
            Text("Loan not found or deleted.", modifier = Modifier.padding(top = 20.dp))
        }
        return
    }

    val customer = customers.find { it.id == loan.customerId }
    val loanInsts = installments.filter { it.loanId == loanId }
    val paidCount = loanInsts.count { it.status == InstallmentStatus.PAID }
    val progress = if (loanInsts.isNotEmpty()) paidCount.toFloat() / loanInsts.size.toFloat() else 0f
    val fundingDesc = loan.funding.joinToString(" · ") { f ->
        val pName = partners.find { it.id == f.partnerId }?.name ?: f.partnerId
        "$pName (${MoneyFormatter.formatPaise(f.amountPaise)})"
    }
    var actionMessage by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showEditLoanDialog by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StitchSubHeader(
            backLabel = "Loans",
            metaText = "${loan.status.name} · P1",
            onBack = onBack,
            trailingAction = {
                Row {
                    IconButton(onClick = { showEditLoanDialog = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Loan Terms")
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Loan", tint = StatusRed)
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                ChamferedHeroCard(
                    eyebrow = "PRINCIPAL · ${customer?.name?.uppercase() ?: "CUSTOMER"}",
                    bigValue = MoneyFormatter.formatPaise(loan.principalPaise),
                    progressFraction = progress,
                    progressFooterLeft = "$paidCount OF ${loanInsts.size} INSTALLMENTS PAID",
                    progressFooterRight = "${loan.ratePercentMonthly}% / MO",
                    onClick = { customer?.let { onOpenCustomer(it.id) } }
                )
            }
            item {
                StitchCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("FUNDING SPLIT", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(fundingDesc, fontSize = 15.sp)
                    }
                }
            }
            if (loan.guardianName.isNotBlank() || loan.guardianPhone.isNotBlank()) {
                item {
                    StitchCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("LOAN GUARDIAN (RESPONSIBLE PERSON)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = buildString {
                                        append(loan.guardianName.ifBlank { "Guardian" })
                                        if (loan.guardianRelation.isNotBlank()) append(" (${loan.guardianRelation})")
                                    },
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                if (loan.guardianPhone.isNotBlank()) {
                                    PhoneClickRow(label = "Guardian", phoneNumber = loan.guardianPhone)
                                }
                            }
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = StatusGreen)
                        }
                    }
                }
            }
            item {
                val nextUnpaid = loanInsts.firstOrNull { it.status != InstallmentStatus.PAID }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { nextUnpaid?.let { onRecordPayment(it.id) } },
                        enabled = nextUnpaid != null,
                        shape = RectangleShape,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("RECORD PAYMENT", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = {
                            VaultRepository.closeLoan(loanId)
                                .onSuccess { actionMessage = "Loan closed successfully." }
                                .onFailure { actionMessage = it.message }
                        },
                        enabled = loan.status == LoanStatus.ACTIVE,
                        shape = RectangleShape,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("CLOSE LOAN", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
            }
            actionMessage?.let { msg ->
                item { Text(msg, color = StitchVermilion, fontSize = 14.sp, fontWeight = FontWeight.Medium) }
            }
            item { Text("REPAYMENT SCHEDULE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(loanInsts) { inst ->
                val instPayments = payments.filter { it.installmentId == inst.id && !it.reversed }
                val statusColor = when (inst.status) {
                    InstallmentStatus.PAID -> StatusGreen
                    InstallmentStatus.OVERDUE -> StatusRed
                    else -> StatusAmber
                }
                StitchCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("#${inst.installmentNo.toString().padStart(2, '0')} · ${inst.dueDate}", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Text("${inst.status.name} • Due ${MoneyFormatter.formatPaise(inst.remainingPaise)}", fontSize = 11.sp, color = statusColor, fontWeight = FontWeight.Bold)
                            }
                            if (inst.status != InstallmentStatus.PAID) {
                                Button(onClick = { onRecordPayment(inst.id) }, shape = RectangleShape) {
                                    Text("PAY", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Text(MoneyFormatter.formatPaise(inst.totalDuePaise), color = StatusGreen, fontWeight = FontWeight.Bold)
                            }
                        }
                        instPayments.forEach { pay ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Paid ${MoneyFormatter.formatPaise(pay.amountPaise)} (${pay.mode.name})", fontSize = 12.sp, color = StatusGreen)
                                TextButton(onClick = { VaultRepository.reversePayment(pay.id) }) {
                                    Text("REVERSE", fontSize = 11.sp, color = StatusRed, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            shape = RectangleShape,
            title = { Text("Delete Loan?") },
            text = { Text("Deletes this loan if no active payments remain.") },
            confirmButton = {
                Button(
                    shape = RectangleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusRed),
                    onClick = {
                        VaultRepository.deleteLoan(loanId)
                            .onSuccess { showDeleteConfirm = false; onBack() }
                            .onFailure { showDeleteConfirm = false; actionMessage = it.message }
                    }
                ) { Text("DELETE") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("CANCEL") } }
        )
    }

    if (showEditLoanDialog) {
        var editRate by remember { mutableStateOf(loan.ratePercentMonthly.toString()) }
        var editTenure by remember { mutableStateOf(loan.tenureMonths.toString()) }
        var editType by remember { mutableStateOf(loan.repaymentType) }
        AlertDialog(
            onDismissRequest = { showEditLoanDialog = false },
            shape = RectangleShape,
            title = { Text("Edit Loan Terms") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = editRate, onValueChange = { editRate = it }, label = { Text("Rate (%/mo)") }, shape = RectangleShape)
                    OutlinedTextField(value = editTenure, onValueChange = { editTenure = it }, label = { Text("Tenure (Months)") }, shape = RectangleShape)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { editType = RepaymentType.MONTHLY_INTEREST_PRINCIPAL_END },
                            shape = RectangleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = if (editType == RepaymentType.MONTHLY_INTEREST_PRINCIPAL_END) StitchVermilion else MaterialTheme.colorScheme.surfaceVariant, contentColor = StitchInk),
                            modifier = Modifier.weight(1f)
                        ) { Text("INT + END", fontSize = 10.sp) }
                        Button(
                            onClick = { editType = RepaymentType.EMI },
                            shape = RectangleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = if (editType == RepaymentType.EMI) StitchVermilion else MaterialTheme.colorScheme.surfaceVariant, contentColor = StitchInk),
                            modifier = Modifier.weight(1f)
                        ) { Text("EMI", fontSize = 10.sp) }
                    }
                }
            },
            confirmButton = {
                Button(shape = RectangleShape, onClick = {
                    val r = editRate.toDoubleOrNull() ?: loan.ratePercentMonthly
                    val t = editTenure.toIntOrNull() ?: loan.tenureMonths
                    VaultRepository.updateLoanTerms(loanId, r, t, editType)
                        .onSuccess { showEditLoanDialog = false; actionMessage = "Loan terms updated." }
                        .onFailure { showEditLoanDialog = false; actionMessage = it.message }
                }) { Text("SAVE") }
            },
            dismissButton = { TextButton(onClick = { showEditLoanDialog = false }) { Text("CANCEL") } }
        )
    }
}

@Composable
fun NewLoanScreen(
    preselectedCustomerId: String? = null,
    onAddCustomerForPartner: (String) -> Unit = {},
    onBack: () -> Unit,
    onCreated: () -> Unit
) {
    val customers by VaultRepository.customers.collectAsState()
    val partnerSummaries = VaultRepository.getPartnerSummaries()

    val preselectedCustomer = preselectedCustomerId?.let { cid -> customers.find { it.id == cid && !it.archived } }
    var currentStep by remember { mutableIntStateOf(if (preselectedCustomer != null) 3 else 1) }
    var selectedPartnerId by remember {
        mutableStateOf(preselectedCustomer?.partnerId?.ifBlank { null } ?: "")
    }
    var selectedCustomerId by remember {
        mutableStateOf(preselectedCustomer?.id ?: "")
    }
    var guardianName by remember { mutableStateOf(preselectedCustomer?.guarantorName ?: "") }
    var guardianPhone by remember { mutableStateOf(preselectedCustomer?.guarantorPhone ?: "") }
    var guardianRelation by remember { mutableStateOf("") }
    var principalRupees by remember { mutableStateOf("50000") }
    var ratePercent by remember { mutableStateOf("2.0") }
    var tenureMonths by remember { mutableStateOf("10") }
    var repaymentType by remember { mutableStateOf(RepaymentType.MONTHLY_INTEREST_PRINCIPAL_END) }
    var error by remember { mutableStateOf<String?>(null) }

    val selectedPartnerSummary = partnerSummaries.find { it.partner.id == selectedPartnerId }
    val partnerCustomers = remember(customers, selectedPartnerId) {
        customers.filter { it.partnerId == selectedPartnerId && !it.archived }
    }
    val selectedCustomer = customers.find { it.id == selectedCustomerId }

    val principalPaise = MoneyFormatter.rupeesToPaise(principalRupees.toLongOrNull() ?: 0L)
    val parsedRate = ratePercent.toDoubleOrNull()
    val rate = parsedRate ?: 0.0
    val isValidRate = parsedRate != null && parsedRate.isFinite() && parsedRate >= 0.0
    val tenure = tenureMonths.toIntOrNull() ?: 0
    val todayIso = remember {
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
    }
    val previewSchedule = if (principalPaise > 0L && tenure > 0 && isValidRate) {
        FinanceCalculator.generateSchedule(
            principalPaise = principalPaise,
            ratePercentMonthly = rate,
            tenureMonths = tenure,
            startDateIso = todayIso,
            repaymentType = repaymentType
        )
    } else {
        emptyList()
    }
    val totalInterest = previewSchedule.sumOf { it.interestDuePaise }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StitchSubHeader(
            backLabel = if (currentStep == 1) "Cancel" else "Step ${currentStep - 1}",
            metaText = "NEW LOAN · STEP $currentStep OF 5",
            onBack = {
                error = null
                if (currentStep > 1) currentStep -= 1 else onBack()
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 5-step indicator bar
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (step in 1..5) {
                        val color = when {
                            step < currentStep -> StitchVermilion
                            step == currentStep -> MaterialTheme.colorScheme.onBackground
                            else -> MaterialTheme.colorScheme.outline
                        }
                        Box(Modifier.weight(1f).height(6.dp).background(color))
                    }
                }
            }

            when (currentStep) {
                1 -> {
                    item {
                        StitchPageHeader(
                            eyebrow = "STEP 1 OF 5",
                            title = "Select Partner"
                        )
                    }
                    item {
                        Text(
                            "Choose which partner handles and funds this loan. Only that partner's customers will be shown next.",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(partnerSummaries) { ps ->
                        val custCount = customers.count { it.partnerId == ps.partner.id && !it.archived }
                        StitchCard(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedPartnerId = ps.partner.id
                                    selectedCustomerId = ""
                                    error = null
                                    currentStep = 2
                                }
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(ps.partner.name, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                                    Text(
                                        "$custCount CUSTOMER(S) · AVAILABLE ${MoneyFormatter.formatPaise(ps.availableBalancePaise)}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (ps.availableBalancePaise > 0L) StatusGreen else StatusRed
                                    )
                                }
                                Text("SELECT →", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = StitchVermilion)
                            }
                        }
                    }
                }

                2 -> {
                    val pName = selectedPartnerSummary?.partner?.name ?: "Partner"
                    item {
                        StitchPageHeader(
                            eyebrow = "STEP 2 OF 5 · $pName",
                            title = "Select Customer",
                            actionLabel = "Add",
                            actionIcon = Icons.Default.Add,
                            onActionClick = { onAddCustomerForPartner(selectedPartnerId) }
                        )
                    }
                    item {
                        StitchCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surfaceVariant, hasBorder = false) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("PARTNER: ${pName.uppercase()}", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text("${partnerCustomers.size} CUSTOMER(S)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StitchVermilion)
                            }
                        }
                    }
                    if (partnerCustomers.isEmpty()) {
                        item {
                            StitchCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text("No customers under $pName yet.", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                                    Button(
                                        onClick = { onAddCustomerForPartner(selectedPartnerId) },
                                        shape = RectangleShape,
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text("+ ADD CUSTOMER FOR ${pName.uppercase()}", fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    } else {
                        items(partnerCustomers) { cust ->
                            StitchCard(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedCustomerId = cust.id
                                        guardianName = cust.guarantorName
                                        guardianPhone = cust.guarantorPhone
                                        error = null
                                        currentStep = 3
                                    }
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(cust.name, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                                        Text("${cust.phone} • ${cust.address}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (cust.guarantorName.isNotBlank()) {
                                            Text("Guardian: ${cust.guarantorName}", fontSize = 11.sp, color = StatusGreen)
                                        }
                                    }
                                    Text("SELECT →", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = StitchVermilion)
                                }
                            }
                        }
                    }
                }

                3 -> {
                    item {
                        StitchPageHeader(
                            eyebrow = "STEP 3 OF 5 · ${selectedCustomer?.name?.uppercase() ?: ""}",
                            title = "Guardian"
                        )
                    }
                    item {
                        StitchCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surfaceVariant, hasBorder = false) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = StatusGreen)
                                Text(
                                    "Responsible person who stands guarantee for the loan money if the borrower misses payment.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    item {
                        StitchCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedTextField(
                                    value = guardianName,
                                    onValueChange = { guardianName = it; error = null },
                                    label = { Text("Guardian Full Name *") },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RectangleShape
                                )
                                OutlinedTextField(
                                    value = guardianPhone,
                                    onValueChange = { guardianPhone = it; error = null },
                                    label = { Text("Guardian Phone Number *") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RectangleShape
                                )
                                OutlinedTextField(
                                    value = guardianRelation,
                                    onValueChange = { guardianRelation = it },
                                    label = { Text("Relationship / Note (e.g. Father, Partner)") },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RectangleShape
                                )
                            }
                        }
                    }
                    error?.let { item { Text(it, color = StatusRed, fontSize = 14.sp, fontWeight = FontWeight.Bold) } }
                    item {
                        Button(
                            onClick = {
                                if (guardianName.isBlank() || guardianPhone.isBlank()) {
                                    error = "Guardian name and phone number are required."
                                } else {
                                    error = null
                                    currentStep = 4
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RectangleShape
                        ) { Text("NEXT: LOAN TERMS →", fontWeight = FontWeight.Bold) }
                    }
                }

                4 -> {
                    val pName = selectedPartnerSummary?.partner?.name ?: ""
                    val avail = selectedPartnerSummary?.availableBalancePaise ?: 0L
                    val exceedsBalance = principalPaise > avail
                    item {
                        StitchPageHeader(
                            eyebrow = "STEP 4 OF 5 · ${selectedCustomer?.name?.uppercase() ?: ""}",
                            title = "Loan Terms"
                        )
                    }
                    item {
                        StitchCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surfaceVariant, hasBorder = false) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("PARTNER: ${pName.uppercase()}", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text("AVAILABLE: ${MoneyFormatter.formatPaise(avail)}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (exceedsBalance) StatusRed else StatusGreen)
                            }
                        }
                    }
                    item {
                        StitchCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedTextField(
                                    value = principalRupees,
                                    onValueChange = { principalRupees = it; error = null },
                                    label = { Text("Principal (₹)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RectangleShape
                                )
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = ratePercent,
                                        onValueChange = { ratePercent = it },
                                        label = { Text("Rate (%/mo)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(1f),
                                        shape = RectangleShape
                                    )
                                    OutlinedTextField(
                                        value = tenureMonths,
                                        onValueChange = { tenureMonths = it },
                                        label = { Text("Tenure (mo)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f),
                                        shape = RectangleShape
                                    )
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { repaymentType = RepaymentType.MONTHLY_INTEREST_PRINCIPAL_END },
                                        shape = RectangleShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (repaymentType == RepaymentType.MONTHLY_INTEREST_PRINCIPAL_END) StitchVermilion else MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = StitchInk
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("INT + END", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                    Button(
                                        onClick = { repaymentType = RepaymentType.EMI },
                                        shape = RectangleShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (repaymentType == RepaymentType.EMI) StitchVermilion else MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = StitchInk
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("EMI", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }
                    error?.let { item { Text(it, color = StatusRed, fontSize = 14.sp, fontWeight = FontWeight.Bold) } }
                    item {
                        Button(
                            onClick = {
                                when {
                                    principalPaise <= 0L -> error = "Enter a valid principal amount."
                                    exceedsBalance -> error = "Principal exceeds ${pName}'s available balance (${MoneyFormatter.formatPaise(avail)})."
                                    !isValidRate -> error = "Enter a valid non-negative monthly rate."
                                    tenure <= 0 -> error = "Tenure must be at least 1 month."
                                    else -> {
                                        error = null
                                        currentStep = 5
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RectangleShape
                        ) { Text("NEXT: REVIEW SCHEDULE →", fontWeight = FontWeight.Bold) }
                    }
                }

                else -> {
                    item {
                        StitchPageHeader(
                            eyebrow = "STEP 5 OF 5",
                            title = "Review & Confirm"
                        )
                    }
                    item {
                        StitchCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("PARTNER: ${selectedPartnerSummary?.partner?.name ?: ""}", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text("CUSTOMER: ${selectedCustomer?.name ?: ""}", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text("GUARDIAN: $guardianName ($guardianPhone)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = StatusGreen)
                                Text("PRINCIPAL: ${MoneyFormatter.formatPaise(principalPaise, alwaysShowPaise = true)}", fontSize = 14.sp)
                                Text("RATE: $rate% / MO • TENURE: $tenure MO", fontSize = 14.sp)
                            }
                        }
                    }
                    item {
                        ChamferedHeroCard(
                            eyebrow = "TOTAL INTEREST",
                            bigValue = MoneyFormatter.formatPaise(totalInterest, alwaysShowPaise = true),
                            subtitle = "$tenure MONTHS · ${repaymentType.name}"
                        )
                    }
                    error?.let { item { Text(it, color = StatusRed, fontSize = 14.sp, fontWeight = FontWeight.Bold) } }
                    item {
                        Button(
                            onClick = {
                                VaultRepository.createLoan(
                                    customerId = selectedCustomerId,
                                    partnerId = selectedPartnerId,
                                    principalPaise = principalPaise,
                                    ratePercentMonthly = rate,
                                    tenureMonths = tenure,
                                    startDate = todayIso,
                                    repaymentType = repaymentType,
                                    guardianName = guardianName,
                                    guardianPhone = guardianPhone,
                                    guardianRelation = guardianRelation
                                ).onSuccess { onCreated() }.onFailure { error = it.message }
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RectangleShape
                        ) { Text("CONFIRM & CREATE LOAN →", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}

@Composable
fun RecordPaymentScreen(installmentId: String, onBack: () -> Unit, onSaved: () -> Unit) {
    val inst = VaultRepository.installments.collectAsState().value.find { it.id == installmentId }
    var amountRupees by remember { mutableStateOf(((inst?.remainingPaise ?: 0L) / 100L).toString()) }
    var mode by remember { mutableStateOf(PaymentMode.UPI) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val amountPaise = MoneyFormatter.rupeesToPaise(amountRupees.toLongOrNull() ?: 0L)
    val remainingPaise = inst?.remainingPaise ?: 0L
    val paymentExceedsBalance = amountPaise > remainingPaise
    val remainingAfter = if (paymentExceedsBalance) remainingPaise else (remainingPaise - amountPaise).coerceAtLeast(0L)

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StitchSubHeader(backLabel = "Cancel", metaText = "PAYMENT · P1", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { StitchPageHeader(eyebrow = "INSTALLMENT #${inst?.installmentNo ?: 1}", title = "Record Payment") }
            item { OutlinedTextField(value = amountRupees, onValueChange = { amountRupees = it; error = null }, label = { Text("AMOUNT RECEIVED (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(), shape = RectangleShape) }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentMode.entries.forEach { m ->
                        Button(
                            onClick = { mode = m },
                            shape = RectangleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (mode == m) StitchVermilion else MaterialTheme.colorScheme.surface,
                                contentColor = if (mode == m) StitchInk else MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.weight(1f)
                        ) { Text(m.name, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
            item { OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("NOTE (OPTIONAL)") }, modifier = Modifier.fillMaxWidth(), shape = RectangleShape) }
            item {
                ChamferedHeroCard(
                    eyebrow = "REMAINING DUE AFTER SAVE",
                    bigValue = MoneyFormatter.formatPaise(remainingAfter),
                    subtitle = when {
                        paymentExceedsBalance -> "PAYMENT EXCEEDS THE REMAINING BALANCE"
                        remainingAfter == 0L -> "INSTALLMENT FULLY PAID"
                        else -> "PARTIAL PAYMENT"
                    }
                )
            }
            error?.let { item { Text(it, color = StatusRed, fontSize = 14.sp) } }
            item {
                Button(
                    onClick = {
                        when {
                            amountPaise <= 0L -> error = "Payment amount must be greater than zero."
                            amountPaise > remainingPaise -> error = "Payment cannot exceed the remaining balance."
                            else -> VaultRepository.recordPayment(
                                installmentId,
                                amountPaise,
                                java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date()),
                                mode,
                                note
                            )
                                .onSuccess { onSaved() }
                                .onFailure { error = it.message }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RectangleShape
                ) { Text("SAVE PAYMENT ✓", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
fun DuesCalendarScreen(onBack: () -> Unit, onOpenLoan: (String) -> Unit) {
    val installments by VaultRepository.installments.collectAsState()
    val loans by VaultRepository.loans.collectAsState()
    val customers by VaultRepository.customers.collectAsState()
    val pending = installments.filter { it.status != InstallmentStatus.PAID }.sortedBy { it.dueDate }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StitchSubHeader(backLabel = "Dashboard", metaText = "DUES · P1", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { StitchPageHeader(eyebrow = "${pending.size} SCHEDULED", title = "Dues Calendar") }
            items(pending) { inst ->
                val loan = loans.find { it.id == inst.loanId }
                val cust = customers.find { it.id == loan?.customerId }
                val color = if (inst.status == InstallmentStatus.OVERDUE) StatusRed else StatusAmber
                StitchCard(Modifier.fillMaxWidth().clickable { onOpenLoan(inst.loanId) }) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text(cust?.name ?: "Loan", fontSize = 17.sp, fontWeight = FontWeight.Medium)
                            Text("${inst.dueDate} · #${inst.installmentNo} · ${inst.status.name}", fontSize = 11.sp, color = color, fontWeight = FontWeight.Bold)
                        }
                        Text(MoneyFormatter.formatPaise(inst.remainingPaise), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = color)
                    }
                }
            }
        }
    }
}

@Composable
fun MoreScreen(
    isDarkTheme: Boolean,
    securityStore: VaultSecurityStore,
    onToggleTheme: () -> Unit,
    onLockClick: () -> Unit,
    onOpenLoansList: () -> Unit,
    onOpenDuesCalendar: () -> Unit
) {
    val auditLogs by VaultRepository.auditLogs.collectAsState()
    var backupPreview by remember { mutableStateOf<String?>(null) }
    var isTamil by remember { mutableStateOf(false) }
    var biometricEnabled by remember { mutableStateOf(securityStore.isBiometricEnabled()) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var securityMessage by remember { mutableStateOf<String?>(null) }
    var firebaseSyncStatus by remember { mutableStateOf<String?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StitchTopBar(onLockClick = onLockClick)

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { StitchPageHeader(eyebrow = "WORKSPACE & TOOLS", title = "More & Settings") }

            // Quick Access 2x2 Grid (matches 29_settings_home_p1)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StitchCard(Modifier.weight(1f).clickable(onClick = onOpenLoansList)) {
                            Text("Loans List →", fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(16.dp))
                        }
                        StitchCard(Modifier.weight(1f).clickable(onClick = onOpenDuesCalendar)) {
                            Text("Calendar →", fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(16.dp))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StitchCard(Modifier.weight(1f).clickable { backupPreview = VaultRepository.exportBackupJson() }) {
                            Text("Backup JSON →", fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(16.dp))
                        }
                        StitchCard(Modifier.weight(1f).clickable(onClick = onLockClick), containerColor = StitchVermilion, hasBorder = false) {
                            Text("Lock Vault →", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = StitchInk, modifier = Modifier.padding(16.dp))
                        }
                    }
                    StitchCard(Modifier.fillMaxWidth().clickable { showExportDialog = true }) {
                        Text("Export Report (Excel .xlsx / CSV) →", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = StitchVermilion, modifier = Modifier.padding(16.dp))
                    }
                    StitchCard(
                        Modifier.fillMaxWidth().clickable {
                            VaultRepository.pushAllLocalDataToFirebase { _, msg ->
                                firebaseSyncStatus = msg
                            }
                        }
                    ) {
                        Text("Push All Data to Firebase (vault-2da66) →", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = StatusGreen, modifier = Modifier.padding(16.dp))
                    }
                }
            }

            firebaseSyncStatus?.let { msg ->
                item { Text(msg, color = StatusGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            }

            item {
                StitchCard(Modifier.fillMaxWidth()) {
                    Column {
                        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Dark Theme", fontSize = 16.sp)
                            Switch(checked = isDarkTheme, onCheckedChange = { onToggleTheme() })
                        }
                        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
                        Row(
                            Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Fingerprint Unlock", fontSize = 16.sp)
                            Switch(checked = biometricEnabled, onCheckedChange = {
                                biometricEnabled = it
                                securityStore.setBiometricEnabled(it)
                            })
                        }
                        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
                        Row(
                            Modifier.fillMaxWidth().clickable { showChangePinDialog = true }.padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Change App PIN", fontSize = 16.sp)
                            Text("UPDATE →", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
                        Row(
                            Modifier.fillMaxWidth().clickable { isTamil = !isTamil }.padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Language", fontSize = 16.sp)
                            Text(if (isTamil) "தமிழ் / ENGLISH" else "ENGLISH / தமிழ்", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
                        Row(
                            Modifier.fillMaxWidth().clickable(onClick = onLockClick).padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Lock Vault", fontSize = 16.sp, color = StatusRed, fontWeight = FontWeight.Bold)
                            Text("LOCK →", fontSize = 11.sp, color = StatusRed, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            securityMessage?.let { msg ->
                item { Text(msg, color = StatusGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            }

            backupPreview?.let { json ->
                item {
                    StitchCard(Modifier.fillMaxWidth()) {
                        Text(json, modifier = Modifier.padding(14.dp), fontSize = 12.sp)
                    }
                }
            }

            item { Text("AUDIT LOG (${auditLogs.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(auditLogs) { log ->
                StitchCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("${log.action.uppercase()} • ${log.entity}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("${log.newValue ?: ""} (${log.timestamp})", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (showChangePinDialog) {
        var newPin by remember { mutableStateOf("") }
        var confirmPin by remember { mutableStateOf("") }
        var pinErr by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showChangePinDialog = false },
            shape = RectangleShape,
            title = { Text("Change 4-Digit PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) newPin = it; pinErr = null },
                        label = { Text("New 4-Digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        shape = RectangleShape
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) confirmPin = it; pinErr = null },
                        label = { Text("Confirm PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        shape = RectangleShape
                    )
                    pinErr?.let { Text(it, color = StatusRed, fontSize = 13.sp) }
                }
            },
            confirmButton = {
                Button(shape = RectangleShape, onClick = {
                    if (newPin.length != 4) {
                        pinErr = "PIN must be 4 digits"
                    } else if (newPin != confirmPin) {
                        pinErr = "PINs do not match"
                    } else if (securityStore.savePin(newPin)) {
                        showChangePinDialog = false
                        securityMessage = "App PIN updated securely."
                    }
                }) { Text("SAVE PIN") }
            },
            dismissButton = { TextButton(onClick = { showChangePinDialog = false }) { Text("CANCEL") } }
        )
    }

    if (showExportDialog) {
        ExportReportDialog(onDismiss = { showExportDialog = false })
    }
}
