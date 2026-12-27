package com.genehub.app.ui.outbreak

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.genehub.app.ui.components.ErrorStateCard
import com.genehub.app.ui.components.GlassCard
import com.genehub.app.ui.components.OutbreakForecastChart
import com.genehub.app.ui.components.ShimmerBox
import com.genehub.app.ui.components.TrendMath
import com.genehub.app.ui.theme.LocalSemanticColors

private val REGIONS = listOf("Global", "Bangladesh", "USA", "UK", "India", "Brazil", "Italy")
private val PATHOGENS = listOf("COVID-19", "Influenza Strain A", "HIV")
private val HORIZONS = listOf("6 Months", "1 Year", "5 Years")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OutbreakScreen(
    viewModel: OutbreakViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalSemanticColors.current
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
    )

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
                        text = "Outbreak Surveillance",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Hybrid ML + SEIR epidemiological forecasts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item(key = "filters") {
                GlassCard(contentPadding = 14.dp) {
                    Text("Region", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        REGIONS.forEach { r ->
                            FilterChip(
                                selected = state.region == r,
                                onClick = { viewModel.setRegion(r) },
                                colors = chipColors,
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = state.region == r,
                                    selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                ),
                                label = { Text(r) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Pathogen", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PATHOGENS.forEach { p ->
                            FilterChip(
                                selected = state.pathogen == p,
                                onClick = { viewModel.setPathogen(p) },
                                colors = chipColors,
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = state.pathogen == p,
                                    selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                ),
                                label = { Text(p) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Horizon", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HORIZONS.forEach { h ->
                            FilterChip(
                                selected = state.horizon == h,
                                onClick = { viewModel.setHorizon(h) },
                                colors = chipColors,
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = state.horizon == h,
                                    selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                ),
                                label = { Text(h) }
                            )
                        }
                    }
                }
            }

            when {
                state.isLoading && state.data == null -> {
                    item(key = "loading") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ShimmerBox(modifier = Modifier.fillMaxWidth(), height = 260.dp, cornerRadius = 20.dp)
                            ShimmerBox(modifier = Modifier.fillMaxWidth(), height = 110.dp, cornerRadius = 20.dp)
                        }
                    }
                }
                state.error != null && state.data == null -> {
                    item(key = "error") {
                        ErrorStateCard(message = state.error.orEmpty(), onRetry = viewModel::refresh)
                    }
                }
                state.data != null -> {
                    val data = state.data!!
                    if (state.isLoading) {
                        item(key = "filter_loading") {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(999.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        }
                    }
                    if (state.error != null) {
                        item(key = "inline_error") {
                            Text(
                                text = state.error.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.danger,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(semantic.dangerContainer)
                                    .border(1.dp, semantic.danger.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                    item(key = "chart") {
                        GlassCard {
                            Text(
                                text = "${state.pathogen} · ${state.region}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Latest recorded: ${TrendMath.formatCompactCount(data.historicalPoints.lastOrNull() ?: 0.0)} · Horizon: ${state.horizon}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(14.dp))
                            OutbreakForecastChart(
                                historical = data.historicalPoints,
                                forecast = data.futurePoints,
                                lowerBound = data.futurePointsLower,
                                upperBound = data.futurePointsUpper
                            )
                        }
                    }

                    if (data.alertStats.isNotEmpty()) {
                        item(key = "stats") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                data.alertStats.chunked(2).forEach { pair ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        pair.forEach { stat ->
                                            val valueColor = when {
                                                stat.color?.contains("danger") == true -> semantic.danger
                                                stat.color?.contains("warning") == true -> semantic.warning
                                                stat.color?.contains("primary") == true -> semantic.success
                                                else -> MaterialTheme.colorScheme.onSurface
                                            }
                                            GlassCard(modifier = Modifier.weight(1f), contentPadding = 14.dp) {
                                                Text(
                                                    text = stat.label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    text = stat.value,
                                                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                                                    color = valueColor
                                                )
                                            }
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item(key = "space") { Spacer(Modifier.height(12.dp)) }
        }
    }
}
