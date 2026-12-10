package com.example.vault.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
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
import com.example.vault.domain.LoanStatus
import com.example.vault.domain.MoneyFormatter
import com.example.vault.domain.PartnerTxType
import com.example.vault.ui.components.*
import com.example.vault.ui.theme.*
import java.util.Locale

private enum class PartnerSort { HOLDING, AVAILABLE, CUSTOMERS, OVERDUE }

@Composable
fun PartnerListScreen(
    onLockClick: () -> Unit,
    onOpenPartner: (String) -> Unit,
    onAddPartner: () -> Unit
) {
    val partners by VaultRepository.partners.collectAsState()
    val txs by VaultRepository.partnerTransactions.collectAsState()
    val loans by VaultRepository.loans.collectAsState()
    var search by remember { mutableStateOf("") }
    var sortBy by remember { mutableStateOf(PartnerSort.HOLDING) }

    val summaries = remember(partners, txs, loans, search, sortBy) {
        VaultRepository.getPartnerSummaries()
            .filter { it.partner.name.contains(search, ignoreCase = true) || it.partner.phone.contains(search) }
            .let { list ->
                when (sortBy) {
                    PartnerSort.HOLDING -> list.sortedByDescending { it.holdingPaise }
                    PartnerSort.AVAILABLE -> list.sortedByDescending { it.availableBalancePaise }
                    PartnerSort.CUSTOMERS -> list.sortedByDescending { it.customerCount }
                    PartnerSort.OVERDUE -> list.sortedByDescending { it.overduePaise }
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
                    eyebrow = "${partners.size} ACTIVE PARTNERS",
                    title = "Partners",
                    actionLabel = "Add partner",
                    actionIcon = Icons.Default.Add,
                    onActionClick = onAddPartner
                )
            }
            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search partners by name or phone...") },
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
                    PartnerSort.entries.forEach { sort ->
                        val active = sortBy == sort
                        Button(
                            onClick = { sortBy = sort },
                            shape = RectangleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (active) StitchVermilion else MaterialTheme.colorScheme.surface,
                                contentColor = if (active) StitchInk else if (sort == PartnerSort.OVERDUE) StatusRed else MaterialTheme.colorScheme.onSurface
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text(sort.name, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            if (summaries.isEmpty()) {
                item {
                    StitchCard(Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Group, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
                            Text("No partners yet", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            Text(
                                "Tap Add above to register a pool partner.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(summaries) { item ->
                    val utilFraction = if (item.holdingPaise > 0) (item.lentOutPaise.toFloat() / item.holdingPaise.toFloat()).coerceIn(0f, 1f) else 0f

                    StitchCard(Modifier.fillMaxWidth().clickable { onOpenPartner(item.partner.id) }) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    ProfileAvatar(
                                        name = item.partner.name,
                                        photoUri = item.partner.photoUri,
                                        size = 44.dp
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = item.partner.name,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val sub = if (item.overduePaise > 0L)
                                            "SHARE ${String.format(Locale.US, "%.2f%%", item.sharePercent)} · OVERDUE"
                                        else
                                            "SHARE ${String.format(Locale.US, "%.2f%%", item.sharePercent)} · ${item.customerCount} CUSTOMERS"
                                        Text(
                                            text = sub,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            color = if (item.overduePaise > 0L) StatusRed else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = MoneyFormatter.formatPaise(item.availableBalancePaise),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text("AVAILABLE", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Box(Modifier.fillMaxWidth().height(6.dp).background(MaterialTheme.colorScheme.background)) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(utilFraction)
                                        .fillMaxHeight()
                                        .background(if (item.overduePaise > 0L) StitchVermilion else MaterialTheme.colorScheme.onSurface)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PartnerProfileScreen(
    partnerId: String,
    onBack: () -> Unit,
    onEditPartner: (String) -> Unit,
    onOpenCustomer: (String) -> Unit,
    onAddCustomerForPartner: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val partners by VaultRepository.partners.collectAsState()
    val txs by VaultRepository.partnerTransactions.collectAsState()
    val loans by VaultRepository.loans.collectAsState()
    val customers by VaultRepository.customers.collectAsState()

    val summary = remember(partners, txs, loans, partnerId) {
        VaultRepository.getPartnerSummaries().find { it.partner.id == partnerId }
    }
    if (summary == null) {
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            StitchSubHeader("Partners", "NOT FOUND", onBack)
            Text("Partner not found or deleted.", modifier = Modifier.padding(top = 20.dp))
        }
        return
    }

    var selectedSubTab by remember { mutableIntStateOf(0) } // 0=Customers, 1=Transactions, 2=Earnings
    var showTxDialog by remember { mutableStateOf<PartnerTxType?>(null) }
    var txError by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }

    val partnerLoans = loans.filter { l -> l.funding.any { it.partnerId == partnerId } }
    val fundedCustomerIds = partnerLoans.map { it.customerId }.toSet()
    val partnerCustomers = customers.filter {
        !it.archived && (it.partnerId == partnerId || it.id in fundedCustomerIds)
    }
    val partnerTxs = txs.filter { it.partnerId == partnerId }
    val initials = summary.partner.name.split(" ").mapNotNull { it.firstOrNull()?.uppercaseChar() }.take(2).joinToString("")
    val lentPct = if (summary.holdingPaise > 0) (summary.lentOutPaise.toDouble() / summary.holdingPaise.toDouble()) else 0.0

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StitchSubHeader(
            backLabel = "Partners",
            metaText = "PARTNER · P1",
            onBack = onBack,
            trailingAction = {
                Row {
                    IconButton(onClick = { onEditPartner(partnerId) }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Partner")
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Partner", tint = StatusRed)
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
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ProfileAvatar(
                            name = summary.partner.name,
                            photoUri = summary.partner.photoUri,
                            size = 52.dp
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = summary.partner.name,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "JOINED ${summary.partner.joinedOn}",
                                fontSize = 11.sp,
                                maxLines = 1,
                                softWrap = false,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            PhoneClickRow(
                                label = summary.partner.name,
                                phoneNumber = summary.partner.phone,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    Surface(color = StitchVermilion) {
                        Text(
                            "${String.format(Locale.US, "%.2f%%", summary.sharePercent)} SHARE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            color = StitchInk,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Hero Card: Total Holding
            item {
                ChamferedHeroCard(
                    eyebrow = "TOTAL HOLDING",
                    bigValue = MoneyFormatter.formatPaise(summary.holdingPaise),
                    progressFraction = lentPct.toFloat(),
                    progressFooterLeft = "LENT ${(lentPct * 100).toInt()}% (${MoneyFormatter.formatPaise(summary.lentOutPaise)})",
                    progressFooterRight = "FREE ${MoneyFormatter.formatPaise(summary.availableBalancePaise)}"
                )
            }

            // 8-Metric Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile("LENT OUT", MoneyFormatter.formatPaise(summary.lentOutPaise), MaterialTheme.colorScheme.surfaceVariant, Modifier.weight(1f))
                        MetricTile("AVAILABLE", MoneyFormatter.formatPaise(summary.availableBalancePaise), MaterialTheme.colorScheme.surface, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile("CUSTOMERS", "${summary.customerCount} Active", MaterialTheme.colorScheme.surface, Modifier.weight(1f))
                        MetricTile("LOANS GIVEN", "${partnerLoans.size} Total", MaterialTheme.colorScheme.surface, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile("INT. EARNED", MoneyFormatter.formatPaise(summary.interestEarnedPaise), MaterialTheme.colorScheme.surface, Modifier.weight(1f), StatusGreen)
                        MetricTile("OVERDUE", MoneyFormatter.formatPaise(summary.overduePaise), MaterialTheme.colorScheme.surface, Modifier.weight(1f), StatusRed)
                    }
                }
            }

            // Action Buttons: Add Contribution / Withdraw + Call
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { txError = null; showTxDialog = PartnerTxType.CONTRIBUTION },
                        shape = RectangleShape,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("ADD CONTRIBUTION", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = { txError = null; showTxDialog = PartnerTxType.WITHDRAWAL },
                        shape = RectangleShape,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("WITHDRAW", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StitchCard(Modifier.weight(1f).clickable { openPhoneDialer(context, summary.partner.phone) }) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("CALL", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    StitchCard(Modifier.weight(1f).clickable { onEditPartner(partnerId) }) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("EDIT", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            deleteError?.let { err ->
                item { Text(err, color = StatusRed, fontSize = 14.sp) }
            }

            // 3 Profile Tabs: Customers, Transactions, Earnings
            item {
                StitchCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth()) {
                        listOf("CUSTOMERS", "TRANSACTIONS", "EARNINGS").forEachIndexed { idx, label ->
                            val active = selectedSubTab == idx
                            Column(
                                modifier = Modifier.weight(1f).clickable { selectedSubTab = idx },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(Modifier.padding(vertical = 14.dp)) {
                                    Text(
                                        label,
                                        fontSize = 11.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Box(Modifier.fillMaxWidth().height(2.dp).background(if (active) StitchVermilion else MaterialTheme.colorScheme.outline))
                            }
                        }
                    }
                }
            }

            when (selectedSubTab) {
                0 -> {
                    item {
                        OutlinedButton(
                            onClick = { onAddCustomerForPartner(partnerId) },
                            shape = RectangleShape,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("+ ADD CUSTOMER FOR ${summary.partner.name.uppercase()}", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                    if (partnerCustomers.isEmpty()) {
                        item { Text("No customers under ${summary.partner.name} yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(partnerCustomers) { cust ->
                            val custLent = partnerLoans.filter { it.customerId == cust.id && it.status == LoanStatus.ACTIVE }.sumOf { it.principalPaise }
                            StitchCard(Modifier.fillMaxWidth().clickable { onOpenCustomer(cust.id) }) {
                                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text(cust.name, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                                        Text(cust.phone, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text("${MoneyFormatter.formatPaise(custLent)} →", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                1 -> {
                    items(partnerTxs) { tx ->
                        val isContrib = tx.type == PartnerTxType.CONTRIBUTION
                        StitchCard(Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(tx.type.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (isContrib) StatusGreen else StatusRed)
                                    Text("${tx.date} • ${tx.note.ifBlank { "Entry" }}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        "${if (isContrib) "+" else "-"}${MoneyFormatter.formatPaise(tx.amountPaise)}",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isContrib) StatusGreen else StatusRed
                                    )
                                    IconButton(onClick = {
                                        VaultRepository.deletePartnerTransaction(tx.id)
                                            .onFailure { deleteError = it.message }
                                    }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Transaction", tint = StatusRed, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    item {
                        StitchCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("EARNINGS SUMMARY", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Interest Earned: ${MoneyFormatter.formatPaise(summary.interestEarnedPaise)}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = StatusGreen)
                                Text("Pool Share: ${String.format(Locale.US, "%.2f%%", summary.sharePercent)}", fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    showTxDialog?.let { txType ->
        var amountRupees by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTxDialog = null },
            shape = RectangleShape,
            title = { Text(if (txType == PartnerTxType.CONTRIBUTION) "Add Contribution" else "Record Withdrawal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amountRupees, onValueChange = { amountRupees = it }, label = { Text("Amount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RectangleShape)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note") }, shape = RectangleShape)
                    txError?.let { Text(it, color = StatusRed, fontSize = 13.sp) }
                }
            },
            confirmButton = {
                Button(shape = RectangleShape, onClick = {
                    val paise = MoneyFormatter.rupeesToPaise(amountRupees.toLongOrNull() ?: 0L)
                    VaultRepository.recordPartnerTransaction(partnerId, txType, paise, "2026-12-09", note)
                        .onSuccess { showTxDialog = null; txError = null }
                        .onFailure { txError = it.message }
                }) { Text("SAVE") }
            },
            dismissButton = { TextButton(onClick = { showTxDialog = null }) { Text("CANCEL") } }
        )
    }

    if (deleteError != null) {
        AlertDialog(
            onDismissRequest = { deleteError = null },
            shape = RectangleShape,
            title = { Text("Action Blocked") },
            text = { Text(deleteError ?: "") },
            confirmButton = {
                Button(shape = RectangleShape, onClick = { deleteError = null }) { Text("OK") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            shape = RectangleShape,
            title = { Text("Delete Partner?") },
            text = { Text("This removes ${summary.partner.name} and records the deletion in the Audit Log.") },
            confirmButton = {
                Button(
                    shape = RectangleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusRed),
                    onClick = {
                        VaultRepository.deletePartner(partnerId)
                            .onSuccess { showDeleteConfirm = false; onBack() }
                            .onFailure { showDeleteConfirm = false; deleteError = it.message }
                    }
                ) { Text("DELETE") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("CANCEL") } }
        )
    }
}

@Composable
fun AddEditPartnerScreen(
    partnerId: String?,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val existing = partnerId?.let { id -> VaultRepository.partners.collectAsState().value.find { it.id == id } }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var address by remember { mutableStateOf(existing?.address ?: "") }
    var joinedOn by remember { mutableStateOf(existing?.joinedOn ?: "2026-12-09") }
    var openingRupees by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var photoUri by remember { mutableStateOf(existing?.photoUri ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StitchSubHeader(backLabel = "Cancel", metaText = "PARTNER FORM · P1", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                StitchPageHeader(
                    eyebrow = "POOL MEMBER",
                    title = if (existing == null) "Add Partner" else "Edit Partner"
                )
            }
            item {
                PhotoPickerRow(
                    label = "Partner Photo",
                    photoUri = photoUri,
                    category = PhotoCategory.PARTNERS,
                    onPhotoPicked = { photoUri = it }
                )
            }
            item { OutlinedTextField(value = name, onValueChange = { name = it; error = null }, label = { Text("FULL NAME *") }, modifier = Modifier.fillMaxWidth(), shape = RectangleShape) }
            item { OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("PHONE NUMBER *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth(), shape = RectangleShape) }
            item { OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("ADDRESS") }, modifier = Modifier.fillMaxWidth(), shape = RectangleShape) }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(value = joinedOn, onValueChange = { joinedOn = it }, label = { Text("JOINING DATE") }, modifier = Modifier.weight(1f), shape = RectangleShape)
                    if (existing == null) {
                        OutlinedTextField(value = openingRupees, onValueChange = { openingRupees = it }, label = { Text("OPENING (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), shape = RectangleShape)
                    }
                }
            }
            item { OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("NOTES") }, modifier = Modifier.fillMaxWidth(), shape = RectangleShape) }
            error?.let { item { Text(it, color = StatusRed, fontSize = 14.sp) } }
            item {
                Button(
                    onClick = {
                        if (name.isBlank() || phone.isBlank()) {
                            error = "Name and phone number are required."
                        } else if (existing == null) {
                            val paise = MoneyFormatter.rupeesToPaise(openingRupees.toLongOrNull() ?: 0L)
                            VaultRepository.addPartner(name, phone, address, joinedOn, notes, paise, photoUri)
                            onSaved()
                        } else {
                            VaultRepository.updatePartner(existing.id, name, phone, address, joinedOn, notes, photoUri)
                            onSaved()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RectangleShape
                ) {
                    Text(if (existing == null) "SAVE PARTNER →" else "UPDATE PARTNER →", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun MetricTile(
    label: String,
    value: String,
    containerColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    StitchCard(modifier = modifier, containerColor = containerColor) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = valueColor)
        }
    }
}
