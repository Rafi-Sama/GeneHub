package com.genehub.app.ui.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.genehub.app.data.api.ActivityItem
import com.genehub.app.data.api.ServiceHealth
import com.genehub.app.ui.components.EmptyStateCard
import com.genehub.app.ui.components.ErrorStateCard
import com.genehub.app.ui.components.GlassCard
import com.genehub.app.ui.components.ShimmerBox
import com.genehub.app.ui.components.SmoothTrendChart
import com.genehub.app.ui.components.StatusBadge
import com.genehub.app.ui.components.TrendMath
import com.genehub.app.ui.theme.LocalSemanticColors
import java.util.Locale

private val TIMEFRAMES = listOf("7" to "7D", "30" to "30D", "90" to "90D")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OverviewScreen(
    viewModel: OverviewViewModel,
    quickActionLabel: String,
    onQuickAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalSemanticColors.current
    var showNotifications by remember { mutableStateOf(false) }
    val unreadCount = state.notifications.count { !it.isRead }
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = state.profile?.firstName?.takeIf { it.isNotBlank() }?.let { "Welcome, $it" }
                                ?: "Command Center",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = state.profile?.roleLabel?.let { "$it Portal" }
                                ?: "Precision genomics overview",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { showNotifications = true }) {
                        BadgedBox(
                            badge = {
                                if (unreadCount > 0) {
                                    Badge { Text(unreadCount.coerceAtMost(9).toString()) }
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.Notifications, contentDescription = "Notifications")
                        }
                    }
                }
            }

            if (state.isLoading && state.overview == null) {
                item(key = "loading") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ShimmerBox(modifier = Modifier.fillMaxWidth(), height = 96.dp, cornerRadius = 20.dp)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ShimmerBox(modifier = Modifier.weight(1f), height = 122.dp, cornerRadius = 20.dp)
                            ShimmerBox(modifier = Modifier.weight(1f), height = 122.dp, cornerRadius = 20.dp)
                        }
                        ShimmerBox(modifier = Modifier.fillMaxWidth(), height = 220.dp, cornerRadius = 20.dp)
                    }
                }
                return@LazyColumn
            }

            if (state.error != null && state.overview == null) {
                item(key = "error") {
                    ErrorStateCard(message = state.error.orEmpty(), onRetry = viewModel::refresh)
                }
                return@LazyColumn
            }

            val overview = state.overview
            if (overview != null) {
                // AI Insight Highlight
                item(key = "insight") {
                    GlassCard(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                        contentPadding = 16.dp
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = overview.insightBanner.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = overview.insightBanner.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // 2x2 KPI Bento Grid
                item(key = "kpis") {
                    val riskColor = when (overview.riskLevel.lowercase()) {
                        "high" -> semantic.danger
                        "moderate" -> semantic.warning
                        else -> semantic.success
                    }
                    val riskBg = when (overview.riskLevel.lowercase()) {
                        "high" -> semantic.dangerContainer
                        "moderate" -> semantic.warningContainer
                        else -> semantic.successContainer
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KpiTile(
                                label = if (overview.analyzedNote == "sequences analyzed") "Sequences" else "Bases Aligned",
                                value = overview.genesAnalyzed,
                                sub = overview.analyzedNote,
                                icon = Icons.Rounded.Biotech,
                                accent = MaterialTheme.colorScheme.primary,
                                accentBg = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            KpiTile(
                                label = "Mutations",
                                value = overview.mutationCount.toString(),
                                sub = if (overview.urgentMarkers > 0) "${overview.urgentMarkers} urgent" else "No urgent flags",
                                icon = Icons.Rounded.WarningAmber,
                                accent = if (overview.urgentMarkers > 0) semantic.danger else MaterialTheme.colorScheme.primary,
                                accentBg = if (overview.urgentMarkers > 0) semantic.dangerContainer else MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KpiTile(
                                label = "Risk Level",
                                value = overview.riskLevel,
                                sub = "Cohort baseline",
                                icon = Icons.Rounded.Shield,
                                accent = riskColor,
                                accentBg = riskBg,
                                modifier = Modifier.weight(1f)
                            )
                            KpiTile(
                                label = "AI Confidence",
                                value = String.format(Locale.US, "%.1f%%", overview.avgConfidence),
                                sub = "Random Forest v2",
                                icon = Icons.Rounded.Speed,
                                accent = semantic.accentCyan,
                                accentBg = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Cohort Health Trend Chart
                item(key = "trend") {
                    val values = overview.healthTrend[state.selectedTimeframe] ?: listOf(0, 0, 0, 0)
                    val labels = when (state.selectedTimeframe) {
                        "7" -> listOf("7d ago", "5d", "3d", "Today")
                        "90" -> listOf("3m ago", "2m", "Last mo", "Now")
                        else -> listOf("Wk 4", "Wk 3", "Wk 2", "Now")
                    }
                    GlassCard {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.padding(end = 8.dp)) {
                                Text(
                                    text = "Cohort Health Trend",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Risk score over time",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TIMEFRAMES.forEach { (key, label) ->
                                    FilterChip(
                                        selected = state.selectedTimeframe == key,
                                        onClick = { viewModel.selectTimeframe(key) },
                                        colors = chipColors,
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = state.selectedTimeframe == key,
                                            selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                        ),
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        SmoothTrendChart(values = values, labels = labels)
                    }
                }

                // Recent Activity
                item(key = "activity_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent Activity",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        FilterChip(
                            selected = false,
                            onClick = onQuickAction,
                            label = { Text(quickActionLabel) }
                        )
                    }
                }

                if (overview.recentActivity.isEmpty()) {
                    item(key = "activity_empty") {
                        EmptyStateCard(
                            icon = Icons.Rounded.Biotech,
                            title = "No recent analyses yet",
                            subtitle = "Upload a FASTA or VCF file on the web portal to see live mutation metrics here."
                        )
                    }
                } else {
                    item(key = "activity_list") {
                        GlassCard(contentPadding = 12.dp) {
                            overview.recentActivity.forEachIndexed { idx, act ->
                                ActivityRow(act)
                                if (idx < overview.recentActivity.lastIndex) {
                                    HorizontalDivider(
                                        color = semantic.hairlineBorder,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Live Cloud Services Status
            if (state.services.isNotEmpty() || state.isCheckingServices) {
                item(key = "services") {
                    GlassCard(contentPadding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Live Services",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (state.isCheckingServices) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 1.8.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (state.services.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                state.services.forEach { svc ->
                                    ServiceStatusRow(svc)
                                }
                            }
                        }
                    }
                }
            }

            item(key = "bottom_space") { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (showNotifications) {
        ModalBottomSheet(onDismissRequest = { showNotifications = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Notifications", style = MaterialTheme.typography.titleLarge)
                if (state.notifications.isEmpty()) {
                    Text(
                        "You're all caught up — no notifications yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 24.dp)
                    )
                } else {
                    state.notifications.take(10).forEach { n ->
                        GlassCard(contentPadding = 12.dp) {
                            Text(n.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                n.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                TrendMath.formatShortDate(n.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                }
            }
        }
    }
}

@Composable
private fun KpiTile(
    label: String,
    value: String,
    sub: String,
    icon: ImageVector,
    accent: Color,
    accentBg: Color,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier, contentPadding = 14.dp) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accentBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = sub,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ActivityRow(item: ActivityItem) {
    val semantic = LocalSemanticColors.current
    val isComplete = item.status.equals("Complete", ignoreCase = true)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                item.action,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                item.file,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            StatusBadge(
                label = item.status,
                color = if (isComplete) semantic.success else semantic.warning,
                containerColor = if (isComplete) semantic.successContainer else semantic.warningContainer
            )
            Text(item.time, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ServiceStatusRow(svc: ServiceHealth) {
    val semantic = LocalSemanticColors.current
    val dotColor = if (svc.isHealthy) semantic.success else semantic.warning
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(svc.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        Text(
            text = svc.detail,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = dotColor
        )
    }
}
