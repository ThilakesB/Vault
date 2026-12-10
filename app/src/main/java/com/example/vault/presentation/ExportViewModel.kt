package com.example.vault.presentation

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vault.data.local.PartnerOptionRow
import com.example.vault.data.repository.ExportFilter
import com.example.vault.data.repository.ExportFormat
import com.example.vault.data.repository.ExportRepository
import com.example.vault.data.repository.ExportStatusFilter
import com.example.vault.domain.ExcelGenerator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ExportUiState(
    val partners: List<PartnerOptionRow> = emptyList(),
    val exportAllPartners: Boolean = true,
    val selectedPartnerId: String? = null,
    val statusFilter: ExportStatusFilter = ExportStatusFilter.ALL,
    val startDateIso: String = "",
    val endDateIso: String = "",
    val format: ExportFormat = ExportFormat.XLSX,
    val isExporting: Boolean = false,
    val progress: Float = 0f,
    val errorMessage: String? = null,
    val exportedUri: Uri? = null,
    val exportedFileName: String? = null,
    val exportedMimeType: String = ExportFormat.XLSX.mimeType,
    val savedLocationLabel: String? = null
)

class ExportViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(ExportUiState())
    val uiState: StateFlow<ExportUiState> = _uiState.asStateFlow()

    fun loadPartners(context: Context) {
        viewModelScope.launch {
            runCatching {
                ExportRepository.getInstance(context).getPartnerOptions()
            }.onSuccess { list ->
                _uiState.update { state ->
                    state.copy(
                        partners = list,
                        selectedPartnerId = state.selectedPartnerId ?: list.firstOrNull()?.id
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
            }
        }
    }

    fun setExportAllPartners(all: Boolean) {
        _uiState.update { it.copy(exportAllPartners = all, errorMessage = null) }
    }

    fun setSelectedPartnerId(partnerId: String) {
        _uiState.update { it.copy(selectedPartnerId = partnerId, errorMessage = null) }
    }

    fun setStatusFilter(status: ExportStatusFilter) {
        _uiState.update { it.copy(statusFilter = status, errorMessage = null) }
    }

    fun setDateRange(startIso: String, endIso: String) {
        _uiState.update { it.copy(startDateIso = startIso, endDateIso = endIso, errorMessage = null) }
    }

    fun setFormat(format: ExportFormat) {
        _uiState.update { it.copy(format = format, errorMessage = null) }
    }

    fun clearResult() {
        _uiState.update {
            it.copy(
                errorMessage = null,
                exportedUri = null,
                exportedFileName = null,
                savedLocationLabel = null,
                progress = 0f
            )
        }
    }

    fun generateAndSaveReport(context: Context) {
        val snapshot = _uiState.value
        if (snapshot.isExporting) return
        if (!snapshot.exportAllPartners && snapshot.selectedPartnerId.isNullOrBlank()) {
            _uiState.update { it.copy(errorMessage = "Please select a partner to export.") }
            return
        }

        _uiState.update {
            it.copy(
                isExporting = true,
                progress = 0.05f,
                errorMessage = null,
                exportedUri = null,
                exportedFileName = null,
                savedLocationLabel = null
            )
        }

        viewModelScope.launch {
            try {
                val minFreeBytes = 2L * 1024L * 1024L
                if (context.filesDir.usableSpace < minFreeBytes) {
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            progress = 0f,
                            errorMessage = "Low storage space. Free up at least 2 MB and try again."
                        )
                    }
                    return@launch
                }

                val filter = ExportFilter(
                    partnerId = if (snapshot.exportAllPartners) null else snapshot.selectedPartnerId,
                    status = snapshot.statusFilter,
                    startDateIso = snapshot.startDateIso.takeIf { it.isNotBlank() },
                    endDateIso = snapshot.endDateIso.takeIf { it.isNotBlank() }
                )

                val repo = ExportRepository.getInstance(context)
                val reportData = repo.loadReportData(filter)

                if (reportData.partners.isEmpty() && reportData.loans.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            progress = 0f,
                            errorMessage = "No data found in Room database for the selected filters."
                        )
                    }
                    return@launch
                }

                val timestamp = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date())
                val fileName = "LoanReport_$timestamp.${snapshot.format.extension}"

                val (uri, locationLabel) = withContext(Dispatchers.IO) {
                    saveReportFile(
                        context = context,
                        fileName = fileName,
                        format = snapshot.format,
                        writeContent = { out ->
                            when (snapshot.format) {
                                ExportFormat.XLSX -> ExcelGenerator.writeXlsx(reportData, out) { p ->
                                    _uiState.update { it.copy(progress = p) }
                                }
                                ExportFormat.CSV -> {
                                    ExcelGenerator.writeLoansCsv(reportData, out)
                                    _uiState.update { it.copy(progress = 1f) }
                                }
                            }
                        }
                    )
                }

                _uiState.update {
                    it.copy(
                        isExporting = false,
                        progress = 1f,
                        exportedUri = uri,
                        exportedFileName = fileName,
                        exportedMimeType = snapshot.format.mimeType,
                        savedLocationLabel = locationLabel
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        progress = 0f,
                        errorMessage = e.message ?: "Failed to export report. Please try again."
                    )
                }
            }
        }
    }

    private fun saveReportFile(
        context: Context,
        fileName: String,
        format: ExportFormat,
        writeContent: (java.io.OutputStream) -> Unit
    ): Pair<Uri, String> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, format.mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/VaultReports")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = resolver.insert(collection, values)
            if (uri != null) {
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        writeContent(out)
                    } ?: error("Could not open Downloads output stream.")
                    val doneValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }
                    resolver.update(uri, doneValues, null, null)
                    return uri to "Saved to Downloads/VaultReports/$fileName"
                } catch (t: Throwable) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw t
                }
            }
        }

        val exportDir = File(context.filesDir, "exports").apply { mkdirs() }
        val file = File(exportDir, fileName)
        FileOutputStream(file).use { out ->
            writeContent(out)
        }
        val fileUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return fileUri to "Saved to app exports ($fileName)"
    }

    fun openExportedFile(context: Context): Boolean {
        val state = _uiState.value
        val uri = state.exportedUri ?: return false
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, state.exportedMimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(Intent.createChooser(intent, "Open Report"))
            true
        }.getOrElse {
            _uiState.update { it.copy(errorMessage = "No app installed to open ${state.exportedFileName}.") }
            false
        }
    }

    fun shareExportedFile(context: Context): Boolean {
        val state = _uiState.value
        val uri = state.exportedUri ?: return false
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = state.exportedMimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, state.exportedFileName ?: "Vault Loan Report")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(Intent.createChooser(intent, "Share Report"))
            true
        }.getOrElse {
            _uiState.update { it.copy(errorMessage = "Unable to share report.") }
            false
        }
    }
}
