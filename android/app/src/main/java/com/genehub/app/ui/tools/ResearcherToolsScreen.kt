package com.genehub.app.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.genehub.app.data.api.ApiResult
import com.genehub.app.data.api.CollabStatsData
import com.genehub.app.data.api.HypothesisItem
import com.genehub.app.data.api.PharmacogenomicsProfile
import com.genehub.app.data.api.PredictionsEnvelope
import com.genehub.app.data.repository.GeneHubRepository
import com.genehub.app.ui.components.GlassCard
import com.genehub.app.ui.components.StatusBadge
import com.genehub.app.ui.theme.LocalSemanticColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import java.util.Locale

enum class ActiveToolSheet { Predictions, Pharmacogenomics, Collaboration }

@Immutable
data class ResearcherToolsUiState(
    val isRefreshing: Boolean = false,
    val unreadMessages: Int = 0,
    val collabStats: CollabStatsData? = null,
    val hypotheses: List<HypothesisItem> = emptyList(),
    val predictions: PredictionsEnvelope? = null,
    val predictionsError: String? = null,
    val isLoadingPredictions: Boolean = false,
    val pharma: PharmacogenomicsProfile? = null,
    val pharmaError: String? = null,
    val isLoadingPharma: Boolean = false,
    val isCreatingHypothesis: Boolean = false,
    val message: String? = null
)

