package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class SocialPlatform(val label: String) {
    YOUTUBE("YouTube"),
    INSTAGRAM("Instagram"),
    FACEBOOK("Facebook");

    companion object {
        fun fromRaw(raw: String?): SocialPlatform =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: YOUTUBE
    }
}

enum class ContentFormat(val label: String, val aspectRatio: String) {
    SHORTS("YouTube Shorts", "9:16"),
    REELS("Reels", "9:16"),
    STANDARD_VIDEO("Standard Video", "16:9");

    companion object {
        fun fromRaw(raw: String?): ContentFormat =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SHORTS
    }
}

enum class ContentLanguage(val label: String, val localeTag: String) {
    EN("English", "en-US"),
    HI("Hindi", "hi-IN"),
    HINGLISH("Hinglish", "hi-IN");

    companion object {
        fun fromRaw(raw: String?): ContentLanguage =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: EN
    }
}

@Keep
@IgnoreExtraProperties
data class OwnerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    val role: String = "OWNER",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConnectedAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val platform: String = "YOUTUBE",
    val accountHandle: String = "",
    val displayName: String = "",
    val externalAccountId: String? = null,
    val status: String = "DISCONNECTED",
    val permissionsSummary: String? = null,
    val followerCount: Long = 0L,
    val videoCount: Long = 0L,
    val lastSyncedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ApiConfigRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val provider: String = "GEMINI_AI_LOGIC",
    val configured: Boolean = false,
    val connected: Boolean = false,
    val permissionStatus: String = "Not configured",
    val maskedHint: String? = null,
    val endpointUrl: String? = null,
    val lastSuccessAtMillis: Long = 0L,
    val lastError: String? = null,
    val monthlyUsageUnits: Long = 0L,
    val estimatedSpendUsd: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AutomationSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val autopilotEnabled: Boolean = false,
    val youtubeEnabled: Boolean = true,
    val instagramEnabled: Boolean = true,
    val facebookEnabled: Boolean = true,
    val dailyPublishLimit: Long = 3L,
    val dailySpendLimitUsd: Double = 10.0,
    val preferredLanguage: String = "HINGLISH",
    val voiceGender: String = "FEMALE",
    val voiceSpeed: Double = 1.0,
    val maxVideoDurationSec: Long = 60L,
    val autoReplyLowRisk: Boolean = false,
    val requireApprovalSensitive: Boolean = true,
    val spamAutoHide: Boolean = true,
    val syntheticDisclosureEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContentIdea(
    @DocumentId val id: String = "",
    val userId: String = "",
    val topic: String = "",
    val platform: String = "YOUTUBE",
    val format: String = "SHORTS",
    val language: String = "HINGLISH",
    val opportunityScore: Long = 0L,
    val reasoning: String = "",
    val targetAudienceSegment: String? = null,
    val trendSignal: String? = null,
    val status: String = "PROPOSED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VideoProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ideaId: String? = null,
    val title: String = "",
    val platform: String = "YOUTUBE",
    val format: String = "SHORTS",
    val language: String = "HINGLISH",
    val hook: String? = null,
    val scriptBody: String = "",
    val cta: String? = null,
    val hashtags: List<String> = emptyList(),
    val thumbnailPrompt: String? = null,
    val localVideoPath: String? = null,
    val localThumbnailPath: String? = null,
    val localAudioPath: String? = null,
    val durationSec: Long = 0L,
    val aspectRatio: String = "9:16",
    val voiceGender: String = "FEMALE",
    val voiceSpeed: Double = 1.0,
    val status: String = "SCRIPT_READY",
    val policyScore: Long = 0L,
    val policyNotes: String? = null,
    val syntheticDisclosed: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublishingJob(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val platform: String = "YOUTUBE",
    val format: String = "SHORTS",
    val title: String = "",
    val caption: String? = null,
    val hashtags: List<String> = emptyList(),
    val scheduledTimeMillis: Long = 0L,
    val status: String = "QUEUED",
    val retryCount: Long = 0L,
    val remoteMediaId: String? = null,
    val remoteUrl: String? = null,
    val errorMessage: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AudienceComment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val platform: String = "YOUTUBE",
    val authorName: String = "",
    val commentText: String = "",
    val languageDetected: String? = null,
    val category: String = "QUESTION",
    val riskLevel: String = "LOW",
    val suggestedReply: String? = null,
    val finalReply: String? = null,
    val status: String = "PENDING",
    val remoteCommentId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AnalyticsSnapshot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val platform: String = "YOUTUBE",
    val periodLabel: String = "Last 28 Days",
    val views: Long = 0L,
    val watchTimeMinutes: Long = 0L,
    val avgViewDurationSec: Long = 0L,
    val retentionPercent: Double = 0.0,
    val likes: Long = 0L,
    val shares: Long = 0L,
    val saves: Long = 0L,
    val commentsCount: Long = 0L,
    val followerDelta: Long = 0L,
    val completionRatePercent: Double = 0.0,
    val topTopics: List<String> = emptyList(),
    val bestHourUtc: Long = 14L,
    val source: String = "LOCAL_TRACKED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MonetizationStatusRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val platform: String = "YOUTUBE",
    val statusLabel: String = "NOT CONFIGURED",
    val eligibleFeatures: List<String> = emptyList(),
    val subscribersOrFollowers: Long = 0L,
    val requiredFollowers: Long = 1000L,
    val watchHoursOrViews: Long = 0L,
    val requiredWatchHoursOrViews: Long = 4000L,
    val estimatedRevenueUsd: Double = 0.0,
    val revenuePeriodLabel: String = "Last 30 Days",
    val revenueSourceNote: String = "Connect official account to sync",
    val policyWarningsCount: Long = 0L,
    val missingRequirements: List<String> = emptyList(),
    val nextSteps: List<String> = emptyList(),
    val checkedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PolicyCheckRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val platform: String = "YOUTUBE",
    val passed: Boolean = false,
    val overallVerdict: String = "WARNING",
    val scriptCheckPassed: Boolean = false,
    val mediaLicensingCheckPassed: Boolean = false,
    val captionHashtagCheckPassed: Boolean = false,
    val syntheticDisclosurePassed: Boolean = false,
    val violations: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
    val checkedDateIso: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiMemoryRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val memoryType: String = "STRATEGY_RULE",
    val topic: String = "",
    val platform: String? = null,
    val outcomeScore: Long = 50L,
    val summary: String = "",
    val lessonLearned: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivityLogRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "AUTOPILOT",
    val severity: String = "INFO",
    val title: String = "",
    val message: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EarningStreamRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val streamType: String = "AFFILIATE",
    val platform: String = "YOUTUBE",
    val actionUrl: String? = null,
    val ctaText: String = "",
    val loggedRevenueUsd: Double = 0.0,
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
