package com.genehub.app.ui.insights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.genehub.app.data.api.AnalysisHistoryItem
import com.genehub.app.data.api.ApiResult
import com.genehub.app.data.api.DnaFileItem
import com.genehub.app.data.repository.GeneHubRepository
import com.genehub.app.ui.components.EmptyStateCard
import com.genehub.app.ui.components.ErrorStateCard
import com.genehub.app.ui.components.GlassCard
import com.genehub.app.ui.components.ShimmerBox
import com.genehub.app.ui.components.StatusBadge
import com.genehub.app.ui.components.TrendMath
import com.genehub.app.ui.theme.LocalSemanticColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

@Immutable
data class InsightsUiState(
    val selectedTab: Int = 0, // 0 = Analyses, 1 = DNA Files
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val history: List<AnalysisHistoryItem> = emptyList(),
    val files: List<DnaFileItem> = emptyList()
)

class InsightsViewModel(
    private val repository: GeneHubRepository
) : ViewModel() {
    private val cachedHistory = repository.cachedHistory.value
    private val cachedFiles = repository.cachedFiles.value

    private val _uiState = MutableStateFlow(
        InsightsUiState(
            isLoading = cachedHistory == null && cachedFiles == null,
            history = cachedHistory.orEmpty(),
            files = cachedFiles.orEmpty()
        )
    )
    val uiState: StateFlow<InsightsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load(isRefresh = false)
    }

    fun selectTab(index: Int) {
        _uiState.update { it.copy(selectedTab = index) }
    }

    fun refresh() = load(isRefresh = true)

    private fun load(isRefresh: Boolean) {
        loadJob?.cancel()
        _uiState.update {
            if (isRefresh) it.copy(isRefreshing = true, error = null)
            else it.copy(isLoading = it.history.isEmpty() && it.files.isEmpty(), error = null)
        }
        val handledUnauthorized = AtomicBoolean(false)
        loadJob = viewModelScope.launch {
            suspend fun handleUnauth() {
                if (handledUnauthorized.compareAndSet(false, true)) {
                    repository.logout()
                }
            }
            val histJob = launch {
                when (val res = repository.fetchAnalysisHistory()) {
                    is ApiResult.Success -> _uiState.update { it.copy(isLoading = false, history = res.data) }
                    is ApiResult.Unauthorized -> handleUnauth()
                    is ApiResult.Error -> _uiState.update { it.copy(isLoading = false, error = res.message) }
                }
            }
            val filesJob = launch {
                when (val res = repository.fetchFiles()) {
                    is ApiResult.Success -> _uiState.update { it.copy(isLoading = false, files = res.data) }
                    is ApiResult.Unauthorized -> handleUnauth()
                    is ApiResult.Error -> _uiState.update { it.copy(isLoading = false, error = it.error ?: res.message) }
                }
            }
            joinAll(histJob, filesJob)
            _uiState.update { it.copy(isLoading = false, isRefreshing = false) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreen(
    viewModel: InsightsViewModel,
    isCaregiver: Boolean,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalSemanticColors.current
    val segColors = SegmentedButtonDefaults.colors(
        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        activeBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    )

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = viewModel::refresh,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isCaregiver) "Patient Results" else "My Health Insights",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (isCaregiver) {
                            "Review uploaded patient DNA sequences and completed analyses."
                        } else {
                            "Track your genomic sequences, matches, and clinical insights."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item(key = "tabs") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = state.selectedTab == 0,
                        onClick = { viewModel.selectTab(0) },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        colors = segColors,
                        icon = {},
                        label = { Text("Results (${state.history.size})") }
                    )
                    SegmentedButton(
                        selected = state.selectedTab == 1,
                        onClick = { viewModel.selectTab(1) },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        colors = segColors,
                        icon = {},
                        label = { Text("DNA Files (${state.files.size})") }
                    )
                }
            }

            if (state.isLoading) {
                item(key = "loading") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        repeat(3) {
                            ShimmerBox(modifier = Modifier.fillMaxWidth(), height = 88.dp, cornerRadius = 20.dp)
                        }
                    }
                }
                return@LazyColumn
            }

            if (state.error != null && state.history.isEmpty() && state.files.isEmpty()) {
                item(key = "error") {
                    ErrorStateCard(message = state.error.orEmpty(), onRetry = viewModel::refresh)
                }
                return@LazyColumn
            }

            if (state.selectedTab == 0) {
                if (state.history.isEmpty()) {
                    item(key = "empty_results") {
                        EmptyStateCard(
                            icon = Icons.Rounded.Biotech,
                            title = if (isCaregiver) "No patient results yet" else "No insights ready yet",
                            subtitle = if (isCaregiver) {
                                "Upload a patient DNA sample from the Upload tab to see results here."
                            } else {
                                "Book a DNA analysis from Specialists or wait for your care coordinator to upload your sample."
                            }
                        )
                    }
                } else {
                    items(state.history, key = { "res_${it.id}" }) { item ->
                        val isDone = item.status.equals("completed", ignoreCase = true)
                        GlassCard(contentPadding = 16.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = item.queryName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Reference: ${item.refName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = TrendMath.formatShortDate(item.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    StatusBadge(
                                        label = item.status.replaceFirstChar { it.uppercase() },
                                        color = if (isDone) semantic.success else semantic.warning,
                                        containerColor = if (isDone) semantic.successContainer else semantic.warningContainer
                                    )
                                    item.matchPercentage?.let { pct ->
                                        Text(
                                            text = String.format(Locale.US, "%.1f%% match", pct),
                                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (state.files.isEmpty()) {
                    item(key = "empty_files") {
                        EmptyStateCard(
                            icon = Icons.Rounded.InsertDriveFile,
                            title = "No DNA files uploaded",
                            subtitle = if (isCaregiver) {
                                "Use the Upload tab to submit patient FASTA, VCF, or FNA sequences."
                            } else {
                                "Uploaded FASTA or VCF samples linked to your account will appear here."
                            }
                        )
                    }
                } else {
                    items(state.files, key = { "f_${it.id}" }) { file ->
                        val isOk = file.status.equals("success", ignoreCase = true) ||
                            file.status.equals("completed", ignoreCase = true)
                        GlassCard(contentPadding = 16.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = file.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${TrendMath.formatFileSize(file.size)} · ${TrendMath.formatShortDate(file.createdAt)}",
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
            item(key = "bottom") { Spacer(Modifier.height(8.dp)) }
        }
    }
}
