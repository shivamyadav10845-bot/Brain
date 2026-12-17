package com.example.ui.state

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.EarningBlueprint
import com.example.ai.ShivamAiBrain
import com.example.autopilot.AutopilotCycleState
import com.example.autopilot.AutopilotOrchestrator
import com.example.data.firestore.ShivamFirestoreRepository
import com.example.data.firestore.unwrapFirestoreFailure
import com.example.data.model.ActivityLogRecord
import com.example.data.model.AiMemoryRecord
import com.example.data.model.AnalyticsSnapshot
import com.example.data.model.ApiConfigRecord
import com.example.data.model.AudienceComment
import com.example.data.model.AutomationSettings
import com.example.data.model.ConnectedAccount
import com.example.data.model.ContentIdea
import com.example.data.model.ContentLanguage
import com.example.data.model.EarningStreamRecord
import com.example.data.model.MonetizationStatusRecord
import com.example.data.model.PolicyCheckRecord
import com.example.data.model.PublishingJob
import com.example.data.model.SocialPlatform
import com.example.data.model.VideoProject
import com.example.media.VideoProductionEngine
import com.example.network.SocialPlatformClients
import com.example.security.SecureCredentialVault
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class BrainChatState(
    val streaming: Boolean = false,
    val lastPrompt: String = "",
    val responseText: String = "",
    val errorMessage: String? = null
)

data class StudioActionState(
    val busy: Boolean = false,
    val statusText: String? = null,
    val errorText: String? = null,
    val renderProgress: Float = 0f
)

data class EarningGeneratorState(
    val busy: Boolean = false,
    val blueprint: EarningBlueprint? = null,
    val errorMessage: String? = null
)

data class ShivamDashboardSnapshot(
    val settings: AutomationSettings = AutomationSettings(),
    val accounts: List<ConnectedAccount> = emptyList(),
    val apiConfigs: List<ApiConfigRecord> = emptyList(),
    val ideas: List<ContentIdea> = emptyList(),
    val projects: List<VideoProject> = emptyList(),
    val publishingQueue: List<PublishingJob> = emptyList(),
    val comments: List<AudienceComment> = emptyList(),
    val analytics: List<AnalyticsSnapshot> = emptyList(),
    val monetization: List<MonetizationStatusRecord> = emptyList(),
    val policyChecks: List<PolicyCheckRecord> = emptyList(),
    val memories: List<AiMemoryRecord> = emptyList(),
    val logs: List<ActivityLogRecord> = emptyList(),
    val earningStreams: List<EarningStreamRecord> = emptyList()
)

