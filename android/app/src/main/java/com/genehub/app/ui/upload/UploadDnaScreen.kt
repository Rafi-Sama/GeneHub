package com.genehub.app.ui.upload

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.genehub.app.data.api.ApiResult
import com.genehub.app.data.api.DnaFileItem
import com.genehub.app.data.api.PatientSummary
import com.genehub.app.data.repository.GeneHubRepository
import com.genehub.app.ui.components.EmptyStateCard
import com.genehub.app.ui.components.GlassCard
import com.genehub.app.ui.components.StatusBadge
import com.genehub.app.ui.components.TrendMath
import com.genehub.app.ui.theme.LocalSemanticColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class UploadDnaUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isUploading: Boolean = false,
    val message: String? = null,
    val files: List<DnaFileItem> = emptyList(),
    val patients: List<PatientSummary> = emptyList(),
    val selectedPatientId: String? = null
)

class UploadDnaViewModel(
    private val repository: GeneHubRepository,
    private val isResearcher: Boolean
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        UploadDnaUiState(
            isLoading = repository.cachedFiles.value == null,
            files = repository.cachedFiles.value.orEmpty(),
            patients = repository.cachedPatients.value.orEmpty(),
            selectedPatientId = repository.cachedPatients.value?.firstOrNull()?.id
        )
    )
    val uiState: StateFlow<UploadDnaUiState> = _uiState.asStateFlow()

    init {
        load(isRefresh = false)
    }

    fun selectPatient(id: String) {
        _uiState.update { it.copy(selectedPatientId = id) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    fun refresh() = load(isRefresh = true)

    private fun load(isRefresh: Boolean) {
        _uiState.update {
            if (isRefresh) it.copy(isRefreshing = true)
            else it.copy(isLoading = it.files.isEmpty())
        }
        viewModelScope.launch {
            launch {
                when (val res = repository.fetchFiles()) {
                    is ApiResult.Success -> _uiState.update { it.copy(isLoading = false, isRefreshing = false, files = res.data) }
                    is ApiResult.Unauthorized -> repository.logout()
                    is ApiResult.Error -> _uiState.update { it.copy(isLoading = false, isRefreshing = false, message = res.message) }
                }
            }
            if (!isResearcher) {
                launch {
                    when (val res = repository.fetchPatients()) {
                        is ApiResult.Success -> _uiState.update {
                            it.copy(
                                patients = res.data,
                                selectedPatientId = it.selectedPatientId ?: res.data.firstOrNull()?.id
                            )
                        }
                        is ApiResult.Unauthorized -> repository.logout()
                        is ApiResult.Error -> Unit
                    }
                }
            }
        }
    }

    fun uploadUri(context: Context, uri: Uri, displayName: String) {
        if (_uiState.value.isUploading) return
        _uiState.update { it.copy(isUploading = true, message = null) }
        viewModelScope.launch {
            val readResult = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("Could not read file contents.")
                    if (bytes.size > 10 * 1024 * 1024) {
                        error("File exceeds 10 MB mobile upload limit. Use the web portal for large files.")
                    }
                    bytes
                }
            }
            val bytes = readResult.getOrNull()
            if (bytes == null) {
                _uiState.update {
                    it.copy(
                        isUploading = false,
                        message = readResult.exceptionOrNull()?.message ?: "Could not read selected file."
                    )
                }
                return@launch
            }
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
            when (
                val res = repository.uploadDnaFile(
                    fileName = displayName,
                    bytes = bytes,
                    mimeType = mime,
                    isResearcher = isResearcher,
                    patientId = _uiState.value.selectedPatientId
                )
            ) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isUploading = false, message = "Uploaded '$displayName'.") }
                    load(isRefresh = true)
                }
                is ApiResult.Unauthorized -> repository.logout()
                is ApiResult.Error -> _uiState.update { it.copy(isUploading = false, message = res.message) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UploadDnaScreen(
    viewModel: UploadDnaViewModel,
    isResearcher: Boolean,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val semantic = LocalSemanticColors.current
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var pickedName by remember { mutableStateOf<String?>(null) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pickedUri = uri
            pickedName = queryFileName(context, uri)
        }
    }

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
    )

    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        onShowMessage(msg)
        viewModel.clearMessage()
    }

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = viewModel::refresh,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isResearcher) "Upload & Files" else "Upload Patient DNA",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Submit FASTA, VCF, or FNA sequences (up to 10 MB on mobile).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item(key = "picker") {
                GlassCard(contentPadding = 16.dp) {
                    if (!isResearcher && state.patients.isNotEmpty()) {
                        Text(
                            "Assign to patient",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.patients.forEach { p ->
                                FilterChip(
                                    selected = state.selectedPatientId == p.id,
                                    onClick = { viewModel.selectPatient(p.id) },
                                    colors = chipColors,
                                    label = { Text(p.displayName) }
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    OutlinedButton(
                        onClick = { launcher.launch(arrayOf("*/*")) },
                        enabled = !state.isUploading,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Icon(Icons.Rounded.InsertDriveFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = pickedName ?: "Choose FASTA / VCF file",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Button(
                        onClick = {
                            val uri = pickedUri ?: return@Button
                            val name = pickedName ?: "sequence.fasta"
                            viewModel.uploadUri(context, uri, name)
                        },
                        enabled = pickedUri != null && !state.isUploading,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        if (state.isUploading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Uploading...")
                        } else {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Upload Sequence")
                        }
                    }
                }
            }

            item(key = "files_header") {
                Text(
                    text = "Uploaded Files (${state.files.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (state.files.isEmpty()) {
                item(key = "empty") {
                    EmptyStateCard(
                        icon = Icons.Rounded.CloudUpload,
                        title = "No uploaded files yet",
                        subtitle = "Sequences you upload here will be tracked alongside the web portal."
                    )
                }
            } else {
                items(state.files, key = { "u_${it.id}" }) { file ->
                    val isOk = file.status.equals("success", ignoreCase = true) ||
                        file.status.equals("completed", ignoreCase = true)
                    GlassCard(contentPadding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    file.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${TrendMath.formatFileSize(file.size)} · ${TrendMath.formatShortDate(file.createdAt)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            StatusBadge(
                                label = file.status.replaceFirstChar { it.uppercase() },
                                color = if (isOk) semantic.success else semantic.warning,
                                containerColor = if (isOk) semantic.successContainer else semantic.warningContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun queryFileName(context: Context, uri: Uri): String {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) c.getString(idx)?.takeIf { it.isNotBlank() }?.let { return it }
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "sequence.fasta"
}
