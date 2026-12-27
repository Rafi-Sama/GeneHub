package com.genehub.app.data.api

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    data class Error(val message: String, val code: Int? = null) : ApiResult<Nothing>
    data object Unauthorized : ApiResult<Nothing>
}

// ── Dashboard Overview (/api/dashboard/overview) ──────────────────────────

@Immutable
@Serializable
data class OverviewEnvelope(
    val success: Boolean = false,
    val data: OverviewData? = null,
    val error: String? = null
)

@Immutable
@Serializable
data class OverviewData(
    val genesAnalyzed: String = "0",
    val analyzedNote: String = "sequences analyzed",
    val mutationCount: Int = 0,
    val urgentMarkers: Int = 0,
    val riskLevel: String = "Low",
    val avgConfidence: Double = 0.0,
    val insightBanner: InsightBanner = InsightBanner(),
    val recentActivity: List<ActivityItem> = emptyList(),
    val healthTrend: Map<String, List<Int>> = emptyMap()
)

@Immutable
@Serializable
data class InsightBanner(
    val title: String = "AI Insight · Gathering Data",
    val text: String = "Processing recent genomic cohorts to determine baseline risk factors.",
    val organism: String = "None"
)

@Immutable
@Serializable
data class ActivityItem(
    val action: String = "",
    val file: String = "",
    val time: String = "",
    val status: String = "",
    val type: String = "analysis"
)

// ── Outbreak Forecast (/api/outbreak) ─────────────────────────────────────

@Immutable
@Serializable
data class OutbreakEnvelope(
    val success: Boolean = false,
    val cached: Boolean = false,
    val data: OutbreakData? = null,
    val error: String? = null
)

@Immutable
@Serializable
data class OutbreakData(
    @SerialName("historical_points") val historicalPoints: List<Double> = emptyList(),
    @SerialName("future_points") val futurePoints: List<Double> = emptyList(),
    @SerialName("future_points_lower") val futurePointsLower: List<Double> = emptyList(),
    @SerialName("future_points_upper") val futurePointsUpper: List<Double> = emptyList(),
    @SerialName("alert_stats") val alertStats: List<AlertStat> = emptyList()
)

@Immutable
@Serializable
data class AlertStat(
    val label: String = "",
    val value: String = "",
    val color: String? = null
)

// ── Reports & History (/api/reports, /api/analysis/history) ───────────────

@Immutable
@Serializable
data class ReportsEnvelope(
    val success: Boolean = false,
    val reports: List<ClinicalReport> = emptyList(),
    val error: String? = null
)

@Immutable
@Serializable
data class ClinicalReport(
    val id: String = "",
    val name: String = "Clinical Report",
    @SerialName("patient_id") val patientId: String? = null,
    @SerialName("size_bytes") val sizeBytes: Long? = null,
    val status: String = "ready",
    @SerialName("created_at") val createdAt: String = ""
)

@Immutable
@Serializable
data class GenerateReportResponse(
    val success: Boolean = false,
    val report: ClinicalReport? = null,
    val error: String? = null
)

@Immutable
@Serializable
data class AnalysisHistoryEnvelope(
    val success: Boolean = false,
    val history: List<AnalysisHistoryItem> = emptyList(),
    val error: String? = null
)

@Immutable
@Serializable
data class AnalysisHistoryItem(
    val id: String = "",
    val status: String = "completed",
    @SerialName("match_percentage") val matchPercentage: Double? = null,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("query_name") val queryName: String = "",
    @SerialName("ref_name") val refName: String = ""
)

// ── Profile (/api/profile) ────────────────────────────────────────────────

@Immutable
@Serializable
data class ProfileEnvelope(
    val profile: UserProfile? = null,
    val error: String? = null
)

@Immutable
@Serializable
data class UserProfile(
    val id: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val email: String = "",
    val accountCategory: String = "patient",
    val bio: String? = null,
    val jobTitle: String? = null,
    val avatarUrl: String? = null,
    val phone: String? = null,
    val organization: String? = null,
    val emailVerified: String? = null,
    val createdAt: String? = null,
    val lastLoginAt: String? = null,
    val researchOptIn: Boolean = false,
    val dnaFilesCount: Int = 0,
    val analysesCount: Int = 0
) {
    val fullName: String
        get() = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ").ifBlank { email }

    val initials: String
        get() = "${firstName.firstOrNull() ?: ""}${lastName.firstOrNull() ?: ""}"
            .uppercase()
            .ifBlank { email.firstOrNull()?.uppercase() ?: "G" }

    val roleLabel: String
        get() = when (accountCategory.lowercase()) {
            "researcher" -> "Researcher"
            "caregiver" -> "Care Coordinator"
            "clinician" -> "Clinician"
            "lab_staff" -> "Lab Staff"
            else -> "Patient"
        }
}