class ShivamViewModel(
    private val repository: ShivamFirestoreRepository,
    private val aiBrain: ShivamAiBrain,
    private val videoEngine: VideoProductionEngine,
    private val platformClients: SocialPlatformClients,
    private val vault: SecureCredentialVault,
    private val orchestrator: AutopilotOrchestrator,
    private val currentUserId: String,
    ownerDisplayName: String,
    ownerEmail: String?,
    ownerPhotoUrl: String?
) : ViewModel() {

    private val _bootstrapError = MutableStateFlow<String?>(null)
    val bootstrapError: StateFlow<String?> = _bootstrapError.asStateFlow()

    private val _initialSyncPending = MutableStateFlow(true)
    val initialSyncPending: StateFlow<Boolean> = _initialSyncPending.asStateFlow()

    private val _brainChat = MutableStateFlow(BrainChatState())
    val brainChat: StateFlow<BrainChatState> = _brainChat.asStateFlow()

    private val _studioState = MutableStateFlow(StudioActionState())
    val studioState: StateFlow<StudioActionState> = _studioState.asStateFlow()

    private val _earningGenState = MutableStateFlow(EarningGeneratorState())
    val earningGenState: StateFlow<EarningGeneratorState> = _earningGenState.asStateFlow()

    private val _syncingMonetization = MutableStateFlow(false)
    val syncingMonetization: StateFlow<Boolean> = _syncingMonetization.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    val autopilotState: StateFlow<AutopilotCycleState> = orchestrator.cycleState

    private var autopilotJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureOwnerBootstrapped(ownerDisplayName, ownerEmail, ownerPhotoUrl)
                .onFailure { err ->
                    _bootstrapError.value = err.localizedMessage ?: "Failed to initialize owner workspace"
                }
            _initialSyncPending.value = false
        }
        viewModelScope.launch {
            delay(4000L)
            _initialSyncPending.value = false
        }
    }

    private fun <T> safeObserve(flow: kotlinx.coroutines.flow.Flow<T>, fallback: T, label: String): kotlinx.coroutines.flow.Flow<T> =
        flow
            .onStart { emit(fallback) }
            .catch { error ->
                val msg = unwrapFirestoreFailure(error, "Failed to observe $label")
                Log.w(TAG, "Stream error on $label: $msg", error)
                _bootstrapError.value = msg
                emit(fallback)
            }

    val dashboardState: StateFlow<UiState<ShivamDashboardSnapshot>> = combine(
        safeObserve(repository.observeAutomationSettings(currentUserId), AutomationSettings(userId = currentUserId), "settings"),
        safeObserve(repository.observeConnectedAccounts(currentUserId), emptyList(), "accounts"),
        safeObserve(repository.observeApiConfigs(currentUserId), emptyList(), "api_configs"),
        safeObserve(repository.observeContentIdeas(currentUserId), emptyList(), "ideas"),
        safeObserve(repository.observeVideoProjects(currentUserId), emptyList(), "projects"),
        safeObserve(repository.observePublishingQueue(currentUserId), emptyList(), "publishing"),
        safeObserve(repository.observeComments(currentUserId), emptyList(), "comments"),
        safeObserve(repository.observeAnalyticsSnapshots(currentUserId), emptyList(), "analytics"),
        safeObserve(repository.observeMonetizationStatus(currentUserId), emptyList(), "monetization"),
        safeObserve(repository.observePolicyChecks(currentUserId), emptyList(), "policy"),
        safeObserve(repository.observeAiMemory(currentUserId), emptyList(), "memory"),
        safeObserve(repository.observeActivityLogs(currentUserId), emptyList(), "logs"),
        safeObserve(repository.observeEarningStreams(currentUserId), emptyList(), "earning_streams")
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        ShivamDashboardSnapshot(
            settings = arr[0] as AutomationSettings,
            accounts = arr[1] as List<ConnectedAccount>,
            apiConfigs = arr[2] as List<ApiConfigRecord>,
            ideas = arr[3] as List<ContentIdea>,
            projects = arr[4] as List<VideoProject>,
            publishingQueue = arr[5] as List<PublishingJob>,
            comments = arr[6] as List<AudienceComment>,
            analytics = arr[7] as List<AnalyticsSnapshot>,
            monetization = arr[8] as List<MonetizationStatusRecord>,
            policyChecks = arr[9] as List<PolicyCheckRecord>,
            memories = arr[10] as List<AiMemoryRecord>,
            logs = arr[11] as List<ActivityLogRecord>,
            earningStreams = arr[12] as List<EarningStreamRecord>
        )
    }
        .map<ShivamDashboardSnapshot, UiState<ShivamDashboardSnapshot>> { UiState.Success(it) }
        .catch { err ->
            emit(UiState.Error(unwrapFirestoreFailure(err, "Failed to sync dashboard")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Success(ShivamDashboardSnapshot(settings = AutomationSettings(userId = currentUserId)))
        )

    fun clearBanner() {
        _bannerMessage.value = null
    }

    // ==================== AUTOPILOT & SETTINGS ====================

    fun toggleAutopilot(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateAutomationSettings(mapOf("autopilotEnabled" to enabled))
                .onSuccess {
                    repository.logActivity(
                        category = "AUTOPILOT",
                        severity = "INFO",
                        title = if (enabled) "Autopilot Enabled" else "Autopilot Paused",
                        message = if (enabled) "Autonomous media cycle authorized by owner." else "Owner paused all autonomous publishing."
                    )
                }
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun updateAutomationSetting(updates: Map<String, Any>) {
        viewModelScope.launch {
            repository.updateAutomationSettings(updates)
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun runAutopilotCycleNow(snapshot: ShivamDashboardSnapshot, niche: String) {
        if (autopilotJob?.isActive == true) return
        autopilotJob = viewModelScope.launch {
            val res = orchestrator.runAutonomousCycle(
                userId = currentUserId,
                settings = snapshot.settings,
                connectedAccounts = snapshot.accounts,
                analytics = snapshot.analytics,
                comments = snapshot.comments,
                memories = snapshot.memories,
                existingQueue = snapshot.publishingQueue,
                focusNiche = niche
            )
            res.onSuccess { _bannerMessage.value = it }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Autopilot error" }
        }
    }

    fun stopAutopilotCycle() {
        autopilotJob?.cancel()
        viewModelScope.launch {
            repository.updateAutomationSettings(mapOf("autopilotEnabled" to false))
            repository.logActivity("AUTOPILOT", "WARNING", "Autopilot Stopped", "Owner aborted active task and paused automation.")
        }
    }

    // ==================== AI BRAIN & MEMORY ====================

    fun askAiBrain(prompt: String, snapshot: ShivamDashboardSnapshot) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _brainChat.value = BrainChatState(streaming = true, lastPrompt = prompt, responseText = "")
            try {
                val full = aiBrain.askStrategyBrainStream(
                    prompt = prompt,
                    memories = snapshot.memories,
                    analytics = snapshot.analytics
                ) { partial ->
                    _brainChat.value = _brainChat.value.copy(streaming = true, responseText = partial)
                }
                _brainChat.value = _brainChat.value.copy(streaming = false, responseText = full)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _brainChat.value = _brainChat.value.copy(
                    streaming = false,
                    errorMessage = e.localizedMessage ?: "AI Brain error"
                )
            }
        }
    }

    fun addManualMemory(topic: String, platform: String, summary: String, lesson: String) {
        if (topic.isBlank() || lesson.isBlank()) return
        viewModelScope.launch {
            repository.addAiMemory(
                AiMemoryRecord(
                    userId = currentUserId,
                    memoryType = "STRATEGY_RULE",
                    topic = topic,
                    platform = platform,
                    outcomeScore = 80L,
                    summary = summary.ifBlank { topic },
                    lessonLearned = lesson
                )
            ).onSuccess {
                _bannerMessage.value = "Strategy memory saved"
            }.onFailure {
                _bannerMessage.value = it.localizedMessage
            }
        }
    }

    // ==================== CONTENT STUDIO & VIDEO GENERATOR ====================

    fun discoverOpportunities(niche: String, snapshot: ShivamDashboardSnapshot) {
        viewModelScope.launch {
            _studioState.value = StudioActionState(busy = true, statusText = "Analyzing audience & trends with Gemini...")
            try {
                val lang = ContentLanguage.fromRaw(snapshot.settings.preferredLanguage)
                val proposals = aiBrain.proposeContentOpportunities(
                    focusNiche = niche,
                    preferredLanguage = lang,
                    memories = snapshot.memories,
                    analytics = snapshot.analytics,
                    recentComments = snapshot.comments
                )
                proposals.forEach { p ->
                    repository.saveContentIdea(
                        ContentIdea(
                            userId = currentUserId,
                            topic = p.topic,
                            platform = p.platform,
                            format = p.format,
                            language = p.language,
                            opportunityScore = p.opportunityScore,
                            reasoning = p.reasoning,
                            targetAudienceSegment = p.targetAudienceSegment,
                            trendSignal = p.trendSignal,
                            status = "PROPOSED"
                        )
                    )
                }
                _studioState.value = StudioActionState(busy = false, statusText = "Generated ${proposals.size} data-grounded opportunities")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _studioState.value = StudioActionState(busy = false, errorText = e.localizedMessage ?: "Opportunity discovery failed")
            }
        }
    }

    fun generateScriptProject(
        topic: String,
        platform: SocialPlatform,
        format: String,
        language: ContentLanguage,
        durationSec: Int,
        memories: List<AiMemoryRecord>,
        syntheticDisclosure: Boolean
    ) {
        if (topic.isBlank()) return
        viewModelScope.launch {
            _studioState.value = StudioActionState(busy = true, statusText = "Generating ${language.label} script with Gemini...")
            try {
                val pkg = aiBrain.generateVideoScript(topic, platform, format, language, durationSec, memories)
                val aspect = if (format == "STANDARD_VIDEO") "16:9" else "9:16"
                val projId = "proj_${System.currentTimeMillis()}"
                repository.saveVideoProject(
                    VideoProject(
                        id = projId,
                        userId = currentUserId,
                        title = pkg.title,
                        platform = platform.name,
                        format = format,
                        language = language.name,
                        hook = pkg.hook,
                        scriptBody = pkg.scriptBody,
                        cta = pkg.cta,
                        hashtags = pkg.hashtags,
                        thumbnailPrompt = pkg.thumbnailPrompt,
                        durationSec = pkg.estimatedDurationSec,
                        aspectRatio = aspect,
                        status = "SCRIPT_READY",
                        syntheticDisclosed = syntheticDisclosure
                    )
                ).onSuccess {
                    _studioState.value = StudioActionState(busy = false, statusText = "Script saved: ${pkg.title}")
                }.onFailure {
                    _studioState.value = StudioActionState(busy = false, errorText = it.localizedMessage)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _studioState.value = StudioActionState(busy = false, errorText = e.localizedMessage ?: "Script generation failed")
            }
        }
    }

    fun produceFullVideoForProject(project: VideoProject, settings: AutomationSettings) {
        viewModelScope.launch {
            _studioState.value = StudioActionState(busy = true, statusText = "Step 1/4: Generating Nano Banana 2.1 thumbnail...", renderProgress = 0.1f)
            try {
                var thumbPath = project.localThumbnailPath
                val prompt = project.thumbnailPrompt?.ifBlank { null } ?: "Futuristic visual for ${project.title}, high contrast dark studio, no text"
                runCatching {
                    val bmp = aiBrain.generateThumbnailArtwork(prompt, project.aspectRatio == "16:9")
                    thumbPath = videoEngine.saveThumbnailBitmap(project.id, bmp).absolutePath
                    bmp.recycle()
                }.onFailure { err ->
                    Log.w(TAG, "Thumbnail generation skipped/failed: ${err.message}")
                }

                _studioState.value = StudioActionState(busy = true, statusText = "Step 2/4: Synthesizing ${project.language} TTS voiceover...", renderProgress = 0.35f)
                val lang = ContentLanguage.fromRaw(project.language)
                val audioRes = videoEngine.synthesizeNarrationWav(
                    projectId = project.id,
                    scriptText = "${project.hook.orEmpty()}. ${project.scriptBody} ${project.cta.orEmpty()}",
                    language = lang,
                    voiceGender = settings.voiceGender,
                    voiceSpeed = settings.voiceSpeed
                )

                _studioState.value = StudioActionState(busy = true, statusText = "Step 3/4: Encoding H.264 MP4 (${project.aspectRatio})...", renderProgress = 0.55f)
                val renderRes = videoEngine.renderMp4Video(
                    projectId = project.id,
                    title = project.title,
                    hook = project.hook.orEmpty(),
                    scriptBody = project.scriptBody,
                    aspectRatio = project.aspectRatio,
                    thumbnailPath = thumbPath,
                    targetDurationSec = project.durationSec.toInt().coerceIn(10, 24),
                    syntheticDisclosed = settings.syntheticDisclosureEnabled,
                    onProgress = { p ->
                        _studioState.value = _studioState.value.copy(renderProgress = 0.55f + p * 0.3f)
                    }
                )

                val rendered = renderRes.getOrElse { throw it }

                _studioState.value = StudioActionState(busy = true, statusText = "Step 4/4: Running Policy Guardian audit...", renderProgress = 0.9f)
                val audit = aiBrain.auditContentPolicy(
                    platform = SocialPlatform.fromRaw(project.platform),
                    title = project.title,
                    scriptBody = project.scriptBody,
                    hashtags = project.hashtags,
                    hasSyntheticDisclosure = settings.syntheticDisclosureEnabled,
                    mediaSourceNote = "Original script + Android TTS + Gemini Nano Banana 2.1 artwork"
                )

                val newStatus = if (audit.passed && audit.overallVerdict != "BLOCKED") "POLICY_APPROVED" else "POLICY_BLOCKED"
                val updates = buildMap<String, Any> {
                    put("localVideoPath", rendered.videoFile.absolutePath)
                    thumbPath?.let { put("localThumbnailPath", it) }
                    audioRes.getOrNull()?.let { put("localAudioPath", it.absolutePath) }
                    put("durationSec", rendered.durationSec)
                    put("status", newStatus)
                    put("policyScore", audit.score)
                    put("policyNotes", audit.summary)
                }
                repository.updateVideoProject(project.id, updates)

                val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                repository.savePolicyCheck(
                    PolicyCheckRecord(
                        userId = currentUserId,
                        projectId = project.id,
                        platform = project.platform,
                        passed = audit.passed,
                        overallVerdict = audit.overallVerdict,
                        scriptCheckPassed = audit.scriptCheckPassed,
                        mediaLicensingCheckPassed = audit.mediaLicensingCheckPassed,
                        captionHashtagCheckPassed = audit.captionHashtagCheckPassed,
                        syntheticDisclosurePassed = audit.syntheticDisclosurePassed,
                        violations = audit.violations,
                        warnings = audit.warnings,
                        checkedDateIso = todayIso
                    )
                )

                _studioState.value = StudioActionState(
                    busy = false,
                    statusText = "Rendered MP4 (${rendered.width}x${rendered.height}) • Policy: ${audit.overallVerdict}",
                    renderProgress = 1f
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _studioState.value = StudioActionState(
                    busy = false,
                    errorText = e.localizedMessage ?: "Video production failed"
                )
            }
        }
    }

    // ==================== PUBLISHING MANAGER ====================

    fun scheduleProjectForPublish(
        project: VideoProject,
        connectedAccounts: List<ConnectedAccount>,
        delayMinutes: Long
    ) {
        viewModelScope.launch {
            if (project.status == "POLICY_BLOCKED") {
                _bannerMessage.value = "Blocked by Policy Guardian. Resolve violations before scheduling."
                return@launch
            }
            val accountConnected = connectedAccounts.any { it.platform == project.platform && it.status == "CONNECTED" }
            val jobStatus = if (accountConnected) "QUEUED" else "BLOCKED"
            val errMsg = if (accountConnected) null else "OAuth NOT CONFIGURED for ${project.platform}. Connect account first."

            repository.createPublishingJob(
                PublishingJob(
                    userId = currentUserId,
                    projectId = project.id,
                    platform = project.platform,
                    format = project.format,
                    title = project.title,
                    caption = "${project.hook.orEmpty()}\n\n${project.cta.orEmpty()}",
                    hashtags = project.hashtags,
                    scheduledTimeMillis = System.currentTimeMillis() + delayMinutes * 60_000L,
                    status = jobStatus,
                    errorMessage = errMsg
                )
            ).onSuccess {
                _bannerMessage.value = if (accountConnected) "Scheduled '${project.title}'" else errMsg
            }
        }
    }

    fun executePublishJobNow(job: PublishingJob, project: VideoProject?) {
        viewModelScope.launch {
            if (project?.status == "POLICY_BLOCKED") {
                repository.updatePublishingJob(job.id, mapOf("status" to "BLOCKED", "errorMessage" to "Blocked by Policy Guardian"))
                return@launch
            }
            val videoFile = project?.localVideoPath?.let { File(it) }
            if (videoFile == null || !videoFile.exists()) {
                repository.updatePublishingJob(job.id, mapOf("status" to "FAILED", "errorMessage" to "Render MP4 video in Video Generator before publishing."))
                return@launch
            }
            repository.updatePublishingJob(job.id, mapOf("status" to "UPLOADING"))

            when (SocialPlatform.fromRaw(job.platform)) {
                SocialPlatform.YOUTUBE -> {
                    val token = vault.getSecret(currentUserId, SecureCredentialVault.KEY_YOUTUBE_ACCESS_TOKEN)
                    if (token.isNullOrBlank()) {
                        repository.updatePublishingJob(job.id, mapOf("status" to "BLOCKED", "errorMessage" to "YouTube OAuth token missing. Connect YouTube first."))
                        return@launch
                    }
                    val res = platformClients.uploadYouTubeVideo(
                        accessToken = token,
                        videoFile = videoFile,
                        title = job.title,
                        description = "${job.caption.orEmpty()}\n\n${job.hashtags.joinToString(" ")}",
                        tags = job.hashtags,
                        privacyStatus = "private",
                        containsSyntheticMedia = project.syntheticDisclosed
                    )
                    res.onSuccess { pub ->
                        repository.updatePublishingJob(
                            job.id,
                            mapOf("status" to "PUBLISHED", "remoteMediaId" to pub.remoteMediaId, "remoteUrl" to pub.remoteUrl)
                        )
                        repository.logActivity("PUBLISH", "SUCCESS", "YouTube Upload Confirmed", "Published '${job.title}' (${pub.remoteUrl})")
                        _bannerMessage.value = "Published to YouTube: ${pub.remoteUrl}"
                    }.onFailure { err ->
                        repository.updatePublishingJob(
                            job.id,
                            mapOf(
                                "status" to "FAILED",
                                "retryCount" to (job.retryCount + 1L),
                                "errorMessage" to (err.localizedMessage ?: "Upload failed").take(900)
                            )
                        )
                        _bannerMessage.value = err.localizedMessage
                    }
                }
                SocialPlatform.FACEBOOK -> {
                    val pageId = vault.getSecret(currentUserId, SecureCredentialVault.KEY_FACEBOOK_PAGE_ID)
                    val token = vault.getSecret(currentUserId, SecureCredentialVault.KEY_FACEBOOK_PAGE_TOKEN)
                    if (pageId.isNullOrBlank() || token.isNullOrBlank()) {
                        repository.updatePublishingJob(job.id, mapOf("status" to "BLOCKED", "errorMessage" to "Facebook Page ID / Token not configured."))
                        return@launch
                    }
                    platformClients.publishFacebookVideo(pageId, token, videoFile, job.title, job.caption.orEmpty())
                        .onSuccess { pub ->
                            repository.updatePublishingJob(job.id, mapOf("status" to "PUBLISHED", "remoteMediaId" to pub.remoteMediaId, "remoteUrl" to pub.remoteUrl))
                            _bannerMessage.value = "Published to Facebook: ${pub.remoteUrl}"
                        }
                        .onFailure { err ->
                            repository.updatePublishingJob(job.id, mapOf("status" to "FAILED", "retryCount" to (job.retryCount + 1L), "errorMessage" to (err.localizedMessage ?: "FB error").take(900)))
                            _bannerMessage.value = err.localizedMessage
                        }
                }
                SocialPlatform.INSTAGRAM -> {
                    repository.updatePublishingJob(
                        job.id,
                        mapOf(
                            "status" to "BLOCKED",
                            "errorMessage" to "Instagram Reels Graph API requires a publicly hosted HTTPS video URL via Cloud Storage / Worker."
                        )
                    )
                    _bannerMessage.value = "Instagram Reels API requires Cloud Storage URL configured in API Configuration."
                }
            }
        }
    }

    fun cancelPublishingJob(jobId: String) {
        viewModelScope.launch {
            repository.updatePublishingJob(jobId, mapOf("status" to "CANCELLED"))
        }
    }

    // ==================== COMMENTS MANAGER ====================

    fun analyzeIncomingComment(platform: SocialPlatform, author: String, text: String, memories: List<AiMemoryRecord>) {
        if (text.isBlank()) return
        viewModelScope.launch {
            try {
                val triage = aiBrain.analyzeAndDraftReply(platform, author.ifBlank { "viewer" }, text, memories)
                val status = when {
                    triage.category == "SPAM" || triage.category == "ABUSIVE" -> "HIDDEN"
                    triage.riskLevel == "HIGH" || triage.category == "COMPLAINT" || triage.category == "COLLAB" -> "ESCALATED"
                    else -> "NEEDS_APPROVAL"
                }
                repository.saveComment(
                    AudienceComment(
                        userId = currentUserId,
                        platform = platform.name,
                        authorName = author.ifBlank { "viewer" },
                        commentText = text,
                        languageDetected = triage.languageDetected,
                        category = triage.category,
                        riskLevel = triage.riskLevel,
                        suggestedReply = triage.suggestedReply,
                        status = status
                    )
                )
                _bannerMessage.value = "Comment classified as ${triage.category} (${triage.riskLevel} risk)"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _bannerMessage.value = e.localizedMessage ?: "Comment triage failed"
            }
        }
    }

    fun approveAndSendReply(comment: AudienceComment, replyText: String) {
        viewModelScope.launch {
            if (!comment.remoteCommentId.isNullOrBlank() && comment.platform == "YOUTUBE") {
                val token = vault.getSecret(currentUserId, SecureCredentialVault.KEY_YOUTUBE_ACCESS_TOKEN)
                if (token.isNullOrBlank()) {
                    _bannerMessage.value = "Connect YouTube OAuth before posting live reply."
                    return@launch
                }
                platformClients.replyToYouTubeComment(token, comment.remoteCommentId, replyText)
                    .onFailure { err ->
                        _bannerMessage.value = err.localizedMessage
                        return@launch
                    }
            }
            repository.updateComment(comment.id, mapOf("finalReply" to replyText, "status" to "REPLIED"))
            _bannerMessage.value = "Reply recorded"
        }
    }

    // ==================== OAUTH, ACCOUNTS & API CONFIG ====================

    fun saveApiCredentials(
        provider: String,
        secretEntries: Map<String, String>,
        endpointUrl: String? = null
    ) {
        viewModelScope.launch {
            var hint = "Configured"
            secretEntries.forEach { (vaultKey, value) ->
                if (value.isNotBlank()) {
                    vault.saveSecret(currentUserId, vaultKey, value)
                    hint = SecureCredentialVault.maskSecret(value)
                }
            }
            repository.upsertApiConfig(
                ApiConfigRecord(
                    id = provider,
                    userId = currentUserId,
                    provider = provider,
                    configured = true,
                    connected = false,
                    permissionStatus = "Credentials encrypted in Android Keystore",
                    maskedHint = hint,
                    endpointUrl = endpointUrl?.takeIf { it.isNotBlank() }
                )
            )
            repository.logActivity("SECURITY", "INFO", "API Credentials Updated", "Encrypted credentials saved for $provider.")
            _bannerMessage.value = "$provider saved securely (secret masked)"
        }
    }

    fun buildOAuthLaunchUrl(platform: SocialPlatform): String? {
        return when (platform) {
            SocialPlatform.YOUTUBE -> {
                val clientId = vault.getSecret(currentUserId, SecureCredentialVault.KEY_GOOGLE_OAUTH_CLIENT_ID)
                if (clientId.isNullOrBlank()) {
                    _bannerMessage.value = "Configure Google OAuth Client ID in API Configuration first."
                    null
                } else {
                    platformClients.buildGoogleYouTubeOAuthUrl(clientId)
                }
            }
            SocialPlatform.INSTAGRAM, SocialPlatform.FACEBOOK -> {
                val appId = vault.getSecret(currentUserId, SecureCredentialVault.KEY_META_APP_ID)
                if (appId.isNullOrBlank()) {
                    _bannerMessage.value = "Configure Meta App ID in API Configuration first."
                    null
                } else {
                    platformClients.buildMetaOAuthUrl(appId)
                }
            }
        }
    }

    fun handleOAuthCallback(uri: Uri) {
        val code = uri.getQueryParameter("code")
        val state = uri.getQueryParameter("state")
        val error = uri.getQueryParameter("error")
        if (!error.isNullOrBlank()) {
            _bannerMessage.value = "OAuth denied: $error"
            return
        }
        if (code.isNullOrBlank()) return

        viewModelScope.launch {
            if (state == "youtube_oauth") {
                val clientId = vault.getSecret(currentUserId, SecureCredentialVault.KEY_GOOGLE_OAUTH_CLIENT_ID).orEmpty()
                val clientSecret = vault.getSecret(currentUserId, SecureCredentialVault.KEY_GOOGLE_OAUTH_CLIENT_SECRET).orEmpty()
                platformClients.exchangeGoogleAuthCode(code, clientId, clientSecret)
                    .onSuccess { (access, refresh) ->
                        vault.saveSecret(currentUserId, SecureCredentialVault.KEY_YOUTUBE_ACCESS_TOKEN, access)
                        if (!refresh.isNullOrBlank()) {
                            vault.saveSecret(currentUserId, SecureCredentialVault.KEY_YOUTUBE_REFRESH_TOKEN, refresh)
                        }
                        syncYouTubeChannelWithToken(access)
                    }
                    .onFailure { _bannerMessage.value = it.localizedMessage }
            } else {
                _bannerMessage.value = "Meta OAuth code received; complete token exchange via your Meta backend endpoint."
            }
        }
    }

    fun connectWithDirectToken(platform: SocialPlatform, token: String, accountOrPageId: String) {
        if (token.isBlank()) {
            _bannerMessage.value = "Access token required"
            return
        }
        viewModelScope.launch {
            when (platform) {
                SocialPlatform.YOUTUBE -> {
                    vault.saveSecret(currentUserId, SecureCredentialVault.KEY_YOUTUBE_ACCESS_TOKEN, token)
                    syncYouTubeChannelWithToken(token)
                }
                SocialPlatform.INSTAGRAM -> {
                    if (accountOrPageId.isBlank()) {
                        _bannerMessage.value = "Instagram Business/Creator User ID required"
                        return@launch
                    }
                    vault.saveSecret(currentUserId, SecureCredentialVault.KEY_INSTAGRAM_ACCESS_TOKEN, token)
                    vault.saveSecret(currentUserId, SecureCredentialVault.KEY_INSTAGRAM_IG_USER_ID, accountOrPageId)
                    platformClients.fetchInstagramAccount(accountOrPageId, token)
                        .onSuccess { info ->
                            saveVerifiedPlatformConnection(SocialPlatform.INSTAGRAM, info)
                        }
                        .onFailure { err ->
                            _bannerMessage.value = err.localizedMessage
                            repository.logActivity("OAUTH", "ERROR", "Instagram Sync Failed", err.localizedMessage ?: "Error")
                        }
                }
                SocialPlatform.FACEBOOK -> {
                    if (accountOrPageId.isBlank()) {
                        _bannerMessage.value = "Facebook Page ID required"
                        return@launch
                    }
                    vault.saveSecret(currentUserId, SecureCredentialVault.KEY_FACEBOOK_PAGE_TOKEN, token)
                    vault.saveSecret(currentUserId, SecureCredentialVault.KEY_FACEBOOK_PAGE_ID, accountOrPageId)
                    platformClients.fetchFacebookPage(accountOrPageId, token)
                        .onSuccess { info ->
                            saveVerifiedPlatformConnection(SocialPlatform.FACEBOOK, info)
                        }
                        .onFailure { err ->
                            _bannerMessage.value = err.localizedMessage
                            repository.logActivity("OAUTH", "ERROR", "Facebook Sync Failed", err.localizedMessage ?: "Error")
                        }
                }
            }
        }
    }

    private suspend fun syncYouTubeChannelWithToken(token: String) {
        platformClients.fetchYouTubeChannel(token)
            .onSuccess { info ->
                saveVerifiedPlatformConnection(SocialPlatform.YOUTUBE, info)
            }
            .onFailure { err ->
                _bannerMessage.value = err.localizedMessage
                repository.logActivity("OAUTH", "ERROR", "YouTube Sync Failed", err.localizedMessage ?: "Error")
            }
    }

    private suspend fun saveVerifiedPlatformConnection(
        platform: SocialPlatform,
        info: com.example.network.PlatformAccountInfo
    ) {
        repository.upsertConnectedAccount(
            ConnectedAccount(
                id = platform.name,
                userId = currentUserId,
                platform = platform.name,
                accountHandle = info.handle,
                displayName = info.displayName,
                externalAccountId = info.externalId,
                status = "CONNECTED",
                permissionsSummary = info.permissionsSummary,
                followerCount = info.followerCount,
                videoCount = info.videoCount,
                lastSyncedAtMillis = System.currentTimeMillis()
            )
        )
        val apiProvider = when (platform) {
            SocialPlatform.YOUTUBE -> "YOUTUBE_API"
            SocialPlatform.INSTAGRAM -> "INSTAGRAM_API"
            SocialPlatform.FACEBOOK -> "FACEBOOK_API"
        }
        repository.upsertApiConfig(
            ApiConfigRecord(
                id = apiProvider,
                userId = currentUserId,
                provider = apiProvider,
                configured = true,
                connected = true,
                permissionStatus = info.permissionsSummary,
                maskedHint = "OAuth Active",
                lastSuccessAtMillis = System.currentTimeMillis()
            )
        )
        repository.updateMonetizationStatus(
            MonetizationStatusRecord(
                id = platform.name,
                userId = currentUserId,
                platform = platform.name,
                statusLabel = "CONNECTED — Sync Earnings or Check Official Studio",
                subscribersOrFollowers = info.followerCount,
                requiredFollowers = if (platform == SocialPlatform.YOUTUBE) 1000L else 10000L,
                watchHoursOrViews = 0L,
                requiredWatchHoursOrViews = if (platform == SocialPlatform.YOUTUBE) 4000L else 100000L,
                estimatedRevenueUsd = 0.0,
                revenuePeriodLabel = "Last 30 Days",
                revenueSourceNote = if (platform == SocialPlatform.YOUTUBE) {
                    "Tap 'Sync Live Earnings' to query YouTube Analytics v2"
                } else {
                    "Meta Creator payouts are only viewable inside Meta Business Suite"
                },
                missingRequirements = listOf("Verify official eligibility inside ${platform.label} Creator Studio"),
                nextSteps = listOf("Maintain consistent original uploads & zero policy strikes"),
                checkedAtMillis = System.currentTimeMillis()
            )
        )
        repository.logActivity("OAUTH", "SUCCESS", "${platform.label} Connected", "Verified ${info.displayName} (${info.handle})")
        _bannerMessage.value = "Connected ${info.displayName} (${info.handle})"
    }

    fun syncMonetizationDashboard(connectedAccounts: List<ConnectedAccount>) {
        viewModelScope.launch {
            val ytAcct = connectedAccounts.firstOrNull { it.platform == "YOUTUBE" && it.status == "CONNECTED" }
            val igAcct = connectedAccounts.firstOrNull { it.platform == "INSTAGRAM" && it.status == "CONNECTED" }
            val fbAcct = connectedAccounts.firstOrNull { it.platform == "FACEBOOK" && it.status == "CONNECTED" }
            val ytToken = vault.getSecret(currentUserId, SecureCredentialVault.KEY_YOUTUBE_ACCESS_TOKEN)
            val igToken = vault.getSecret(currentUserId, SecureCredentialVault.KEY_INSTAGRAM_ACCESS_TOKEN)
            val igId = vault.getSecret(currentUserId, SecureCredentialVault.KEY_INSTAGRAM_IG_USER_ID)
            val fbToken = vault.getSecret(currentUserId, SecureCredentialVault.KEY_FACEBOOK_PAGE_TOKEN)
            val fbPageId = vault.getSecret(currentUserId, SecureCredentialVault.KEY_FACEBOOK_PAGE_ID)

            if (ytAcct == null && igAcct == null && fbAcct == null) {
                _bannerMessage.value = "Connect YouTube, Instagram, or Facebook in Connected Accounts first."
                return@launch
            }

            _syncingMonetization.value = true
            try {
                val summaryParts = mutableListOf<String>()

                if (ytAcct != null && !ytToken.isNullOrBlank()) {
                    platformClients.fetchYouTubeRevenueReport(ytToken)
                        .onSuccess { report ->
                            val watchHours = report.watchTimeMinutes / 60L
                            repository.updateMonetizationStatus(
                                MonetizationStatusRecord(
                                    id = "YOUTUBE",
                                    userId = currentUserId,
                                    platform = "YOUTUBE",
                                    statusLabel = if (report.estimatedRevenueUsd > 0.0) {
                                        "YPP MONETIZED • LIVE ADS REVENUE"
                                    } else {
                                        "CONNECTED • ADS & ANALYTICS SYNCED"
                                    },
                                    subscribersOrFollowers = ytAcct.followerCount,
                                    requiredFollowers = 1000L,
                                    watchHoursOrViews = watchHours,
                                    requiredWatchHoursOrViews = 4000L,
                                    estimatedRevenueUsd = report.estimatedRevenueUsd,
                                    revenuePeriodLabel = report.periodLabel,
                                    revenueSourceNote = "Ad Impressions: ${report.adImpressions} • Ad Rev: $${String.format(Locale.US, "%.2f", report.estimatedAdRevenueUsd)}",
                                    missingRequirements = if (ytAcct.followerCount < 1000L || watchHours < 4000L) {
                                        listOf("YouTube Partner Program threshold: 1,000 subscribers & 4,000 watch hours")
                                    } else emptyList(),
                                    nextSteps = listOf("Withdraw threshold payouts ($100 min) directly inside Google AdSense"),
                                    checkedAtMillis = System.currentTimeMillis()
                                )
                            )
                            repository.saveAnalyticsSnapshot(
                                AnalyticsSnapshot(
                                    id = "YOUTUBE_LATEST",
                                    userId = currentUserId,
                                    platform = "YOUTUBE",
                                    periodLabel = report.periodLabel,
                                    views = report.views,
                                    watchTimeMinutes = report.watchTimeMinutes,
                                    source = "API_LIVE"
                                )
                            )
                            summaryParts.add("YT: $${String.format(Locale.US, "%.2f", report.estimatedRevenueUsd)}")
                        }
                        .onFailure { err ->
                            val note = (err.localizedMessage ?: "Monetary analytics unavailable").take(220)
                            repository.updateMonetizationStatus(
                                MonetizationStatusRecord(
                                    id = "YOUTUBE",
                                    userId = currentUserId,
                                    platform = "YOUTUBE",
                                    statusLabel = "CONNECTED — YPP / Monetary Scope Required",
                                    subscribersOrFollowers = ytAcct.followerCount,
                                    requiredFollowers = 1000L,
                                    watchHoursOrViews = 0L,
                                    requiredWatchHoursOrViews = 4000L,
                                    estimatedRevenueUsd = 0.0,
                                    revenuePeriodLabel = "Last 30 Days",
                                    revenueSourceNote = note,
                                    missingRequirements = listOf("Authorize yt-analytics-monetary.readonly & join YPP"),
                                    nextSteps = listOf("Open YouTube Studio Earn or AdSense to verify payout status"),
                                    checkedAtMillis = System.currentTimeMillis()
                                )
                            )
                            summaryParts.add("YT: YPP pending")
                        }
                }

                if (igAcct != null && !igToken.isNullOrBlank() && !igId.isNullOrBlank()) {
                    platformClients.fetchInstagramInsightsSummary(igId, igToken)
                        .onSuccess { report ->
                            repository.updateMonetizationStatus(
                                MonetizationStatusRecord(
                                    id = "INSTAGRAM",
                                    userId = currentUserId,
                                    platform = "INSTAGRAM",
                                    statusLabel = "CONNECTED • INSIGHTS SYNCED",
                                    subscribersOrFollowers = igAcct.followerCount,
                                    requiredFollowers = 10000L,
                                    watchHoursOrViews = report.videoViews.coerceAtLeast(report.impressions),
                                    requiredWatchHoursOrViews = 100000L,
                                    estimatedRevenueUsd = report.adBreakEarningsUsd,
                                    revenuePeriodLabel = "Last 24h / Active",
                                    revenueSourceNote = report.note.take(220),
                                    missingRequirements = listOf("Instagram monetization & payouts are managed inside Meta Professional Dashboard"),
                                    nextSteps = listOf("Use Meta Payouts or Meta Ads Manager to manage Reels monetization & ad campaigns"),
                                    checkedAtMillis = System.currentTimeMillis()
                                )
                            )
                            summaryParts.add("IG: ${report.impressions} reach")
                        }
                }

                if (fbAcct != null && !fbToken.isNullOrBlank() && !fbPageId.isNullOrBlank()) {
                    platformClients.fetchFacebookInsightsAndAdEarnings(fbPageId, fbToken)
                        .onSuccess { report ->
                            repository.updateMonetizationStatus(
                                MonetizationStatusRecord(
                                    id = "FACEBOOK",
                                    userId = currentUserId,
                                    platform = "FACEBOOK",
                                    statusLabel = if (report.monetizationActive) "FB IN-STREAM ADS • LIVE SYNCED" else "CONNECTED • PAGE INSIGHTS SYNCED",
                                    subscribersOrFollowers = fbAcct.followerCount,
                                    requiredFollowers = 10000L,
                                    watchHoursOrViews = report.videoViews.coerceAtLeast(report.impressions),
                                    requiredWatchHoursOrViews = 60000L,
                                    estimatedRevenueUsd = report.adBreakEarningsUsd,
                                    revenuePeriodLabel = "Last 28 Days",
                                    revenueSourceNote = report.note.take(220),
                                    missingRequirements = if (!report.monetizationActive) {
                                        listOf("Enable In-Stream Ads in Meta Business Suite (10K followers / 600K watch min)")
                                    } else emptyList(),
                                    nextSteps = listOf("Withdraw threshold payouts directly inside Meta Business Payouts"),
                                    checkedAtMillis = System.currentTimeMillis()
                                )
                            )
                            summaryParts.add("FB: $${String.format(Locale.US, "%.2f", report.adBreakEarningsUsd)}")
                        }
                }

                val summaryMsg = summaryParts.joinToString(" • ").ifBlank { "Sync finished" }
                repository.logActivity("AUTOPILOT", "SUCCESS", "All-Platform Monetization Synced", summaryMsg)
                _bannerMessage.value = summaryMsg
            } finally {
                _syncingMonetization.value = false
            }
        }
    }

    fun generateEarningBlueprint(
        niche: String,
        goalType: String,
        language: ContentLanguage,
        connectedAccounts: List<ConnectedAccount>
    ) {
        viewModelScope.launch {
            _earningGenState.value = EarningGeneratorState(busy = true, blueprint = _earningGenState.value.blueprint)
            val summary = connectedAccounts.filter { it.status == "CONNECTED" }
                .joinToString("; ") { "${it.platform}: ${it.accountHandle} (${it.followerCount} followers)" }
                .ifBlank { "Creator launching / growing channels on YouTube, Instagram, and Facebook" }
            try {
                val bp = aiBrain.generateEarningBlueprint(
                    niche = niche,
                    goalType = goalType,
                    language = language,
                    connectedAccountsSummary = summary
                )
                _earningGenState.value = EarningGeneratorState(busy = false, blueprint = bp)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Failed to generate monetization strategy"
                _earningGenState.value = EarningGeneratorState(busy = false, blueprint = _earningGenState.value.blueprint, errorMessage = msg)
                _bannerMessage.value = msg
            }
        }
    }

    fun saveEarningOffer(
        title: String,
        streamType: String,
        platform: String,
        actionUrl: String,
        ctaText: String,
        loggedRevenueUsd: Double
    ) {
        viewModelScope.launch {
            val status = if (loggedRevenueUsd > 0.0) "EARNING" else "ACTIVE"
            repository.saveEarningStream(
                EarningStreamRecord(
                    userId = currentUserId,
                    title = title,
                    streamType = streamType,
                    platform = platform,
                    actionUrl = actionUrl.takeIf { it.isNotBlank() },
                    ctaText = ctaText,
                    loggedRevenueUsd = loggedRevenueUsd,
                    status = status
                )
            ).onSuccess {
                repository.logActivity("AUTOPILOT", "SUCCESS", "Earning Offer Saved", "Saved $streamType offer: $title")
                _bannerMessage.value = "Saved earning offer: $title"
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Failed to save offer"
            }
        }
    }

    fun updateEarningOffer(streamId: String, newStatus: String, loggedRevenueUsd: Double) {
        viewModelScope.launch {
            repository.updateEarningStream(streamId, newStatus, loggedRevenueUsd)
                .onSuccess { _bannerMessage.value = "Updated earning tracker" }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Update failed" }
        }
    }

    fun deleteEarningOffer(streamId: String) {
        viewModelScope.launch {
            repository.deleteEarningStream(streamId)
                .onSuccess { _bannerMessage.value = "Offer removed" }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun createVideoFromEarningTopic(
        topic: String,
        language: ContentLanguage,
        memories: List<AiMemoryRecord>,
        disclosureEnabled: Boolean
    ) {
        generateScriptProject(
            topic = topic,
            platform = SocialPlatform.YOUTUBE,
            format = "SHORTS",
            language = language,
            durationSec = 45,
            memories = memories,
            syntheticDisclosure = disclosureEnabled
        )
    }

    fun disconnectPlatform(platform: SocialPlatform) {
        viewModelScope.launch {
            when (platform) {
                SocialPlatform.YOUTUBE -> {
                    vault.getSecret(currentUserId, SecureCredentialVault.KEY_YOUTUBE_ACCESS_TOKEN)?.let {
                        platformClients.revokeGoogleToken(it)
                    }
                    vault.deleteSecret(currentUserId, SecureCredentialVault.KEY_YOUTUBE_ACCESS_TOKEN)
                    vault.deleteSecret(currentUserId, SecureCredentialVault.KEY_YOUTUBE_REFRESH_TOKEN)
                }
                SocialPlatform.INSTAGRAM -> {
                    vault.deleteSecret(currentUserId, SecureCredentialVault.KEY_INSTAGRAM_ACCESS_TOKEN)
                    vault.deleteSecret(currentUserId, SecureCredentialVault.KEY_INSTAGRAM_IG_USER_ID)
                }
                SocialPlatform.FACEBOOK -> {
                    vault.deleteSecret(currentUserId, SecureCredentialVault.KEY_FACEBOOK_PAGE_TOKEN)
                    vault.deleteSecret(currentUserId, SecureCredentialVault.KEY_FACEBOOK_PAGE_ID)
                }
            }
            repository.upsertConnectedAccount(
                ConnectedAccount(
                    id = platform.name,
                    userId = currentUserId,
                    platform = platform.name,
                    accountHandle = "@disconnected",
                    displayName = "${platform.label} (Disconnected)",
                    status = "DISCONNECTED",
                    permissionsSummary = "Tokens revoked by owner"
                )
            )
            repository.logActivity("SECURITY", "WARNING", "${platform.label} Disconnected", "Owner revoked OAuth access and wiped tokens.")
            _bannerMessage.value = "${platform.label} disconnected and tokens wiped"
        }
    }

    fun wipeAllVaultSecrets() {
        viewModelScope.launch {
            vault.wipeAllForUser(currentUserId)
            repository.logActivity("SECURITY", "WARNING", "Credential Vault Wiped", "All locally encrypted OAuth tokens & secrets erased.")
            _bannerMessage.value = "All encrypted tokens wiped from device Keystore"
        }
    }

    fun markLogRead(logId: String) {
        viewModelScope.launch {
            repository.markLogRead(logId)
        }
    }

    fun getVaultMaskedHint(vaultKey: String): String = vault.getMaskedHint(currentUserId, vaultKey)

    companion object {
        private const val TAG = "ShivamViewModel"
    }
}
