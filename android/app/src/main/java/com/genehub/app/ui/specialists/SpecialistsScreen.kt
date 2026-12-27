package com.genehub.app.ui.specialists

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.genehub.app.data.api.ApiResult
import com.genehub.app.data.api.DnaAppointment
import com.genehub.app.data.api.PatientSummary
import com.genehub.app.data.api.SpecialistReferral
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
import java.util.concurrent.atomic.AtomicBoolean

private val ANALYSIS_TYPES = listOf(
    "Whole Genome Screen",
    "Pharmacogenomics",
    "BRCA / Hereditary",
    "Pathogen Panel"
)

@Immutable
data class SpecialistsUiState(
    val selectedTab: Int = 0, // 0 = Referrals, 1 = Requests
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val referrals: List<SpecialistReferral> = emptyList(),
    val appointments: List<DnaAppointment> = emptyList(),
    val patients: List<PatientSummary> = emptyList()
)

class SpecialistsViewModel(
    private val repository: GeneHubRepository,
    private val isCaregiver: Boolean
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        SpecialistsUiState(
            isLoading = repository.cachedReferrals.value == null && repository.cachedAppointments.value == null,
            referrals = repository.cachedReferrals.value.orEmpty(),
            appointments = repository.cachedAppointments.value.orEmpty(),
            patients = repository.cachedPatients.value.orEmpty()
        )
    )
    val uiState: StateFlow<SpecialistsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load(isRefresh = false)
    }

    fun selectTab(index: Int) {
        _uiState.update { it.copy(selectedTab = index) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    fun refresh() = load(isRefresh = true)

    private fun load(isRefresh: Boolean) {
        loadJob?.cancel()
        _uiState.update {
            if (isRefresh) it.copy(isRefreshing = true, error = null)
            else it.copy(isLoading = it.referrals.isEmpty() && it.appointments.isEmpty(), error = null)
        }
        val handledUnauthorized = AtomicBoolean(false)
        loadJob = viewModelScope.launch {
            suspend fun handleUnauth() {
                if (handledUnauthorized.compareAndSet(false, true)) repository.logout()
            }
            val refJob = launch {
                when (val res = repository.fetchReferrals()) {
                    is ApiResult.Success -> _uiState.update { it.copy(isLoading = false, referrals = res.data) }
                    is ApiResult.Unauthorized -> handleUnauth()
                    is ApiResult.Error -> _uiState.update { it.copy(isLoading = false, error = res.message) }
                }
            }
            val apptJob = launch {
                when (val res = repository.fetchAppointments()) {
                    is ApiResult.Success -> _uiState.update { it.copy(isLoading = false, appointments = res.data) }
                    is ApiResult.Unauthorized -> handleUnauth()
                    is ApiResult.Error -> _uiState.update { it.copy(isLoading = false, error = it.error ?: res.message) }
                }
            }
            val patientsJob = if (isCaregiver) {
                launch {
                    when (val res = repository.fetchPatients()) {
                        is ApiResult.Success -> _uiState.update { it.copy(patients = res.data) }
                        is ApiResult.Unauthorized -> handleUnauth()
                        is ApiResult.Error -> Unit
                    }
                }
            } else null

            listOfNotNull(refJob, apptJob, patientsJob).joinAll()
            _uiState.update { it.copy(isLoading = false, isRefreshing = false) }
        }
    }

    fun bookAnalysis(patientName: String, analysisType: String, onDone: () -> Unit) {
        if (_uiState.value.isSubmitting || patientName.isBlank()) return
        _uiState.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            when (val res = repository.requestDnaAppointment(patientName, analysisType)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            selectedTab = 1,
                            message = "DNA analysis request booked."
                        )
                    }
                    onDone()
                    load(isRefresh = true)
                }
                is ApiResult.Unauthorized -> repository.logout()
                is ApiResult.Error -> _uiState.update { it.copy(isSubmitting = false, message = res.message) }
            }
        }
    }

    fun createReferral(
        patientId: String,
        specialistName: String,
        specialistType: String,
        hospitalName: String,
        onDone: () -> Unit
    ) {
        if (_uiState.value.isSubmitting || patientId.isBlank() || specialistName.isBlank()) return
        _uiState.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            when (val res = repository.createReferral(patientId, specialistName, specialistType, hospitalName)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            selectedTab = 0,
                            message = "Specialist referral created."
                        )
                    }
                    onDone()
                    load(isRefresh = true)
                }
                is ApiResult.Unauthorized -> repository.logout()
                is ApiResult.Error -> _uiState.update { it.copy(isSubmitting = false, message = res.message) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SpecialistsScreen(
    viewModel: SpecialistsViewModel,
    isCaregiver: Boolean,
    defaultPatientName: String,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalSemanticColors.current
    var showSheet by remember { mutableStateOf(false) }

    val segColors = SegmentedButtonDefaults.colors(
        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        activeBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    )
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
    )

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
                            text = if (isCaregiver) "Specialists & Referrals" else "Find Specialists",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (isCaregiver) {
                                "Manage pending DNA requests and refer patients to clinical specialists."
                            } else {
                                "View specialist referrals and request new DNA analysis appointments."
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
                            label = { Text("Referrals (${state.referrals.size})") }
                        )
                        SegmentedButton(
                            selected = state.selectedTab == 1,
                            onClick = { viewModel.selectTab(1) },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            colors = segColors,
                            icon = {},
                            label = { Text("Requests (${state.appointments.size})") }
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

                if (state.error != null && state.referrals.isEmpty() && state.appointments.isEmpty()) {
                    item(key = "error") {
                        ErrorStateCard(message = state.error.orEmpty(), onRetry = viewModel::refresh)
                    }
                    return@LazyColumn
                }

                if (state.selectedTab == 0) {
                    if (state.referrals.isEmpty()) {
                        item(key = "empty_ref") {
                            EmptyStateCard(
                                icon = Icons.Rounded.LocalHospital,
                                title = "No referrals yet",
                                subtitle = if (isCaregiver) {
                                    "Tap New Referral below to connect a patient with a clinical specialist."
                                } else {
                                    "Specialist referrals issued by your care coordinator will appear here."
                                }
                            )
                        }
                    } else {
                        items(state.referrals, key = { "ref_${it.id}" }) { ref ->
                            GlassCard(contentPadding = 16.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            ref.specialistName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            ref.hospitalName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            TrendMath.formatShortDate(ref.createdAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    StatusBadge(
                                        label = ref.specialistType.ifBlank { "Specialist" },
                                        color = MaterialTheme.colorScheme.primary,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer
                                    )
                                }
                            }
                        }
                    }
                } else {
                    if (state.appointments.isEmpty()) {
                        item(key = "empty_req") {
                            EmptyStateCard(
                                icon = Icons.Rounded.CalendarMonth,
                                title = if (isCaregiver) "No pending requests" else "No DNA requests yet",
                                subtitle = if (isCaregiver) {
                                    "Patient DNA analysis requests awaiting sample upload will appear here."
                                } else {
                                    "Tap Request DNA Test below to book a sequence analysis with a coordinator."
                                }
                            )
                        }
                    } else {
                        items(state.appointments, key = { "req_${it.id}" }) { appt ->
                            val isPending = appt.status.equals("pending", ignoreCase = true)
                            GlassCard(contentPadding = 16.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            appt.analysisType,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            appt.patientName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            TrendMath.formatShortDate(appt.createdAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    StatusBadge(
                                        label = appt.status.replaceFirstChar { it.uppercase() },
                                        color = if (isPending) semantic.warning else semantic.success,
                                        containerColor = if (isPending) semantic.warningContainer else semantic.successContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!state.isLoading) {
            ExtendedFloatingActionButton(
                onClick = { showSheet = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 104.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text(if (isCaregiver) "New Referral" else "Request DNA Test") }
            )
        }
    }

    if (showSheet) {
        ModalBottomSheet(onDismissRequest = { if (!state.isSubmitting) showSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isCaregiver) {
                    var selectedPatientId by remember(state.patients) {
                        mutableStateOf(state.patients.firstOrNull()?.id.orEmpty())
                    }
                    var specialistName by remember { mutableStateOf("") }
                    var specialistType by remember { mutableStateOf("Geneticist") }
                    var hospitalName by remember { mutableStateOf("") }

                    Text("Create Specialist Referral", style = MaterialTheme.typography.titleLarge)
                    if (state.patients.isEmpty()) {
                        Text(
                            "No patient accounts found yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text("Patient", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.patients.forEach { p ->
                                FilterChip(
                                    selected = selectedPatientId == p.id,
                                    onClick = { selectedPatientId = p.id },
                                    colors = chipColors,
                                    label = { Text(p.displayName) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(value = specialistName, onValueChange = { specialistName = it }, label = { Text("Specialist name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = specialistType, onValueChange = { specialistType = it }, label = { Text("Specialty") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = hospitalName, onValueChange = { hospitalName = it }, label = { Text("Hospital / Clinic") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            viewModel.createReferral(
                                patientId = selectedPatientId,
                                specialistName = specialistName,
                                specialistType = specialistType,
                                hospitalName = hospitalName,
                                onDone = { showSheet = false }
                            )
                        },
                        enabled = !state.isSubmitting && selectedPatientId.isNotBlank() && specialistName.isNotBlank() && hospitalName.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        if (state.isSubmitting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (state.isSubmitting) "Submitting..." else "Send Referral")
                    }
                } else {
                    var patientName by remember { mutableStateOf(defaultPatientName) }
                    var selectedType by remember { mutableStateOf(ANALYSIS_TYPES.first()) }

                    Text("Request DNA Analysis", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(value = patientName, onValueChange = { patientName = it }, label = { Text("Your name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Analysis panel", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ANALYSIS_TYPES.forEach { t ->
                            FilterChip(
                                selected = selectedType == t,
                                onClick = { selectedType = t },
                                colors = chipColors,
                                label = { Text(t) }
                            )
                        }
                    }
                    Button(
                        onClick = {
                            viewModel.bookAnalysis(patientName, selectedType) { showSheet = false }
                        },
                        enabled = !state.isSubmitting && patientName.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        if (state.isSubmitting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (state.isSubmitting) "Booking..." else "Book Request")
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }
}