@Immutable
@Serializable
data class UpdateProfileRequest(
    val firstName: String? = null,
    val lastName: String? = null,
    val bio: String? = null,
    val jobTitle: String? = null,
    val organization: String? = null,
    val researchOptIn: Boolean? = null
)

// ── Notifications (/api/notifications) ────────────────────────────────────

@Immutable
@Serializable
data class NotificationsEnvelope(
    val notifications: List<AppNotification> = emptyList(),
    val error: String? = null
)

@Immutable
@Serializable
data class AppNotification(
    val id: String = "",
    val title: String = "",
    val message: String = "",
    @SerialName("is_read") val isRead: Boolean = false,
    @SerialName("created_at") val createdAt: String = ""
)

// ── Live Service Diagnostics ──────────────────────────────────────────────

@Immutable
data class ServiceHealth(
    val name: String,
    val url: String,
    val isHealthy: Boolean,
    val latencyMs: Long,
    val detail: String
)

// ── Auth State Result ─────────────────────────────────────────────────────

data class AuthOutcome(
    val success: Boolean,
    val sessionToken: String? = null,
    val portalPath: String? = null,
    val message: String? = null
)

// ── DNA Files & Uploads (/api/files/list, /api/user/upload, /api/files) ───

@Immutable
@Serializable
data class FilesListEnvelope(
    val success: Boolean = false,
    val files: List<DnaFileItem> = emptyList(),
    val error: String? = null
)

@Immutable
@Serializable
data class DnaFileItem(
    val id: String = "",
    val name: String = "",
    val size: Long? = null,
    val status: String = "success",
    val progress: Int? = null,
    @SerialName("storage_path") val storagePath: String? = null,
    @SerialName("created_at") val createdAt: String = ""
)

@Immutable
@Serializable
data class UploadFileResponse(
    val ok: Boolean = false,
    val success: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val id: String? = null,
    val analysisId: String? = null,
    val fileName: String? = null
)

// ── Patients (/api/patients) ──────────────────────────────────────────────

@Immutable
@Serializable
data class PatientsEnvelope(
    val success: Boolean = false,
    val patients: List<PatientSummary> = emptyList(),
    val error: String? = null
)

@Immutable
@Serializable
data class PatientSummary(
    val id: String = "",
    @SerialName("first_name") val firstName: String = "",
    @SerialName("last_name") val lastName: String = "",
    val email: String = ""
) {
    val displayName: String
        get() = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ").ifBlank { email }
}

// ── Specialist Referrals (/api/specialist-referrals) ──────────────────────

@Immutable
@Serializable
data class ReferralsEnvelope(
    val success: Boolean = false,
    val referrals: List<SpecialistReferral> = emptyList(),
    val referral: SpecialistReferral? = null,
    val error: String? = null
)

@Immutable
@Serializable
data class SpecialistReferral(
    val id: String = "",
    @SerialName("patient_id") val patientId: String = "",
    @SerialName("coordinator_id") val coordinatorId: String = "",
    @SerialName("specialist_name") val specialistName: String = "",
    @SerialName("specialist_type") val specialistType: String = "",
    @SerialName("hospital_name") val hospitalName: String = "",
    @SerialName("created_at") val createdAt: String = ""
)

// ── DNA Appointments (/api/dna-appointments) ──────────────────────────────

@Immutable
@Serializable
data class AppointmentsEnvelope(
    val success: Boolean = false,
    val appointments: List<DnaAppointment> = emptyList(),
    val appointment: DnaAppointment? = null,
    val error: String? = null
)

@Immutable
@Serializable
data class DnaAppointment(
    val id: String = "",
    @SerialName("patient_id") val patientId: String = "",
    @SerialName("patient_name") val patientName: String = "",
    @SerialName("analysis_type") val analysisType: String = "",
    val status: String = "pending",
    @SerialName("created_at") val createdAt: String = ""
)

