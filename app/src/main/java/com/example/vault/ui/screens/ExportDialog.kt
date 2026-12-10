package com.example.vault.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vault.data.repository.ExportFormat
import com.example.vault.data.repository.ExportStatusFilter
import com.example.vault.presentation.ExportViewModel
import com.example.vault.ui.theme.*

@Composable
fun ExportReportDialog(
    onDismiss: () -> Unit,
    exportViewModel: ExportViewModel = remember { ExportViewModel() }
) {
    val context = LocalContext.current
    val state by exportViewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        exportViewModel.loadPartners(context)
    }

    AlertDialog(
        onDismissRequest = {
            if (!state.isExporting) {
                exportViewModel.clearResult()
                onDismiss()
            }
        },
        shape = RectangleShape,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Download, contentDescription = null, tint = StitchVermilion)
                Text("Export Report", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Scope: All vs One Partner
                Text("SCOPE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { exportViewModel.setExportAllPartners(true) },
                        shape = RectangleShape,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.exportAllPartners) StitchVermilion else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (state.exportAllPartners) StitchInk else MaterialTheme.colorScheme.onSurface
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Text("ALL DATA", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    Button(
                        onClick = { exportViewModel.setExportAllPartners(false) },
                        shape = RectangleShape,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (!state.exportAllPartners) StitchVermilion else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (!state.exportAllPartners) StitchInk else MaterialTheme.colorScheme.onSurface
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Text("ONE PARTNER", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }

                if (!state.exportAllPartners) {
                    if (state.partners.isEmpty()) {
                        Text("No partners found in Room database.", fontSize = 12.sp, color = StatusRed)
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 140.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            items(state.partners) { p ->
                                val selected = p.id == state.selectedPartnerId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (selected) StitchVermilion.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surface)
                                        .clickable { exportViewModel.setSelectedPartnerId(p.id) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = p.name,
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (selected) {
                                        Text("SELECTED", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = StitchVermilion)
                                    }
                                }
                            }
                        }
                    }
                }

                // Format: XLSX vs CSV
                Text("FORMAT", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportFormat.entries.forEach { fmt ->
                        val active = state.format == fmt
                        Button(
                            onClick = { exportViewModel.setFormat(fmt) },
                            shape = RectangleShape,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (active) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Text(fmt.extension.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }

                // Status Filter
                Text("STATUS FILTER", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExportStatusFilter.entries.forEach { st ->
                        val active = state.statusFilter == st
                        Button(
                            onClick = { exportViewModel.setStatusFilter(st) },
                            shape = RectangleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (active) StitchVermilion else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (active) StitchInk else MaterialTheme.colorScheme.onSurface
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(st.label.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Optional Date Range
                Text("DATE RANGE (OPTIONAL, YYYY-MM-DD)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.startDateIso,
                        onValueChange = { exportViewModel.setDateRange(it, state.endDateIso) },
                        label = { Text("From", fontSize = 11.sp) },
                        placeholder = { Text("2026-01-01", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RectangleShape
                    )
                    OutlinedTextField(
                        value = state.endDateIso,
                        onValueChange = { exportViewModel.setDateRange(state.startDateIso, it) },
                        label = { Text("To", fontSize = 11.sp) },
                        placeholder = { Text("2026-12-31", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RectangleShape
                    )
                }

                if (state.isExporting) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { state.progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = StitchVermilion
                        )
                        Text("Generating report from Room database...", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                state.errorMessage?.let { err ->
                    Text(err, fontSize = 12.sp, color = StatusRed, fontWeight = FontWeight.Medium)
                }

                state.savedLocationLabel?.let { label ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(StatusGreen.copy(alpha = 0.12f))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = StatusGreen)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { exportViewModel.openExportedFile(context) },
                                shape = RectangleShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("OPEN", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { exportViewModel.shareExportedFile(context) },
                                shape = RectangleShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("SHARE", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { exportViewModel.generateAndSaveReport(context) },
                enabled = !state.isExporting,
                shape = RectangleShape
            ) {
                Text(if (state.exportedUri == null) "EXPORT" else "EXPORT AGAIN", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    exportViewModel.clearResult()
                    onDismiss()
                },
                enabled = !state.isExporting
            ) { Text("CLOSE") }
        }
    )
}
