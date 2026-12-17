package com.example.data.firestore

import android.content.Context
import com.example.R
import com.example.data.model.ActivityLogRecord
import com.example.data.model.AiMemoryRecord
import com.example.data.model.AnalyticsSnapshot
import com.example.data.model.ApiConfigRecord
import com.example.data.model.AudienceComment
import com.example.data.model.AutomationSettings
import com.example.data.model.ConnectedAccount
import com.example.data.model.ContentIdea
import com.example.data.model.EarningStreamRecord
import com.example.data.model.MonetizationStatusRecord
import com.example.data.model.OwnerProfile
import com.example.data.model.PolicyCheckRecord
import com.example.data.model.PublishingJob
import com.example.data.model.VideoProject
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class ShivamFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Owner must be signed in with Google before accessing Shivam AI data.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> observeCollection(
        userId: String,
        collectionName: String,
        clazz: Class<T>,
        orderByCreatedDesc: Boolean = true
    ): Flow<List<T>> = flow {
        val path = "users/$userId/$collectionName"
        val base = userDoc(userId).collection(collectionName)
        val query: Query = if (orderByCreatedDesc) {
            base.orderBy("createdAt", Query.Direction.DESCENDING)
        } else {
            base
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAutomationSettings(userId: String): Flow<AutomationSettings> = flow {
        val path = "users/$userId/automation_settings/default"
        emitAll(
            userDoc(userId).collection("automation_settings").document("default")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        AutomationSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: AutomationSettings(userId = userId)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeConnectedAccounts(userId: String): Flow<List<ConnectedAccount>> =
        observeCollection(userId, "connected_accounts", ConnectedAccount::class.java, orderByCreatedDesc = false)

    fun observeApiConfigs(userId: String): Flow<List<ApiConfigRecord>> =
        observeCollection(userId, "api_configs", ApiConfigRecord::class.java, orderByCreatedDesc = false)

    fun observeContentIdeas(userId: String): Flow<List<ContentIdea>> =
        observeCollection(userId, "content_ideas", ContentIdea::class.java)

    fun observeVideoProjects(userId: String): Flow<List<VideoProject>> =
        observeCollection(userId, "video_projects", VideoProject::class.java)

    fun observePublishingQueue(userId: String): Flow<List<PublishingJob>> =
        observeCollection(userId, "publishing_queue", PublishingJob::class.java)

    fun observeComments(userId: String): Flow<List<AudienceComment>> =
        observeCollection(userId, "comments", AudienceComment::class.java)

    fun observeAnalyticsSnapshots(userId: String): Flow<List<AnalyticsSnapshot>> =
        observeCollection(userId, "analytics_snapshots", AnalyticsSnapshot::class.java)

    fun observeMonetizationStatus(userId: String): Flow<List<MonetizationStatusRecord>> =
        observeCollection(userId, "monetization_status", MonetizationStatusRecord::class.java, orderByCreatedDesc = false)

    fun observePolicyChecks(userId: String): Flow<List<PolicyCheckRecord>> =
        observeCollection(userId, "policy_checks", PolicyCheckRecord::class.java)

    fun observeAiMemory(userId: String): Flow<List<AiMemoryRecord>> =
        observeCollection(userId, "ai_memory", AiMemoryRecord::class.java)

    fun observeActivityLogs(userId: String): Flow<List<ActivityLogRecord>> =
        observeCollection(userId, "activity_logs", ActivityLogRecord::class.java)

    fun observeEarningStreams(userId: String): Flow<List<EarningStreamRecord>> =
        observeCollection(userId, "earning_streams", EarningStreamRecord::class.java)

    suspend fun ensureOwnerBootstrapped(
        displayName: String,
        email: String?,
        photoUrl: String?
    ): Result<Unit> = runCatchingFirestore(OperationType.WRITE, "users") {
        val uid = requireUserId()
        val profileRef = userDoc(uid)
        val existingProfile = profileRef.get().await()
        if (!existingProfile.exists()) {
            val payload = mapOf(
                "userId" to uid,
                "displayName" to displayName.ifBlank { "Owner" }.take(120),
                "email" to email?.take(200),
                "photoUrl" to photoUrl?.take(500),
                "role" to "OWNER",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            profileRef.set(payload).await()
        }

        val settingsRef = userDoc(uid).collection("automation_settings").document("default")
        if (!settingsRef.get().await().exists()) {
            val settingsPayload = mapOf(
                "userId" to uid,
                "autopilotEnabled" to false,
                "youtubeEnabled" to true,
                "instagramEnabled" to true,
                "facebookEnabled" to true,
                "dailyPublishLimit" to 3L,
                "dailySpendLimitUsd" to 10.0,
                "preferredLanguage" to "HINGLISH",
                "voiceGender" to "FEMALE",
                "voiceSpeed" to 1.0,
                "maxVideoDurationSec" to 60L,
                "autoReplyLowRisk" to false,
                "requireApprovalSensitive" to true,
                "spamAutoHide" to true,
                "syntheticDisclosureEnabled" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            settingsRef.set(settingsPayload).await()
        }

        // Seed honest initial API configuration & monetization status records if absent
        val geminiDoc = userDoc(uid).collection("api_configs").document("GEMINI_AI_LOGIC")
        if (!geminiDoc.get().await().exists()) {
            val providers = listOf(
                Triple("GEMINI_AI_LOGIC", true, "Active via Firebase App Check (no API key required)"),
                Triple("GOOGLE_OAUTH", false, "Not configured — add Google OAuth Client ID"),
                Triple("YOUTUBE_API", false, "Not configured — YouTube Data & Analytics v3"),
                Triple("META_APP", false, "Not configured — add Meta App ID"),
                Triple("INSTAGRAM_API", false, "Not configured — Professional IG account required"),
                Triple("FACEBOOK_API", false, "Not configured — Facebook Page token required"),
                Triple("TTS_PROVIDER", true, "Android On-Device Neural TTS Active (HI/EN)"),
                Triple("VIDEO_WORKER", true, "On-Device MediaCodec MP4 Engine Active (Cloud Worker Optional)"),
                Triple("CLOUD_STORAGE", false, "Not configured — Local App Vault active")
            )
            providers.forEach { (provider, active, statusText) ->
                userDoc(uid).collection("api_configs").document(provider).set(
                    mapOf(
                        "userId" to uid,
                        "provider" to provider,
                        "configured" to active,
                        "connected" to active,
                        "permissionStatus" to statusText.take(200),
                        "monthlyUsageUnits" to 0L,
                        "estimatedSpendUsd" to 0.0,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }

        val ytMonetization = userDoc(uid).collection("monetization_status").document("YOUTUBE")
        if (!ytMonetization.get().await().exists()) {
            val monetizationSeeds = listOf(
                Triple("YOUTUBE", 1000L, 4000L),
                Triple("INSTAGRAM", 10000L, 100000L),
                Triple("FACEBOOK", 10000L, 600000L)
            )
            monetizationSeeds.forEach { (platform, reqFollowers, reqViews) ->
                userDoc(uid).collection("monetization_status").document(platform).set(
                    mapOf(
                        "userId" to uid,
                        "platform" to platform,
                        "statusLabel" to "NOT CONFIGURED — Connect Account",
                        "eligibleFeatures" to emptyList<String>(),
                        "subscribersOrFollowers" to 0L,
                        "requiredFollowers" to reqFollowers,
                        "watchHoursOrViews" to 0L,
                        "requiredWatchHoursOrViews" to reqViews,
                        "estimatedRevenueUsd" to 0.0,
                        "revenuePeriodLabel" to "Last 30 Days",
                        "revenueSourceNote" to if (platform == "YOUTUBE") "Connect YouTube OAuth to sync analytics" else "Payouts managed in Meta Business Suite",
                        "policyWarningsCount" to 0L,
                        "missingRequirements" to listOf("Connect $platform account via OAuth to verify real eligibility"),
                        "nextSteps" to listOf("Open Connected Accounts and complete OAuth authorization"),
                        "checkedAtMillis" to System.currentTimeMillis(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    suspend fun updateAutomationSettings(updates: Map<String, Any>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/automation_settings/default"
        return runCatchingFirestore(OperationType.UPDATE, path) {
            val payload = updates.toMutableMap()
            payload["updatedAt"] = FieldValue.serverTimestamp()
            userDoc(uid).collection("automation_settings").document("default").update(payload).await()
        }
    }

    suspend fun upsertConnectedAccount(account: ConnectedAccount): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = account.id.ifBlank { account.platform }
        val path = "users/$uid/connected_accounts/$docId"
        return runCatchingFirestore(OperationType.WRITE, path) {
            val ref = userDoc(uid).collection("connected_accounts").document(docId)
            val existing = ref.get().await()
            if (existing.exists()) {
                val updates = mapOf(
                    "accountHandle" to account.accountHandle.take(120),
                    "displayName" to account.displayName.take(150),
                    "externalAccountId" to account.externalAccountId?.take(200),
                    "status" to account.status,
                    "permissionsSummary" to account.permissionsSummary?.take(500),
                    "followerCount" to account.followerCount.coerceAtLeast(0L),
                    "videoCount" to account.videoCount.coerceAtLeast(0L),
                    "lastSyncedAtMillis" to account.lastSyncedAtMillis.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.update(updates as Map<String, Any>).await()
            } else {
                val createMap = mapOf(
                    "userId" to uid,
                    "platform" to account.platform,
                    "accountHandle" to account.accountHandle.ifBlank { "@unconnected" }.take(120),
                    "displayName" to account.displayName.ifBlank { account.platform }.take(150),
                    "externalAccountId" to account.externalAccountId?.take(200),
                    "status" to account.status,
                    "permissionsSummary" to account.permissionsSummary?.take(500),
                    "followerCount" to account.followerCount.coerceAtLeast(0L),
                    "videoCount" to account.videoCount.coerceAtLeast(0L),
                    "lastSyncedAtMillis" to account.lastSyncedAtMillis.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(createMap).await()
            }
        }
    }

    suspend fun upsertApiConfig(config: ApiConfigRecord): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = config.id.ifBlank { config.provider }
        val path = "users/$uid/api_configs/$docId"
        return runCatchingFirestore(OperationType.WRITE, path) {
            val ref = userDoc(uid).collection("api_configs").document(docId)
            val existing = ref.get().await()
            if (existing.exists()) {
                val updates = mapOf(
                    "configured" to config.configured,
                    "connected" to config.connected,
                    "permissionStatus" to config.permissionStatus.take(200),
                    "maskedHint" to config.maskedHint?.take(80),
                    "endpointUrl" to config.endpointUrl?.take(400),
                    "lastSuccessAtMillis" to config.lastSuccessAtMillis.coerceAtLeast(0L),
                    "lastError" to config.lastError?.take(500),
                    "monthlyUsageUnits" to config.monthlyUsageUnits.coerceAtLeast(0L),
                    "estimatedSpendUsd" to config.estimatedSpendUsd.coerceAtLeast(0.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.update(updates as Map<String, Any>).await()
            } else {
                val createMap = mapOf(
                    "userId" to uid,
                    "provider" to config.provider,
                    "configured" to config.configured,
                    "connected" to config.connected,
                    "permissionStatus" to config.permissionStatus.take(200),
                    "maskedHint" to config.maskedHint?.take(80),
                    "endpointUrl" to config.endpointUrl?.take(400),
                    "lastSuccessAtMillis" to config.lastSuccessAtMillis.coerceAtLeast(0L),
                    "lastError" to config.lastError?.take(500),
                    "monthlyUsageUnits" to config.monthlyUsageUnits.coerceAtLeast(0L),
                    "estimatedSpendUsd" to config.estimatedSpendUsd.coerceAtLeast(0.0),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(createMap).await()
            }
        }
    }

    suspend fun saveContentIdea(idea: ContentIdea): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = idea.id.ifBlank { "idea_${UUID.randomUUID().toString().take(12)}" }
        val path = "users/$uid/content_ideas/$docId"
        return runCatchingFirestoreValue(OperationType.CREATE, path) {
            val payload = mapOf(
                "userId" to uid,
                "topic" to idea.topic.take(300).ifBlank { "Untitled Topic" },
                "platform" to idea.platform,
                "format" to idea.format,
                "language" to idea.language,
                "opportunityScore" to idea.opportunityScore.coerceIn(0L, 100L),
                "reasoning" to idea.reasoning.take(1500).ifBlank { "Audience opportunity analysis" },
                "targetAudienceSegment" to idea.targetAudienceSegment?.take(300),
                "trendSignal" to idea.trendSignal?.take(300),
                "status" to idea.status,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            userDoc(uid).collection("content_ideas").document(docId).set(payload).await()
            docId
        }
    }

    suspend fun updateIdeaStatus(ideaId: String, status: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/content_ideas/$ideaId"
        return runCatchingFirestore(OperationType.UPDATE, path) {
            userDoc(uid).collection("content_ideas").document(ideaId).update(
                mapOf("status" to status, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }
    }

    suspend fun saveVideoProject(project: VideoProject): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = project.id.ifBlank { "proj_${UUID.randomUUID().toString().take(12)}" }
        val path = "users/$uid/video_projects/$docId"
        return runCatchingFirestoreValue(OperationType.CREATE, path) {
            val ref = userDoc(uid).collection("video_projects").document(docId)
            val payload = mapOf(
                "userId" to uid,
                "ideaId" to project.ideaId?.take(128),
                "title" to project.title.take(200).ifBlank { "Autonomous Video" },
                "platform" to project.platform,
                "format" to project.format,
                "language" to project.language,
                "hook" to project.hook?.take(600),
                "scriptBody" to project.scriptBody.take(10000).ifBlank { "Script pending" },
                "cta" to project.cta?.take(500),
                "hashtags" to project.hashtags.take(30),
                "thumbnailPrompt" to project.thumbnailPrompt?.take(1000),
                "localVideoPath" to project.localVideoPath?.take(500),
                "localThumbnailPath" to project.localThumbnailPath?.take(500),
                "localAudioPath" to project.localAudioPath?.take(500),
                "durationSec" to project.durationSec.coerceIn(0L, 3600L),
                "aspectRatio" to project.aspectRatio,
                "voiceGender" to project.voiceGender,
                "voiceSpeed" to project.voiceSpeed.coerceIn(0.5, 2.0),
                "status" to project.status,
                "policyScore" to project.policyScore.coerceIn(0L, 100L),
                "policyNotes" to project.policyNotes?.take(2000),
                "syntheticDisclosed" to project.syntheticDisclosed,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            docId
        }
    }

    suspend fun updateVideoProject(projectId: String, updates: Map<String, Any>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/video_projects/$projectId"
        return runCatchingFirestore(OperationType.UPDATE, path) {
            val payload = updates.toMutableMap()
            payload["updatedAt"] = FieldValue.serverTimestamp()
            userDoc(uid).collection("video_projects").document(projectId).update(payload).await()
        }
    }

    suspend fun createPublishingJob(job: PublishingJob): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = job.id.ifBlank { "pub_${UUID.randomUUID().toString().take(12)}" }
        val path = "users/$uid/publishing_queue/$docId"
        return runCatchingFirestoreValue(OperationType.CREATE, path) {
            val payload = mapOf(
                "userId" to uid,
                "projectId" to job.projectId.take(128),
                "platform" to job.platform,
                "format" to job.format,
                "title" to job.title.take(200).ifBlank { "Scheduled Upload" },
                "caption" to job.caption?.take(2500),
                "hashtags" to job.hashtags.take(30),
                "scheduledTimeMillis" to job.scheduledTimeMillis.coerceAtLeast(0L),
                "status" to job.status,
                "retryCount" to job.retryCount.coerceIn(0L, 20L),
                "remoteMediaId" to job.remoteMediaId?.take(256),
                "remoteUrl" to job.remoteUrl?.take(500),
                "errorMessage" to job.errorMessage?.take(1000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            userDoc(uid).collection("publishing_queue").document(docId).set(payload).await()
            docId
        }
    }

    suspend fun updatePublishingJob(jobId: String, updates: Map<String, Any>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/publishing_queue/$jobId"
        return runCatchingFirestore(OperationType.UPDATE, path) {
            val payload = updates.toMutableMap()
            payload["updatedAt"] = FieldValue.serverTimestamp()
            userDoc(uid).collection("publishing_queue").document(jobId).update(payload).await()
        }
    }

    suspend fun savePolicyCheck(record: PolicyCheckRecord): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = record.id.ifBlank { "pol_${UUID.randomUUID().toString().take(12)}" }
        val path = "users/$uid/policy_checks/$docId"
        return runCatchingFirestoreValue(OperationType.CREATE, path) {
            val payload = mapOf(
                "userId" to uid,
                "projectId" to record.projectId.take(128),
                "platform" to record.platform,
                "passed" to record.passed,
                "overallVerdict" to record.overallVerdict,
                "scriptCheckPassed" to record.scriptCheckPassed,
                "mediaLicensingCheckPassed" to record.mediaLicensingCheckPassed,
                "captionHashtagCheckPassed" to record.captionHashtagCheckPassed,
                "syntheticDisclosurePassed" to record.syntheticDisclosurePassed,
                "violations" to record.violations.take(20),
                "warnings" to record.warnings.take(20),
                "checkedDateIso" to record.checkedDateIso.take(40),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            userDoc(uid).collection("policy_checks").document(docId).set(payload).await()
            docId
        }
    }

    suspend fun saveComment(comment: AudienceComment): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = comment.id.ifBlank { "cmt_${UUID.randomUUID().toString().take(12)}" }
        val path = "users/$uid/comments/$docId"
        return runCatchingFirestoreValue(OperationType.CREATE, path) {
            val payload = mapOf(
                "userId" to uid,
                "platform" to comment.platform,
                "authorName" to comment.authorName.take(120).ifBlank { "Viewer" },
                "commentText" to comment.commentText.take(3000).ifBlank { "..." },
                "languageDetected" to comment.languageDetected?.take(40),
                "category" to comment.category,
                "riskLevel" to comment.riskLevel,
                "suggestedReply" to comment.suggestedReply?.take(2000),
                "finalReply" to comment.finalReply?.take(2000),
                "status" to comment.status,
                "remoteCommentId" to comment.remoteCommentId?.take(256),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            userDoc(uid).collection("comments").document(docId).set(payload).await()
            docId
        }
    }

    suspend fun updateComment(commentId: String, updates: Map<String, Any>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/comments/$commentId"
        return runCatchingFirestore(OperationType.UPDATE, path) {
            val payload = updates.toMutableMap()
            payload["updatedAt"] = FieldValue.serverTimestamp()
            userDoc(uid).collection("comments").document(commentId).update(payload).await()
        }
    }

    suspend fun saveAnalyticsSnapshot(snapshot: AnalyticsSnapshot): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = snapshot.id.ifBlank { "${snapshot.platform}_${System.currentTimeMillis()}" }
        val path = "users/$uid/analytics_snapshots/$docId"
        return runCatchingFirestore(OperationType.CREATE, path) {
            val payload = mapOf(
                "userId" to uid,
                "platform" to snapshot.platform,
                "periodLabel" to snapshot.periodLabel.take(80),
                "views" to snapshot.views.coerceAtLeast(0L),
                "watchTimeMinutes" to snapshot.watchTimeMinutes.coerceAtLeast(0L),
                "avgViewDurationSec" to snapshot.avgViewDurationSec.coerceAtLeast(0L),
                "retentionPercent" to snapshot.retentionPercent.coerceIn(0.0, 100.0),
                "likes" to snapshot.likes.coerceAtLeast(0L),
                "shares" to snapshot.shares.coerceAtLeast(0L),
                "saves" to snapshot.saves.coerceAtLeast(0L),
                "commentsCount" to snapshot.commentsCount.coerceAtLeast(0L),
                "followerDelta" to snapshot.followerDelta,
                "completionRatePercent" to snapshot.completionRatePercent.coerceIn(0.0, 100.0),
                "topTopics" to snapshot.topTopics.take(20),
                "bestHourUtc" to snapshot.bestHourUtc.coerceIn(0L, 23L),
                "source" to snapshot.source,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            userDoc(uid).collection("analytics_snapshots").document(docId).set(payload).await()
        }
    }

    suspend fun updateMonetizationStatus(record: MonetizationStatusRecord): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = record.id.ifBlank { record.platform }
        val path = "users/$uid/monetization_status/$docId"
        return runCatchingFirestore(OperationType.WRITE, path) {
            val ref = userDoc(uid).collection("monetization_status").document(docId)
            val existing = ref.get().await()
            val common = mapOf(
                "statusLabel" to record.statusLabel.take(120),
                "eligibleFeatures" to record.eligibleFeatures.take(20),
                "subscribersOrFollowers" to record.subscribersOrFollowers.coerceAtLeast(0L),
                "requiredFollowers" to record.requiredFollowers.coerceAtLeast(0L),
                "watchHoursOrViews" to record.watchHoursOrViews.coerceAtLeast(0L),
                "requiredWatchHoursOrViews" to record.requiredWatchHoursOrViews.coerceAtLeast(0L),
                "estimatedRevenueUsd" to record.estimatedRevenueUsd.coerceAtLeast(0.0),
                "revenuePeriodLabel" to record.revenuePeriodLabel.take(80),
                "revenueSourceNote" to record.revenueSourceNote.take(240),
                "policyWarningsCount" to record.policyWarningsCount.coerceAtLeast(0L),
                "missingRequirements" to record.missingRequirements.take(20),
                "nextSteps" to record.nextSteps.take(20),
                "checkedAtMillis" to record.checkedAtMillis.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.exists()) {
                ref.update(common).await()
            } else {
                val createMap = common.toMutableMap().apply {
                    put("userId", uid)
                    put("platform", record.platform)
                    put("createdAt", FieldValue.serverTimestamp())
                }
                ref.set(createMap).await()
            }
        }
    }

    suspend fun addAiMemory(memory: AiMemoryRecord): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = memory.id.ifBlank { "mem_${UUID.randomUUID().toString().take(12)}" }
        val path = "users/$uid/ai_memory/$docId"
        return runCatchingFirestoreValue(OperationType.CREATE, path) {
            val payload = mapOf(
                "userId" to uid,
                "memoryType" to memory.memoryType,
                "topic" to memory.topic.take(300).ifBlank { "General" },
                "platform" to memory.platform?.take(40),
                "outcomeScore" to memory.outcomeScore.coerceIn(0L, 100L),
                "summary" to memory.summary.take(1500).ifBlank { "Observed outcome" },
                "lessonLearned" to memory.lessonLearned.take(1500).ifBlank { "Apply insight" },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            userDoc(uid).collection("ai_memory").document(docId).set(payload).await()
            docId
        }
    }

    suspend fun logActivity(
        category: String,
        severity: String,
        title: String,
        message: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = "log_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val path = "users/$uid/activity_logs/$docId"
        return runCatchingFirestore(OperationType.CREATE, path) {
            val payload = mapOf(
                "userId" to uid,
                "category" to category,
                "severity" to severity,
                "title" to title.take(200).ifBlank { "System Event" },
                "message" to message.take(2000).ifBlank { "-" },
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            userDoc(uid).collection("activity_logs").document(docId).set(payload).await()
        }
    }

    suspend fun markLogRead(logId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/activity_logs/$logId"
        return runCatchingFirestore(OperationType.UPDATE, path) {
            userDoc(uid).collection("activity_logs").document(logId).update(
                mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }
    }

    suspend fun saveEarningStream(record: EarningStreamRecord): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = record.id.ifBlank { "earn_${UUID.randomUUID().toString().take(12)}" }
        val path = "users/$uid/earning_streams/$docId"
        return runCatchingFirestoreValue(OperationType.CREATE, path) {
            val payload = mapOf(
                "userId" to uid,
                "title" to record.title.trim().take(160).ifBlank { "Creator Offer" },
                "streamType" to record.streamType,
                "platform" to record.platform,
                "actionUrl" to record.actionUrl?.trim()?.take(500)?.takeIf { it.isNotBlank() },
                "ctaText" to record.ctaText.trim().take(1200).ifBlank { "Check pinned comment link" },
                "loggedRevenueUsd" to record.loggedRevenueUsd.coerceIn(0.0, 1000000.0),
                "status" to record.status,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            userDoc(uid).collection("earning_streams").document(docId).set(payload).await()
            docId
        }
    }

    suspend fun updateEarningStream(
        streamId: String,
        status: String,
        loggedRevenueUsd: Double
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/earning_streams/$streamId"
        return runCatchingFirestore(OperationType.UPDATE, path) {
            userDoc(uid).collection("earning_streams").document(streamId).update(
                mapOf(
                    "status" to status,
                    "loggedRevenueUsd" to loggedRevenueUsd.coerceIn(0.0, 1000000.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun deleteEarningStream(streamId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/earning_streams/$streamId"
        return runCatchingFirestore(OperationType.DELETE, path) {
            userDoc(uid).collection("earning_streams").document(streamId).delete().await()
        }
    }

    private suspend inline fun runCatchingFirestore(
        op: OperationType,
        path: String,
        crossinline block: suspend () -> Unit
    ): Result<Unit> {
        return try {
            block()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }

    private suspend inline fun <T> runCatchingFirestoreValue(
        op: OperationType,
        path: String,
        crossinline block: suspend () -> T
    ): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }
}