class ResearcherToolsViewModel(
    private val repository: GeneHubRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(ResearcherToolsUiState())
    val uiState: StateFlow<ResearcherToolsUiState> = _uiState.asStateFlow()

    init {
        refreshSummary(isRefresh = false)
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    fun refreshSummary(isRefresh: Boolean = true) {
        if (isRefresh) _uiState.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            val unreadJob = launch {
                when (val res = repository.fetchUnreadMessages()) {
                    is ApiResult.Success -> _uiState.update { it.copy(unreadMessages = res.data) }
                    is ApiResult.Unauthorized -> repository.logout()
                    is ApiResult.Error -> Unit
                }
            }
            val collabJob = launch {
                when (val res = repository.fetchCollabStats()) {
                    is ApiResult.Success -> _uiState.update { it.copy(collabStats = res.data) }
                    is ApiResult.Unauthorized -> repository.logout()
                    is ApiResult.Error -> Unit
                }
            }
            val hypoJob = launch {
                when (val res = repository.fetchHypotheses()) {
                    is ApiResult.Success -> _uiState.update { it.copy(hypotheses = res.data) }
                    is ApiResult.Unauthorized -> repository.logout()
                    is ApiResult.Error -> Unit
                }
            }
            joinAll(unreadJob, collabJob, hypoJob)
            _uiState.update { it.copy(isRefreshing = false) }
        }
    }

    fun loadPredictions() {
        _uiState.update { it.copy(isLoadingPredictions = true, predictionsError = null) }
        viewModelScope.launch {
            when (val res = repository.fetchPredictions()) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(isLoadingPredictions = false, predictions = res.data, predictionsError = res.data.error)
                }
                is ApiResult.Unauthorized -> repository.logout()
                is ApiResult.Error -> _uiState.update {
                    it.copy(isLoadingPredictions = false, predictionsError = res.message)
                }
            }
        }
    }

    fun loadPharmacogenomics() {
        _uiState.update { it.copy(isLoadingPharma = true, pharmaError = null) }
        viewModelScope.launch {
            when (val res = repository.fetchPharmacogenomics()) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(isLoadingPharma = false, pharma = res.data, pharmaError = res.data.error)
                }
                is ApiResult.Unauthorized -> repository.logout()
                is ApiResult.Error -> _uiState.update {
                    it.copy(isLoadingPharma = false, pharmaError = res.message)
                }
            }
        }
    }

    fun addHypothesis(title: String, onDone: () -> Unit) {
        if (title.isBlank() || _uiState.value.isCreatingHypothesis) return
        _uiState.update { it.copy(isCreatingHypothesis = true) }
        viewModelScope.launch {
            when (val res = repository.createHypothesis(title)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isCreatingHypothesis = false, message = "Hypothesis created.") }
                    onDone()
                    refreshSummary(isRefresh = true)
                }
                is ApiResult.Unauthorized -> repository.logout()
                is ApiResult.Error -> _uiState.update { it.copy(isCreatingHypothesis = false, message = res.message) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResearcherToolsScreen(
    viewModel: ResearcherToolsViewModel,
    onOpenUpload: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalSemanticColors.current
    var activeSheet by remember { mutableStateOf<ActiveToolSheet?>(null) }

    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        onShowMessage(msg)
        viewModel.clearMessage()
    }

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = { viewModel.refreshSummary(true) },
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
                        text = "Researcher Tools",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "AI predictions, pharmacogenomics, uploads, messages, and collaboration.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item(key = "upload_card") {
                ToolCard(
                    title = "Upload & Files",
                    subtitle = "Submit FASTA, VCF, or FNA sequences and inspect uploaded cohorts.",
                    icon = Icons.Rounded.CloudUpload,
                    accent = MaterialTheme.colorScheme.primary,
                    accentBg = MaterialTheme.colorScheme.primaryContainer,
                    badge = state.collabStats?.impactStats?.sharedDatasets?.let { "$it files" },
                    onClick = onOpenUpload
                )
            }

            item(key = "predictions_card") {
                ToolCard(
                    title = "Disease Predictions",
                    subtitle = "ML disease risk scores derived from your latest completed sequence run.",
                    icon = Icons.Rounded.AutoAwesome,
                    accent = semantic.accentCyan,
                    accentBg = MaterialTheme.colorScheme.secondaryContainer,
                    badge = null,
                    onClick = {
                        activeSheet = ActiveToolSheet.Predictions
                        viewModel.loadPredictions()
                    }
                )
            }

            item(key = "pharma_card") {
                ToolCard(
                    title = "Pharmacogenomics",
                    subtitle = "CPIC/FDA drug dosing guidance and metabolic enzyme phenotypes.",
                    icon = Icons.Rounded.Medication,
                    accent = MaterialTheme.colorScheme.primary,
                    accentBg = MaterialTheme.colorScheme.primaryContainer,
                    badge = null,
                    onClick = {
                        activeSheet = ActiveToolSheet.Pharmacogenomics
                        viewModel.loadPharmacogenomics()
                    }
                )
            }

            item(key = "collab_card") {
                val stats = state.collabStats?.impactStats
                ToolCard(
                    title = "Collaboration & Hypotheses",
                    subtitle = if (stats != null) {
                        "${stats.activeResearchers} online · ${stats.variantsIdentified} variants · Score ${stats.collabScore}"
                    } else {
                        "Shared hypotheses, research activity, and team impact metrics."
                    },
                    icon = Icons.Rounded.Groups,
                    accent = semantic.accentViolet,
                    accentBg = MaterialTheme.colorScheme.tertiaryContainer,
                    badge = "${state.hypotheses.size} active",
                    onClick = {
                        activeSheet = ActiveToolSheet.Collaboration
                        viewModel.refreshSummary(true)
                    }
                )
            }

            item(key = "messages_card") {
                ToolCard(
                    title = "Messages",
                    subtitle = if (state.unreadMessages > 0) {
                        "You have ${state.unreadMessages} unread researcher message(s). Open genehub.vercel.app/dashboard/chat to reply."
                    } else {
                        "No unread messages. Live peer chat is synced on genehub.vercel.app/dashboard/chat."
                    },
                    icon = Icons.Rounded.ChatBubbleOutline,
                    accent = if (state.unreadMessages > 0) semantic.warning else semantic.accentCyan,
                    accentBg = if (state.unreadMessages > 0) semantic.warningContainer else MaterialTheme.colorScheme.secondaryContainer,
                    badge = if (state.unreadMessages > 0) "${state.unreadMessages} unread" else "Caught up",
                    onClick = { onShowMessage("Live chat is available at genehub.vercel.app/dashboard/chat") }
                )
            }

            val streams = state.collabStats?.streams.orEmpty().take(5)
            if (streams.isNotEmpty()) {
                item(key = "activity_title") {
                    Text(
                        text = "Recent Team Activity",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(streams, key = { "st_${it.id}" }) { st ->
                    GlassCard(contentPadding = 14.dp) {
                        Text(st.desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${st.author} · ${st.time}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    activeSheet?.let { sheet ->
        ModalBottomSheet(onDismissRequest = { activeSheet = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (sheet) {
                    ActiveToolSheet.Predictions -> {
                        Text("Disease Predictions", style = MaterialTheme.typography.titleLarge)
                        when {
                            state.isLoadingPredictions -> CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            state.predictions?.predictions?.isNotEmpty() == true -> {
                                state.predictions!!.predictions.forEach { pred ->
                                    GlassCard(contentPadding = 14.dp) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(pred.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                            StatusBadge(
                                                label = pred.pct?.let { String.format(Locale.US, "%.0f%%", it) } ?: pred.level,
                                                color = MaterialTheme.colorScheme.primary,
                                                containerColor = MaterialTheme.colorScheme.primaryContainer
                                            )
                                        }
                                        if (pred.detail.isNotBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(pred.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                            else -> Text(
                                state.predictionsError ?: "No completed analysis available for prediction yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    ActiveToolSheet.Pharmacogenomics -> {
                        Text("Pharmacogenomics", style = MaterialTheme.typography.titleLarge)
                        when {
                            state.isLoadingPharma -> CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            state.pharma != null -> {
                                val p = state.pharma!!
                                Text(
                                    text = if (p.hasData) "Source: ${p.fileName ?: p.source}" else "Baseline CPIC profile (upload & analyze a sequence for variant-guided dosing).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (p.avoid.isNotEmpty()) {
                                    Text("Caution / Avoid", style = MaterialTheme.typography.labelLarge, color = semantic.danger)
                                    p.avoid.take(5).forEach { drug ->
                                        GlassCard(contentPadding = 12.dp) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("${drug.name} (${drug.gene})", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                                if (drug.cpicLevel.isNotBlank()) {
                                                    StatusBadge("CPIC ${drug.cpicLevel}", semantic.danger, semantic.dangerContainer)
                                                }
                                            }
                                            Text(drug.dosingGuidance.ifBlank { drug.note }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                                if (p.favorable.isNotEmpty()) {
                                    Text("Favorable Medications", style = MaterialTheme.typography.labelLarge, color = semantic.success)
                                    p.favorable.take(5).forEach { drug ->
                                        GlassCard(contentPadding = 12.dp) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("${drug.name} (${drug.gene})", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                                if (drug.cpicLevel.isNotBlank()) {
                                                    StatusBadge("CPIC ${drug.cpicLevel}", semantic.success, semantic.successContainer)
                                                }
                                            }
                                            Text(drug.dosingGuidance.ifBlank { drug.note }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                            else -> Text(
                                state.pharmaError ?: "Could not load pharmacogenomics profile.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    ActiveToolSheet.Collaboration -> {
                        var newTitle by remember { mutableStateOf("") }
                        Text("Hypotheses & Collaboration", style = MaterialTheme.typography.titleLarge)
                        OutlinedTextField(
                            value = newTitle,
                            onValueChange = { newTitle = it },
                            label = { Text("New hypothesis title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { viewModel.addHypothesis(newTitle) { newTitle = "" } },
                            enabled = newTitle.isNotBlank() && !state.isCreatingHypothesis,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(if (state.isCreatingHypothesis) "Creating..." else "Create Hypothesis")
                        }
                        if (state.hypotheses.isEmpty()) {
                            Text("No hypotheses yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            state.hypotheses.forEach { h ->
                                GlassCard(contentPadding = 12.dp) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("${h.id} · ${h.title}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Spacer(Modifier.width(8.dp))
                                        StatusBadge("${h.confidence}%", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
                                    }
                                    Text("${h.comments} comments · ${h.lastEdited}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun ToolCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    accentBg: Color,
    badge: String?,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = Modifier.clickable(onClick = onClick),
        contentPadding = 16.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    badge?.let {
                        StatusBadge(it, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
                    }
                }
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
