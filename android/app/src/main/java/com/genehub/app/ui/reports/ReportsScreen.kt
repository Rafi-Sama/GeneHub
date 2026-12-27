package com.genehub.app.ui.reports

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.genehub.app.data.api.ClinicalReport
import com.genehub.app.ui.components.EmptyStateCard
import com.genehub.app.ui.components.ErrorStateCard
import com.genehub.app.ui.components.GlassCard
import com.genehub.app.ui.components.ShimmerBox
import com.genehub.app.ui.components.StatusBadge
import com.genehub.app.ui.components.TrendMath
import com.genehub.app.ui.theme.LocalSemanticColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    viewModel: ReportsViewModel,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalSemanticColors.current
    var selectedReport by remember { mutableStateOf<ClinicalReport?>(null) }

    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        onShowMessage(msg)
        viewModel.clearMessage()
    }

    Box(modifier = modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 168.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "header") {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Reports & History",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Clinical summaries and recent sequence alignments.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item(key = "tabs") {
                    val segColors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        activeBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = state.selectedTab == 0,
                            onClick = { viewModel.selectTab(0) },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            colors = segColors,
                            icon = {},
                            label = { Text("Reports (${state.reports.size})") }
                        )
                        SegmentedButton(
                            selected = state.selectedTab == 1,
                            onClick = { viewModel.selectTab(1) },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            colors = segColors,
                            icon = {},
                            label = { Text("History (${state.history.size})") }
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

                if (state.error != null && state.reports.isEmpty() && state.history.isEmpty()) {
                    item(key = "error") {
                        ErrorStateCard(message = state.error.orEmpty(), onRetry = viewModel::refresh)
                    }
                    return@LazyColumn
                }

                if (state.selectedTab == 0) {
                    if (state.reports.isEmpty()) {
                        item(key = "reports_empty") {
                            EmptyStateCard(
                                icon = Icons.Rounded.Description,
                                title = "No clinical reports yet",
                                subtitle = "Tap Generate Report below after running a genomic analysis."
                            )
                        }
                    } else {
                        items(state.reports, key = { "r_${it.id}" }) { report ->
                            GlassCard(
                                modifier = Modifier.clickable { selectedReport = report },
                                contentPadding = 16.dp
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            report.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Patient: ${report.patientId ?: "—"} · ${TrendMath.formatFileSize(report.sizeBytes)}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = TrendMath.formatShortDate(report.createdAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    StatusBadge(
                                        label = report.status.replaceFirstChar { it.uppercase() },
                                        color = semantic.success,
                                        containerColor = semantic.successContainer
                                    )
                                }
                            }
                        }
                    }
                } else {
                    if (state.history.isEmpty()) {
                        item(key = "history_empty") {
                            EmptyStateCard(
                                icon = Icons.Rounded.History,
                                title = "No analysis runs yet",
                                subtitle = "Sequence alignments performed in GeneHub will appear here."
                            )
                        }
                    } else {
                        items(state.history, key = { "h_${it.id}" }) { item ->
                            val isDone = item.status.equals("completed", ignoreCase = true)
                            GlassCard(contentPadding = 16.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            item.queryName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "vs ${item.refName}",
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
                }
            }
        }

        if (state.selectedTab == 0 && !state.isLoading) {
            ExtendedFloatingActionButton(
                onClick = { if (!state.isGenerating) viewModel.generateReport() },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 104.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = {
                    if (state.isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                    }
                },
                text = { Text(if (state.isGenerating) "Generating..." else "Generate Report") }
            )
        }
    }

    selectedReport?.let { report ->
        ModalBottomSheet(onDismissRequest = { selectedReport = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(report.name, style = MaterialTheme.typography.titleLarge)
                GlassCard(contentPadding = 14.dp) {
                    DetailLine("Report ID", report.id.take(12))
                    DetailLine("Patient ID", report.patientId ?: "—")
                    DetailLine("Status", report.status.replaceFirstChar { it.uppercase() })
                    DetailLine("Size", TrendMath.formatFileSize(report.sizeBytes))
                    DetailLine("Created", TrendMath.formatShortDate(report.createdAt))
                }
                Text(
                    "Open genehub.vercel.app for full PDF export and interactive variant tables.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
