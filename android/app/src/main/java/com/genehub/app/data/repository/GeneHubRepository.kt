package com.genehub.app.data.repository

import com.genehub.app.data.api.*
import com.genehub.app.data.auth.GoogleAuthHelper
import com.genehub.app.data.session.SessionStore
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.concurrent.ConcurrentHashMap

class GeneHubRepository(
    private val api: GeneHubApiClient,
    private val sessionStore: SessionStore
) {
    private data class OutbreakKey(val region: String, val pathogen: String, val horizon: String)
    private data class TimedEntry<T>(val timestampMs: Long, val value: T)

    private val _cachedOverview = MutableStateFlow<OverviewData?>(null)
    val cachedOverview: StateFlow<OverviewData?> = _cachedOverview.asStateFlow()

    private val _cachedProfile = MutableStateFlow<UserProfile?>(null)
    val cachedProfile: StateFlow<UserProfile?> = _cachedProfile.asStateFlow()

    private val _cachedReports = MutableStateFlow<List<ClinicalReport>?>(null)
    val cachedReports: StateFlow<List<ClinicalReport>?> = _cachedReports.asStateFlow()

    private val _cachedHistory = MutableStateFlow<List<AnalysisHistoryItem>?>(null)
    val cachedHistory: StateFlow<List<AnalysisHistoryItem>?> = _cachedHistory.asStateFlow()

    private val _cachedNotifications = MutableStateFlow<List<AppNotification>?>(null)
    val cachedNotifications: StateFlow<List<AppNotification>?> = _cachedNotifications.asStateFlow()

    private val _cachedServices = MutableStateFlow<List<ServiceHealth>>(emptyList())
    val cachedServices: StateFlow<List<ServiceHealth>> = _cachedServices.asStateFlow()

    private val _cachedFiles = MutableStateFlow<List<DnaFileItem>?>(null)
    val cachedFiles: StateFlow<List<DnaFileItem>?> = _cachedFiles.asStateFlow()

    private val _cachedReferrals = MutableStateFlow<List<SpecialistReferral>?>(null)
    val cachedReferrals: StateFlow<List<SpecialistReferral>?> = _cachedReferrals.asStateFlow()

    private val _cachedAppointments = MutableStateFlow<List<DnaAppointment>?>(null)
    val cachedAppointments: StateFlow<List<DnaAppointment>?> = _cachedAppointments.asStateFlow()

    private val _cachedPatients = MutableStateFlow<List<PatientSummary>?>(null)
    val cachedPatients: StateFlow<List<PatientSummary>?> = _cachedPatients.asStateFlow()

    private var lastHealthCheckMs: Long = 0L
    private val healthMutex = Mutex()
    private val outbreakCache = ConcurrentHashMap<OutbreakKey, TimedEntry<OutbreakData>>()

    private fun clearCaches() {
        _cachedOverview.value = null
        _cachedProfile.value = null
        _cachedReports.value = null
        _cachedHistory.value = null
        _cachedNotifications.value = null
        _cachedServices.value = emptyList()
        _cachedFiles.value = null
        _cachedReferrals.value = null
        _cachedAppointments.value = null
        _cachedPatients.value = null
        lastHealthCheckMs = 0L
        outbreakCache.clear()
    }

    suspend fun login(email: String, password: String): AuthOutcome {
        val result = api.login(email, password)
        if (result.success && result.sessionToken != null) {
            clearCaches()
            val hint = if (result.portalPath?.startsWith("/dashboard") == true) "researcher" else "patient"
            sessionStore.saveSession(result.sessionToken, hint)
        }
        return result
    }

    suspend fun register(
        fullName: String,
        email: String,
        password: String,
        accountCategory: String
    ): AuthOutcome {
        val result = api.register(fullName, email, password, accountCategory)
        if (result.success && result.sessionToken != null) {
            clearCaches()
            sessionStore.saveSession(result.sessionToken, accountCategory)
        }
        return result
    }

    suspend fun loginWithFirebaseToken(idToken: String): AuthOutcome {
        val result = api.loginWithFirebaseToken(idToken)
        if (result.success && result.sessionToken != null) {
            clearCaches()
            val hint = if (result.portalPath?.startsWith("/dashboard") == true) "researcher" else "patient"
            sessionStore.saveSession(result.sessionToken, hint)
        }
        return result
    }

    suspend fun logout() {
        api.logout()
        GoogleAuthHelper.signOut()
        clearCaches()
        sessionStore.clearSession()
    }

    suspend fun fetchOverview(): ApiResult<OverviewData> {
        return when (val res = api.getJson("/api/dashboard/overview", deserializer = OverviewEnvelope.serializer())) {
            is ApiResult.Success -> {
                val payload = res.data.data
                if (payload != null) {
                    _cachedOverview.value = payload
                    ApiResult.Success(payload)
                } else {
                    ApiResult.Error(res.data.error ?: "No overview data available.")
                }
            }
            is ApiResult.Unauthorized -> ApiResult.Unauthorized
            is ApiResult.Error -> res
        }
    }

    fun peekOutbreakCache(region: String, pathogen: String, horizon: String): OutbreakData? {
        val key = OutbreakKey(region, pathogen, horizon)
        val entry = outbreakCache[key] ?: return null
        return if (System.currentTimeMillis() - entry.timestampMs < OUTBREAK_TTL_MS) entry.value else null
    }

    suspend fun fetchOutbreak(
        region: String,
        pathogen: String,
        horizon: String,
        forceRefresh: Boolean = false
    ): ApiResult<OutbreakData> {
        val key = OutbreakKey(region, pathogen, horizon)
        if (!forceRefresh) {
            peekOutbreakCache(region, pathogen, horizon)?.let {
                return ApiResult.Success(it)
            }
        }
        return when (
            val res = api.getJson(
                path = "/api/outbreak",
                queryParams = mapOf("region" to region, "pathogen" to pathogen, "horizon" to horizon),
                deserializer = OutbreakEnvelope.serializer(),
                allowSlowColdStart = true
            )
        ) {
            is ApiResult.Success -> {
                val payload = res.data.data
                if (payload != null) {
                    outbreakCache[key] = TimedEntry(System.currentTimeMillis(), payload)
                    ApiResult.Success(payload)
                } else {
                    ApiResult.Error(res.data.error ?: "No outbreak forecast available.")
                }
            }
            is ApiResult.Unauthorized -> ApiResult.Unauthorized
            is ApiResult.Error -> res
        }
    }

    suspend fun fetchReports(): ApiResult<List<ClinicalReport>> {
        return when (val res = api.getJson("/api/reports", deserializer = ReportsEnvelope.serializer())) {
            is ApiResult.Success -> {
                _cachedReports.value = res.data.reports
                ApiResult.Success(res.data.reports)
            }
            is ApiResult.Unauthorized -> ApiResult.Unauthorized
            is ApiResult.Error -> res
        }
    }

    suspend fun generateReport(): ApiResult<ClinicalReport?> {
        return when (val res = api.postJson("/api/reports", deserializer = GenerateReportResponse.serializer())) {
            is ApiResult.Success -> {
                if (res.data.success) ApiResult.Success(res.data.report)
                else ApiResult.Error(res.data.error ?: "Could not generate report.")
            }
            is ApiResult.Unauthorized -> ApiResult.Unauthorized
            is ApiResult.Error -> res
        }
    }

    suspend fun fetchAnalysisHistory(): ApiResult<List<AnalysisHistoryItem>> {
        return when (val res = api.getJson("/api/analysis/history", deserializer = AnalysisHistoryEnvelope.serializer())) {
            is ApiResult.Success -> {
                _cachedHistory.value = res.data.history
                ApiResult.Success(res.data.history)
            }
            is ApiResult.Unauthorized -> ApiResult.Unauthorized
            is ApiResult.Error -> res
        }
    }

    suspend fun fetchProfile(): ApiResult<UserProfile> {
        return when (val res = api.getJson("/api/profile", deserializer = ProfileEnvelope.serializer())) {
            is ApiResult.Success -> {
                val profile = res.data.profile
                if (profile != null) {
                    _cachedProfile.value = profile
                    sessionStore.setAccountCategory(profile.accountCategory)
                    ApiResult.Success(profile)
                } else {
                    ApiResult.Error(res.data.error ?: "Profile not found.")
                }
            }
            is ApiResult.Unauthorized -> ApiResult.Unauthorized
            is ApiResult.Error -> res
        }
    }

    suspend fun updateProfile(update: UpdateProfileRequest): ApiResult<UserProfile> {
        val body = api.json.encodeToString(UpdateProfileRequest.serializer(), update)
        return when (val res = api.patchJson("/api/profile", body, ProfileEnvelope.serializer())) {
            is ApiResult.Success -> {
                val updated = res.data.profile
                if (updated != null) {
                    val prev = _cachedProfile.value
                    val merged = if (prev != null) {
                        updated.copy(
                            dnaFilesCount = if (updated.dnaFilesCount > 0) updated.dnaFilesCount else prev.dnaFilesCount,
                            analysesCount = if (updated.analysesCount > 0) updated.analysesCount else prev.analysesCount,
                            createdAt = updated.createdAt ?: prev.createdAt,
                            lastLoginAt = updated.lastLoginAt ?: prev.lastLoginAt,
                            emailVerified = updated.emailVerified ?: prev.emailVerified
                        )
                    } else updated
                    _cachedProfile.value = merged
                    ApiResult.Success(merged)
                } else {
                    ApiResult.Error(res.data.error ?: "Update failed.")
                }
            }
            is ApiResult.Unauthorized -> ApiResult.Unauthorized
            is ApiResult.Error -> res
        }
    }

    suspend fun fetchNotifications(): ApiResult<List<AppNotification>> {
        return when (val res = api.getJson("/api/notifications", deserializer = NotificationsEnvelope.serializer())) {
            is ApiResult.Success -> {
                _cachedNotifications.value = res.data.notifications
                ApiResult.Success(res.data.notifications)
            }
            is ApiResult.Unauthorized -> ApiResult.Unauthorized
            is ApiResult.Error -> res
        }
    }

    suspend fun fetchFiles(): ApiResult<List<DnaFileItem>> {
        return when (val res = api.getJson("/api/files/list", deserializer = FilesListEnvelope.serializer())) {
            is ApiResult.Success -> {
                _cachedFiles.value = res.data.files
                ApiResult.Success(res.data.files)
            }
            is ApiResult.Unauthorized -> ApiResult.Unauthorized
            is ApiResult.Error -> res
        }
    }

    suspend fun fetchReferrals(): ApiResult<List<SpecialistReferral>> {
        return when (val res = api.getJson("/api/specialist-referrals", deserializer = ReferralsEnvelope.serializer())) {
            is ApiResult.Success -> {
                _cachedReferrals.value = res.data.referrals
                ApiResult.Success(res.data.referrals)
            }
            is ApiResult.Unauthorized -> ApiResult.Unauthorized
            is ApiResult.Error -> res
        }
    }

    suspend fun createReferral(
        patientId: String,
        specialistName: String,
        specialistType: String,
        hospitalName: String
    ): ApiResult<SpecialistReferral?> {
        val body = buildJsonObject {
            put("patientId", patientId)
            put("specialistName", specialistName.trim())
            put("specialistType", specialistType.trim())
            put("hospitalName", hospitalName.trim())
        }.toString()
        return when (val res = api.postJson("/api/specialist-referrals", body, ReferralsEnvelope.serializer())) {
            is ApiResult.Success -> {
                if (res.data.success) ApiResult.Success(res.data.referral)
                else ApiResult.Error(res.data.error ?: "Could not create referral.")
            }
            is ApiResult.Unauthorized -> ApiResult.Unauthorized
            is ApiResult.Error -> res
        }
    }

    suspend fun fetchAppointments(): ApiResult<List<DnaAppointment>> {
        return when (val res = api.getJson("/api/dna-appointments", deserializer = AppointmentsEnvelope.serializer())) {
            is ApiResult.Success -> {
                _cachedAppointments.value = res.data.appointments
                ApiResult.Success(res.data.appointments)
            }
            is ApiResult.Unauthorized -> ApiResult.Unauthorized
            is ApiResult.Error -> res
        }
    }

    suspend fun requestDnaAppointment(patientName: String, analysisType: String): ApiResult<DnaAppointment?> {
        val body = buildJsonObject {
            put("patientName", patientName.trim())
            put("analysisType", analysisType.trim())
        }.toString()
        return when (val res = api.postJson("/api/dna-appointments", body, AppointmentsEnvelope.serializer())) {
            is ApiResult.Success -> {
                if (res.data.success) ApiResult.Success(res.data.appointment)
                else ApiResult.Error(res.data.error ?: "Could not submit DNA analysis request.")
            }
            is ApiResult.Unauthorized -> ApiResult.Unauthorized
            is ApiResult.Error -> res
        }
    }

    suspend fun fetchPatients(): ApiResult<List<PatientSummary>> {
        return when (val res = api.getJson("/api/patients", deserializer = PatientsEnvelope.serializer())) {
            is ApiResult.Success -> {
                _cachedPatients.value = res.data.patients
                ApiResult.Success(res.data.patients)
            }
            is ApiResult.Unauthorized -> ApiResult.Unauthorized
            is ApiResult.Error -> res
        }
    }

    suspend fun uploadDnaFile(
        fileName: String,
        bytes: ByteArray,
        mimeType: String,
        isResearcher: Boolean,
        patientId: String? = null
    ): ApiResult<UploadFileResponse> {
        val ext = fileName.substringAfterLast('.', "fasta").lowercase()
        val path = if (isResearcher) "/api/files" else "/api/user/upload"
        val fields = buildMap {
            if (isResearcher) {
                put("fileType", ext)
                put("visibility", "private")
            } else if (!patientId.isNullOrBlank()) {
                put("patientId", patientId)
            }
        }
        return when (val res = api.uploadMultipart(path, fileName, bytes, mimeType, fields, UploadFileResponse.serializer())) {
            is ApiResult.Success -> {
                if (res.data.ok || res.data.success) ApiResult.Success(res.data)
                else ApiResult.Error(res.data.error ?: res.data.message ?: "Upload failed.")
            }
            is ApiResult.Unauthorized -> ApiResult.Unauthorized
            is ApiResult.Error -> res
        }
    }

    suspend fun fetchPredictions(): ApiResult<PredictionsEnvelope> {
        return api.getJson("/api/predictions", deserializer = PredictionsEnvelope.serializer(), allowSlowColdStart = true)
    }

    suspend fun fetchPharmacogenomics(): ApiResult<PharmacogenomicsProfile> {
        return api.getJson(
            "/api/copilot/pharmacogenomics",
            deserializer = PharmacogenomicsProfile.serializer(),
            allowSlowColdStart = true
        )
    }

    suspend fun fetchCollabStats(): ApiResult<CollabStatsData> {
        return when (val res = api.getJson("/api/collaboration/stats", deserializer = CollaborationStatsEnvelope.serializer())) {
            is ApiResult.Success -> {
                val payload = res.data.data
                if (payload != null) ApiResult.Success(payload)
                else ApiResult.Error(res.data.error ?: "No collaboration data available.")
            }
            is ApiResult.Unauthorized -> ApiResult.Unauthorized
            is ApiResult.Error -> res
        }
    }

    suspend fun fetchHypotheses(): ApiResult<List<HypothesisItem>> {
        return when (val res = api.getJson("/api/collaboration/hypotheses", deserializer = HypothesesEnvelope.serializer())) {
            is ApiResult.Success -> ApiResult.Success(res.data.data)
            is ApiResult.Unauthorized -> ApiResult.Unauthorized
            is ApiResult.Error -> res
        }
    }

    suspend fun createHypothesis(title: String): ApiResult<HypothesisItem?> {
        val body = buildJsonObject { put("title", title.trim()) }.toString()
        return when (val res = api.postJson("/api/collaboration/hypotheses", body, HypothesisCreateEnvelope.serializer())) {
            is ApiResult.Success -> {
                if (res.data.success) ApiResult.Success(res.data.data)
                else ApiResult.Error(res.data.error ?: "Could not create hypothesis.")
            }
            is ApiResult.Unauthorized -> ApiResult.Unauthorized
            is ApiResult.Error -> res
        }
    }

    suspend fun fetchUnreadMessages(): ApiResult<Int> {
        return when (val res = api.getJson("/api/chat/unread", deserializer = UnreadMessagesEnvelope.serializer())) {
            is ApiResult.Success -> ApiResult.Success(res.data.unread.values.sum())
            is ApiResult.Unauthorized -> ApiResult.Unauthorized
            is ApiResult.Error -> res
        }
    }

    suspend fun checkServicesHealth(
        forceRefresh: Boolean = false,
        onProgress: ((List<ServiceHealth>) -> Unit)? = null
    ): List<ServiceHealth> = healthMutex.withLock {
        val current = _cachedServices.value
        val now = System.currentTimeMillis()
        if (!forceRefresh && current.size == 3 && now - lastHealthCheckMs < HEALTH_TTL_MS) {
            onProgress?.invoke(current)
            return current
        }

        val targets = listOf(
            "GeneHub Web API" to "${ApiConfig.webBaseUrl}/",
            "Genomics Engine" to "${ApiConfig.genomicsBaseUrl}/health",
            "Epidemiology Engine" to "${ApiConfig.epidemiologyBaseUrl}/health"
        )
        val results = arrayOfNulls<ServiceHealth>(targets.size)

        coroutineScope {
            targets.forEachIndexed { idx, (name, url) ->
                launch {
                    val health = api.pingService(name, url)
                    val snapshot = synchronized(results) {
                        results[idx] = health
                        results.filterNotNull()
                    }
                    _cachedServices.value = snapshot
                    onProgress?.invoke(snapshot)
                }
            }
        }

        lastHealthCheckMs = System.currentTimeMillis()
        _cachedServices.value
    }

    private companion object {
        const val HEALTH_TTL_MS = 30_000L
        const val OUTBREAK_TTL_MS = 5 * 60_000L
    }
}
