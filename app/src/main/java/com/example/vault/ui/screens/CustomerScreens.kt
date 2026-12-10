package com.example.vault.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vault.data.VaultRepository
import com.example.vault.data.local.PhotoCategory
import com.example.vault.domain.InstallmentStatus
import com.example.vault.domain.LoanStatus
import com.example.vault.domain.MoneyFormatter
import com.example.vault.ui.components.*
import com.example.vault.ui.theme.*

private enum class CustomerFilter { ALL, ACTIVE, OVERDUE, ARCHIVED }

@Composable
fun CustomerListScreen(
    onLockClick: () -> Unit,
    onOpenCustomer: (String) -> Unit,
    onAddCustomer: () -> Unit
) {
    val customers by VaultRepository.customers.collectAsState()
    val loans by VaultRepository.loans.collectAsState()
    val installments by VaultRepository.installments.collectAsState()
    val partners by VaultRepository.partners.collectAsState()

    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(CustomerFilter.ALL) }
    var pendingArchiveCustomerId by remember { mutableStateOf<String?>(null) }
    var customerActionError by remember { mutableStateOf<String?>(null) }

    val filtered = remember(customers, loans, installments, search, filter) {
        customers.filter { c ->
            val matchesSearch = c.name.contains(search, ignoreCase = true) || c.phone.contains(search)
            if (!matchesSearch) return@filter false
            if (filter == CustomerFilter.ARCHIVED) return@filter c.archived
            if (c.archived) return@filter false
            val custLoans = loans.filter { it.customerId == c.id }
            val hasOverdue = installments.any { inst -> custLoans.any { it.id == inst.loanId } && inst.status == InstallmentStatus.OVERDUE }
            val hasActive = custLoans.any { it.status == LoanStatus.ACTIVE }
            when (filter) {
                CustomerFilter.ALL -> true
                CustomerFilter.ACTIVE -> hasActive
                CustomerFilter.OVERDUE -> hasOverdue
                CustomerFilter.ARCHIVED -> false
            }
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StitchTopBar(onLockClick = onLockClick)

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                StitchPageHeader(
                    eyebrow = "${customers.count { !it.archived }} ACTIVE BORROWERS",
                    title = "Customers",
                    actionLabel = "Add",
                    actionIcon = Icons.Default.Add,
                    onActionClick = onAddCustomer
                )
            }
            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search by name or phone...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RectangleShape
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CustomerFilter.entries.forEach { f ->
                        val active = filter == f
                        Button(
                            onClick = { filter = f },
                            shape = RectangleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (active) StitchVermilion else MaterialTheme.colorScheme.surface,
                                contentColor = if (active) StitchInk else if (f == CustomerFilter.OVERDUE) StatusRed else MaterialTheme.colorScheme.onSurface
                            )
                        ) { Text(f.name, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    StitchCard(Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.PersonSearch, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
                            Text(
                                text = if (search.isNotBlank()) "No matching customers" else "No customers in ${filter.name.lowercase()}",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (search.isNotBlank()) "Try a different name or phone number." else "Tap Add above to register a borrower.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(filtered) { cust ->
                val custLoans = loans.filter { it.customerId == cust.id && it.status == LoanStatus.ACTIVE }
                val outstanding = custLoans.sumOf { it.principalPaise }
                val hasOverdue = installments.any { inst -> custLoans.any { it.id == inst.loanId } && inst.status == InstallmentStatus.OVERDUE }
                val partnerName = partners.find { it.id == cust.partnerId }?.name
                    ?: custLoans.firstOrNull()?.funding?.firstOrNull()?.partnerId?.let { pid ->
                        partners.find { it.id == pid }?.name
                    } ?: "Unassigned"

                StitchCard(Modifier.fillMaxWidth().clickable { onOpenCustomer(cust.id) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProfileAvatar(name = cust.name, photoUri = cust.photoUri, size = 44.dp)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = cust.name,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            PhoneClickRow(
                                label = cust.name,
                                phoneNumber = cust.phone,
                                fontSize = 13.sp,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = if (hasOverdue) "OVERDUE · VIA ${partnerName.uppercase()}" else "VIA ${partnerName.uppercase()}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                color = if (hasOverdue) StatusRed else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "${MoneyFormatter.formatPaise(outstanding)} →",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                            if (cust.archived) {
                                TextButton(
                                    onClick = {
                                        VaultRepository.restoreCustomer(cust.id)
                                            .onFailure { customerActionError = it.message }
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) { Text("RESTORE", fontSize = 11.sp) }
                            } else {
                                IconButton(
                                    onClick = { pendingArchiveCustomerId = cust.id },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.Archive, contentDescription = "Archive ${cust.name}", tint = StatusRed, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingArchiveCustomerId?.let { targetId ->
        val targetCust = customers.find { it.id == targetId }
        val activeCount = loans.count { it.customerId == targetId && it.status == LoanStatus.ACTIVE }
        if (targetCust != null) {
            AlertDialog(
                onDismissRequest = { pendingArchiveCustomerId = null },
                shape = RectangleShape,
                title = { Text("Archive Customer?") },
                text = {
                    if (activeCount > 0) {
                        Text("${targetCust.name} has $activeCount active loan(s). Archiving hides the customer from active lists, but keeps all loans and payments. The partner's funds remain lent out.")
                    } else {
                        Text("Hide ${targetCust.name} from active customer lists? All loan and payment history will be retained.")
                    }
                },
                confirmButton = {
                    Button(
                        shape = RectangleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusRed),
                        onClick = {
                            VaultRepository.archiveCustomer(targetId)
                                .onFailure { customerActionError = it.message }
                            pendingArchiveCustomerId = null
                        }
                    ) { Text("ARCHIVE") }
                },
                dismissButton = { TextButton(onClick = { pendingArchiveCustomerId = null }) { Text("CANCEL") } }
            )
        }
    }

    customerActionError?.let { message ->
        AlertDialog(
            onDismissRequest = { customerActionError = null },
            title = { Text("Action Failed") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { customerActionError = null }) { Text("OK") }
            }
        )
    }
}

@Composable
fun CustomerProfileScreen(
    customerId: String,
    onBack: () -> Unit,
    onEditCustomer: (String) -> Unit,
    onNewLoanForCustomer: (String) -> Unit,
    onOpenLoanDetail: (String) -> Unit,
    onRecordPayment: (String) -> Unit
) {
    val context = LocalContext.current
    val customers by VaultRepository.customers.collectAsState()
    val loans by VaultRepository.loans.collectAsState()
    val installments by VaultRepository.installments.collectAsState()
    val partners by VaultRepository.partners.collectAsState()

    val customer = customers.find { it.id == customerId }
    if (customer == null) {
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            StitchSubHeader("Customers", "NOT FOUND", onBack)
            Text("Customer not found or deleted.", modifier = Modifier.padding(top = 20.dp))
        }
        return
    }

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }

    val custLoans = loans.filter { it.customerId == customerId }
    val activeLoans = custLoans.filter { it.status == LoanStatus.ACTIVE }
    val outstandingPrincipal = activeLoans.sumOf { it.principalPaise }
    val totalBorrowed = custLoans.sumOf { it.principalPaise }
    val custLoanIds = custLoans.map { it.id }.toSet()
    val custInstallments = installments.filter { it.loanId in custLoanIds }
    val totalInterestPaid = custInstallments.filter { it.status == InstallmentStatus.PAID }.sumOf { it.interestDuePaise }
    val fundingPartnerNames = activeLoans.flatMap { it.funding }.mapNotNull { f -> partners.find { it.id == f.partnerId }?.name }.distinct().joinToString(", ")
    val initials = customer.name.split(" ").mapNotNull { it.firstOrNull()?.uppercaseChar() }.take(2).joinToString("")

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StitchSubHeader(
            backLabel = "Customers",
            metaText = "BORROWER · P1",
            onBack = onBack,
            trailingAction = {
                if (customer.archived) {
                    Text("ARCHIVED", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StatusRed)
                } else {
                    Row {
                        IconButton(onClick = { onEditCustomer(customerId) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Customer")
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Default.Archive, contentDescription = "Archive Customer", tint = StatusRed)
                        }
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ProfileAvatar(name = customer.name, photoUri = customer.photoUri, size = 52.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = customer.name,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = customer.address.ifBlank { "No address" },
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        PhoneClickRow(
                            label = customer.name,
                            phoneNumber = customer.phone,
                            fontSize = 14.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Hero Card: Outstanding Principal
            item {
                ChamferedHeroCard(
                    eyebrow = "OUTSTANDING PRINCIPAL",
                    bigValue = MoneyFormatter.formatPaise(outstandingPrincipal),
                    subtitle = if (fundingPartnerNames.isNotBlank()) "FUNDED BY ${fundingPartnerNames.uppercase()}" else "NO ACTIVE FUNDING"
                )
            }

            // 3-Metric Summary
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("BORROWED", MoneyFormatter.formatPaise(totalBorrowed), MaterialTheme.colorScheme.surface, Modifier.weight(1f))
                    MetricTile("INT. PAID", MoneyFormatter.formatPaise(totalInterestPaid), MaterialTheme.colorScheme.surface, Modifier.weight(1f), StatusGreen)
                    MetricTile("LOANS", "${custLoans.size} Total", MaterialTheme.colorScheme.surfaceVariant, Modifier.weight(1f))
                }
            }

            // Actions
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!customer.archived) {
                        Button(onClick = { onNewLoanForCustomer(customerId) }, shape = RectangleShape, modifier = Modifier.weight(1f).height(48.dp)) {
                            Text("NEW LOAN", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text("Archived customers cannot receive new loans.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick = { openPhoneDialer(context, customer.phone) },
                        shape = RectangleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = StitchVermilion, contentColor = StitchInk),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("CALL", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = { onEditCustomer(customerId) }, shape = RectangleShape, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("EDIT", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            deleteError?.let { err -> item { Text(err, color = StatusRed, fontSize = 14.sp) } }

            // Guarantor (Insurance for the loan)
            item {
                StitchCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("GUARANTOR / LOAN SECURITY", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            Text(customer.guarantorName.ifBlank { "No guarantor on record" }, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                            if (customer.guarantorPhone.isNotBlank()) {
                                PhoneClickRow(label = "Guarantor", phoneNumber = customer.guarantorPhone)
                            }
                        }
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Active Loans
            item { Text("LOANS (${custLoans.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(custLoans) { loan ->
                StitchCard(Modifier.fillMaxWidth().clickable { onOpenLoanDetail(loan.id) }) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("Loan ${MoneyFormatter.formatPaise(loan.principalPaise)}", fontSize = 18.sp, fontWeight = FontWeight.Medium)
                            Text("${loan.ratePercentMonthly}%/MO · ${loan.tenureMonths} MO · ${loan.status.name}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("OPEN →", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Payment Timeline
            item { Text("PAYMENT TIMELINE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(custInstallments.take(8)) { inst ->
                val isOverdue = inst.status == InstallmentStatus.OVERDUE
                val isPaid = inst.status == InstallmentStatus.PAID
                StitchCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("#${inst.installmentNo} · Due ${inst.dueDate}", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "${MoneyFormatter.formatPaise(inst.totalDuePaise)} · ${inst.status.name}",
                                fontSize = 11.sp,
                                color = when {
                                    isPaid -> StatusGreen
                                    isOverdue -> StatusRed
                                    else -> StatusAmber
                                }
                            )
                        }
                        if (!isPaid) {
                            Button(onClick = { onRecordPayment(inst.id) }, shape = RectangleShape) {
                                Text("PAY", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Text("PAID", color = StatusGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        val activeCount = activeLoans.size
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            shape = RectangleShape,
            title = { Text("Archive Customer?") },
            text = {
                if (activeCount > 0) {
                    Text("${customer.name} has $activeCount active loan(s). Archiving hides this customer from active lists but retains all loans and payments. The partner's funds remain lent out.")
                } else {
                    Text("This hides ${customer.name} from active customer lists while retaining all loan and payment history.")
                }
            },
            confirmButton = {
                Button(
                    shape = RectangleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusRed),
                    onClick = {
                        VaultRepository.archiveCustomer(customerId)
                            .onSuccess { showDeleteConfirm = false; onBack() }
                            .onFailure { showDeleteConfirm = false; deleteError = it.message }
                    }
                ) { Text("ARCHIVE") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("CANCEL") } }
        )
    }
}

@Composable
fun AddEditCustomerScreen(
    customerId: String?,
    preselectedPartnerId: String? = null,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val existing = customerId?.let { id -> VaultRepository.customers.collectAsState().value.find { it.id == id } }
    val partners by VaultRepository.partners.collectAsState()
    var selectedPartnerId by remember { mutableStateOf(existing?.partnerId?.ifBlank { null } ?: preselectedPartnerId ?: partners.firstOrNull()?.id ?: "") }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var address by remember { mutableStateOf(existing?.address ?: "") }
    var guarantorName by remember { mutableStateOf(existing?.guarantorName ?: "") }
    var guarantorPhone by remember { mutableStateOf(existing?.guarantorPhone ?: "") }
    var photoUri by remember { mutableStateOf(existing?.photoUri ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StitchSubHeader(backLabel = "Cancel", metaText = "CUSTOMER FORM · P1", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                StitchPageHeader(
                    eyebrow = "BORROWER RECORD",
                    title = if (existing == null) "Add Customer" else "Edit Customer"
                )
            }
            item {
                PhotoPickerRow(
                    label = "Customer Photo",
                    photoUri = photoUri,
                    category = PhotoCategory.CUSTOMERS,
                    onPhotoPicked = { photoUri = it }
                )
            }
            item {
                StitchCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("HANDLING PARTNER *", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (partners.isEmpty()) {
                            Text(
                                text = "No partners yet. Please add a partner in the Partners tab first.",
                                fontSize = 12.sp,
                                color = StatusRed
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 180.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                partners.forEach { p ->
                                    val active = p.id == selectedPartnerId
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (active) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface)
                                            .clickable { selectedPartnerId = p.id; error = null }
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = p.name,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (active) Text("SELECTED", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StitchVermilion)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { OutlinedTextField(value = name, onValueChange = { name = it; error = null }, label = { Text("FULL NAME *") }, modifier = Modifier.fillMaxWidth(), shape = RectangleShape) }
            item { OutlinedTextField(value = phone, onValueChange = { phone = it; error = null }, label = { Text("PHONE NUMBER *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth(), shape = RectangleShape) }
            item { OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("ADDRESS") }, modifier = Modifier.fillMaxWidth(), shape = RectangleShape) }

            // Guarantor / Loan Security Block (matches 16_add_edit_customer_p1)
            item {
                StitchCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surfaceVariant, hasBorder = false) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("GUARANTOR (LOAN SECURITY)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = guarantorName,
                            onValueChange = { guarantorName = it },
                            label = { Text("Guarantor Name") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RectangleShape
                        )
                        OutlinedTextField(
                            value = guarantorPhone,
                            onValueChange = { guarantorPhone = it },
                            label = { Text("Guarantor Phone Number") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RectangleShape
                        )
                    }
                }
            }

            error?.let { item { Text(it, color = StatusRed, fontSize = 14.sp) } }

            item {
                Button(
                    onClick = {
                        if (selectedPartnerId.isBlank()) {
                            error = "Please select a handling partner."
                        } else if (name.isBlank() || phone.isBlank()) {
                            error = "Customer name and phone number are required."
                        } else if (existing == null) {
                            VaultRepository.addCustomer(selectedPartnerId, name, phone, address, guarantorName, guarantorPhone, photoUri)
                            onSaved()
                        } else {
                            VaultRepository.updateCustomer(existing.id, selectedPartnerId, name, phone, address, guarantorName, guarantorPhone, photoUri)
                            onSaved()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RectangleShape
                ) {
                    Text(if (existing == null) "SAVE CUSTOMER →" else "UPDATE CUSTOMER →", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