// ── AI Predictions (/api/predictions) ─────────────────────────────────────

@Immutable
@Serializable
data class PredictionsEnvelope(
    val success: Boolean = false,
    val predictions: List<DiseasePrediction> = emptyList(),
    val meta: PredictionMeta? = null,
    val status: String? = null,
    val error: String? = null
)

@Immutable
@Serializable
data class DiseasePrediction(
    val disease: String = "",
    val condition: String = "",
    val risk: String = "",
    @SerialName("risk_level") val riskLevel: String = "",
    val probability: Double? = null,
    val score: Double? = null,
    val confidence: Double? = null,
    val summary: String? = null,
    val description: String? = null
) {
    val label: String get() = disease.ifBlank { condition }.ifBlank { "Condition" }
    val level: String get() = riskLevel.ifBlank { risk }.ifBlank { "Moderate" }
    val pct: Double? get() = (probability ?: score)?.let { if (it <= 1.0) it * 100.0 else it }
    val detail: String get() = summary?.ifBlank { null } ?: description.orEmpty()
}

@Immutable
@Serializable
data class PredictionMeta(
    val fileName: String? = null,
    val matchPct: Double? = null,
    val mutationCount: Int = 0,
    val organism: String? = null
)

// ── Pharmacogenomics (/api/copilot/pharmacogenomics) ──────────────────────

@Immutable
@Serializable
data class PharmacogenomicsProfile(
    val hasData: Boolean = false,
    val fileName: String? = null,
    val source: String = "",
    val mode: String = "no_data",
    val coverage: PharmaCoverage = PharmaCoverage(),
    val metabolicProfile: List<MetabolicEnzyme> = emptyList(),
    val favorable: List<DrugRecommendation> = emptyList(),
    val avoid: List<DrugRecommendation> = emptyList(),
    val error: String? = null
)

@Immutable
@Serializable
data class PharmaCoverage(
    val pharmacogeneVariants: Int = 0,
    val totalVariants: Int = 0,
    val genesTested: Int = 0,
    val genesWithFindings: Int = 0
)

@Immutable
@Serializable
data class MetabolicEnzyme(
    val enzyme: String = "",
    val geneFullName: String = "",
    val status: String = "",
    val diplotype: String = "",
    val description: String = ""
)

@Immutable
@Serializable
data class DrugRecommendation(
    val name: String = "",
    val gene: String = "",
    val score: Double? = null,
    val note: String = "",
    val cpicLevel: String = "",
    val fdaWarning: Boolean = false,
    val dosingGuidance: String = ""
)

// ── Collaboration (/api/collaboration/stats, /hypotheses) ─────────────────

@Immutable
@Serializable
data class CollaborationStatsEnvelope(
    val success: Boolean = false,
    val data: CollabStatsData? = null,
    val error: String? = null
)

@Immutable
@Serializable
data class CollabStatsData(
    val impactStats: CollabImpactStats = CollabImpactStats(),
    val streams: List<CollabStreamItem> = emptyList(),
    val runningCount: Int = 0
)

@Immutable
@Serializable
data class CollabImpactStats(
    val activeResearchers: Int = 0,
    val sharedDatasets: Int = 0,
    val pipelinesExecuted: Int = 0,
    val variantsIdentified: Int = 0,
    val collabScore: Int = 0
)

@Immutable
@Serializable
data class CollabStreamItem(
    val id: Long = 0,
    val type: String = "data",
    val author: String = "",
    val desc: String = "",
    val time: String = ""
)

@Immutable
@Serializable
data class HypothesesEnvelope(
    val success: Boolean = false,
    val data: List<HypothesisItem> = emptyList(),
    val error: String? = null
)

@Immutable
@Serializable
data class HypothesisCreateEnvelope(
    val success: Boolean = false,
    val data: HypothesisItem? = null,
    val error: String? = null
)

@Immutable
@Serializable
data class HypothesisItem(
    val id: String = "",
    val title: String = "",
    val confidence: Int = 50,
    val version: Int = 1,
    val comments: Int = 0,
    val lastEdited: String = ""
)

// ── Messages Unread (/api/chat/unread) ────────────────────────────────────

@Immutable
@Serializable
data class UnreadMessagesEnvelope(
    val unread: Map<String, Int> = emptyMap(),
    val error: String? = null
)
