package com.example.autopilot

import com.example.ai.ShivamAiBrain
import com.example.data.firestore.ShivamFirestoreRepository
import com.example.data.model.AiMemoryRecord
import com.example.data.model.AnalyticsSnapshot
import com.example.data.model.AudienceComment
import com.example.data.model.AutomationSettings
import com.example.data.model.ConnectedAccount
import com.example.data.model.ContentIdea
import com.example.data.model.ContentLanguage
import com.example.data.model.PolicyCheckRecord
import com.example.data.model.PublishingJob
import com.example.data.model.SocialPlatform
import com.example.data.model.VideoProject
import com.example.media.VideoProductionEngine
import com.example.network.SocialPlatformClients
import com.example.security.SecureCredentialVault
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AutopilotCycleState(
    val running: Boolean = false,
    val currentStepNumber: Int = 0,
    val currentStepLabel: String = "Standby",
    val lastRunSummary: String? = null,
    val lastError: String? = null
)

class AutopilotOrchestrator(
    private val repository: ShivamFirestoreRepository,
    private val aiBrain: ShivamAiBrain,
    private val videoEngine: VideoProductionEngine,
    private val platformClients: SocialPlatformClients,
    private val vault: SecureCredentialVault
) {
    private val _cycleState = MutableStateFlow(AutopilotCycleState())
    val cycleState: StateFlow<AutopilotCycleState> = _cycleState.asStateFlow()

    suspend fun runAutonomousCycle(
        userId: String,
        settings: AutomationSettings,
        connectedAccounts: List<ConnectedAccount>,
        analytics: List<AnalyticsSnapshot>,
        comments: List<AudienceComment>,
        memories: List<AiMemoryRecord>,
        existingQueue: List<PublishingJob>,
        focusNiche: String
    ): Result<String> {
        if (!settings.autopilotEnabled) {
            return Result.failure(IllegalStateException("Autopilot Master Switch is OFF. Enable Autopilot to run autonomous cycles."))
        }

        val todayUploads = existingQueue.count { it.status == "PUBLISHED" || it.status == "QUEUED" }
        if (todayUploads >= settings.dailyPublishLimit) {
            return Result.failure(IllegalStateException("Daily publishing limit (${settings.dailyPublishLimit}) reached."))
        }

        return try {
            updateStep(1, "STEP 1–2: Collecting analytics & historical performance")
            repository.logActivity(
                category = "AUTOPILOT",
                severity = "INFO",
                title = "Autopilot Cycle Started",
                message = "Evaluating connected accounts, audience signals, and operational memory."
            )

            // Sync live YouTube comments/metrics if OAuth token is present
            val ytAccount = connectedAccounts.firstOrNull { it.platform == "YOUTUBE" && it.status == "CONNECTED" }
            val ytToken = vault.getSecret(userId, SecureCredentialVault.KEY_YOUTUBE_ACCESS_TOKEN)
            if (ytAccount != null && !ytToken.isNullOrBlank() && !ytAccount.externalAccountId.isNullOrBlank()) {
                platformClients.fetchYouTubeComments(ytToken, ytAccount.externalAccountId).onSuccess { remoteList ->
                    remoteList.take(5).forEach { rc ->
                        val triage = aiBrain.analyzeAndDraftReply(SocialPlatform.YOUTUBE, rc.authorName, rc.text, memories)
                        val status = when {
                            triage.riskLevel == "HIGH" -> "ESCALATED"
                            settings.autoReplyLowRisk && triage.riskLevel == "LOW" -> "NEEDS_APPROVAL"
                            else -> "NEEDS_APPROVAL"
                        }
                        repository.saveComment(
                            AudienceComment(
                                userId = userId,
                                platform = "YOUTUBE",
                                authorName = rc.authorName,
                                commentText = rc.text,
                                languageDetected = triage.languageDetected,
                                category = triage.category,
                                riskLevel = triage.riskLevel,
                                suggestedReply = triage.suggestedReply,
                                status = status,
                                remoteCommentId = rc.remoteId
                            )
                        )
                    }
                }
            }

            updateStep(3, "STEP 3–5: Discovering content opportunities & selecting topic")
            val language = ContentLanguage.fromRaw(settings.preferredLanguage)
            val proposals = aiBrain.proposeContentOpportunities(
                focusNiche = focusNiche,
                preferredLanguage = language,
                memories = memories,
                analytics = analytics,
                recentComments = comments
            )
            proposals.forEach { prop ->
                repository.saveContentIdea(
                    ContentIdea(
                        userId = userId,
                        topic = prop.topic,
                        platform = prop.platform,
                        format = prop.format,
                        language = prop.language,
                        opportunityScore = prop.opportunityScore,
                        reasoning = prop.reasoning,
                        targetAudienceSegment = prop.targetAudienceSegment,
                        trendSignal = prop.trendSignal,
                        status = "PROPOSED"
                    )
                )
            }

            val best = proposals.maxByOrNull { it.opportunityScore }
                ?: error("AI Brain could not propose a valid topic.")
            val targetPlatform = selectTargetPlatform(best.platform, settings)

            updateStep(6, "STEP 6: Writing original ${language.label} script")
            val format = if (targetPlatform == SocialPlatform.YOUTUBE) best.format else "REELS"
            val aspectRatio = if (format == "STANDARD_VIDEO") "16:9" else "9:16"
            val scriptPkg = aiBrain.generateVideoScript(
                topic = best.topic,
                platform = targetPlatform,
                format = format,
                language = language,
                durationSec = settings.maxVideoDurationSec.toInt().coerceIn(20, 60),
                memories = memories
            )

            updateStep(7, "STEP 7: Generating custom thumbnail & visual assets")
            var thumbPath: String? = null
            runCatching {
                val bmp = aiBrain.generateThumbnailArtwork(
                    prompt = scriptPkg.thumbnailPrompt,
                    isLandscape = aspectRatio == "16:9"
                )
                thumbPath = videoEngine.saveThumbnailBitmap("auto_${System.currentTimeMillis()}", bmp).absolutePath
                bmp.recycle()
            }

            updateStep(8, "STEP 8: Synthesizing ${language.label} narration audio")
            val projectId = "proj_${System.currentTimeMillis()}"
            val audioResult = videoEngine.synthesizeNarrationWav(
                projectId = projectId,
                scriptText = "${scriptPkg.hook}. ${scriptPkg.scriptBody} ${scriptPkg.cta}",
                language = language,
                voiceGender = settings.voiceGender,
                voiceSpeed = settings.voiceSpeed
            )

            updateStep(9, "STEP 9: Assembling MP4 video (${aspectRatio} H.264)")
            val renderResult = videoEngine.renderMp4Video(
                projectId = projectId,
                title = scriptPkg.title,
                hook = scriptPkg.hook,
                scriptBody = scriptPkg.scriptBody,
                aspectRatio = aspectRatio,
                thumbnailPath = thumbPath,
                targetDurationSec = 12,
                syntheticDisclosed = settings.syntheticDisclosureEnabled
            )

            updateStep(10, "STEP 10: Running Platform Policy Guardian audit")
            val audit = aiBrain.auditContentPolicy(
                platform = targetPlatform,
                title = scriptPkg.title,
                scriptBody = "${scriptPkg.hook}\n${scriptPkg.scriptBody}\n${scriptPkg.cta}",
                hashtags = scriptPkg.hashtags,
                hasSyntheticDisclosure = settings.syntheticDisclosureEnabled,
                mediaSourceNote = "Original Gemini script + Android Neural TTS + Gemini Nano Banana 2.1 artwork"
            )

            val projectStatus = when {
                !audit.passed || audit.overallVerdict == "BLOCKED" -> "POLICY_BLOCKED"
                renderResult.isSuccess -> "POLICY_APPROVED"
                else -> "FAILED"
            }

            val videoFile = renderResult.getOrNull()?.videoFile
            repository.saveVideoProject(
                VideoProject(
                    id = projectId,
                    userId = userId,
                    title = scriptPkg.title,
                    platform = targetPlatform.name,
                    format = format,
                    language = language.name,
                    hook = scriptPkg.hook,
                    scriptBody = scriptPkg.scriptBody,
                    cta = scriptPkg.cta,
                    hashtags = scriptPkg.hashtags,
                    thumbnailPrompt = scriptPkg.thumbnailPrompt,
                    localVideoPath = videoFile?.absolutePath,
                    localThumbnailPath = thumbPath,
                    localAudioPath = audioResult.getOrNull()?.absolutePath,
                    durationSec = renderResult.getOrNull()?.durationSec ?: scriptPkg.estimatedDurationSec,
                    aspectRatio = aspectRatio,
                    voiceGender = settings.voiceGender,
                    voiceSpeed = settings.voiceSpeed,
                    status = projectStatus,
                    policyScore = audit.score,
                    policyNotes = audit.summary,
                    syntheticDisclosed = settings.syntheticDisclosureEnabled
                )
            )

            val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            repository.savePolicyCheck(
                PolicyCheckRecord(
                    userId = userId,
                    projectId = projectId,
                    platform = targetPlatform.name,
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

            updateStep(11, "STEP 11–12: Preparing publishing queue & platform dispatch")
            val isAccountConnected = connectedAccounts.any {
                it.platform == targetPlatform.name && it.status == "CONNECTED"
            }

            val queueStatus = when {
                projectStatus == "POLICY_BLOCKED" -> "BLOCKED"
                !isAccountConnected -> "BLOCKED"
                else -> "QUEUED"
            }

            val queueNote = when {
                projectStatus == "POLICY_BLOCKED" -> "Blocked by Policy Guardian: ${audit.violations.joinToString()}"
                !isAccountConnected -> "OAuth NOT CONNECTED for ${targetPlatform.label}. Connect account to publish."
                else -> null
            }

            val jobId = "pub_${System.currentTimeMillis()}"
            repository.createPublishingJob(
                PublishingJob(
                    id = jobId,
                    userId = userId,
                    projectId = projectId,
                    platform = targetPlatform.name,
                    format = format,
                    title = scriptPkg.title,
                    caption = "${scriptPkg.hook}\n\n${scriptPkg.cta}",
                    hashtags = scriptPkg.hashtags,
                    scheduledTimeMillis = System.currentTimeMillis() + 3_600_000L,
                    status = queueStatus,
                    errorMessage = queueNote
                )
            )

            // If YouTube is genuinely connected with an OAuth token and passed policy, attempt real upload!
            var publishedUrl: String? = null
            if (queueStatus == "QUEUED" && targetPlatform == SocialPlatform.YOUTUBE &&
                !ytToken.isNullOrBlank() && videoFile != null && videoFile.exists()
            ) {
                val uploadRes = platformClients.uploadYouTubeVideo(
                    accessToken = ytToken,
                    videoFile = videoFile,
                    title = scriptPkg.title,
                    description = "${scriptPkg.hook}\n\n${scriptPkg.scriptBody}\n\n${scriptPkg.hashtags.joinToString(" ")}",
                    tags = scriptPkg.hashtags,
                    privacyStatus = "private",
                    containsSyntheticMedia = settings.syntheticDisclosureEnabled
                )
                uploadRes.onSuccess { resp ->
                    publishedUrl = resp.remoteUrl
                    repository.updatePublishingJob(
                        jobId,
                        mapOf(
                            "status" to "PUBLISHED",
                            "remoteMediaId" to resp.remoteMediaId,
                            "remoteUrl" to resp.remoteUrl
                        )
                    )
                    if (!thumbPath.isNullOrBlank()) {
                        platformClients.uploadYouTubeThumbnail(ytToken, resp.remoteMediaId, File(thumbPath))
                    }
                }.onFailure { err ->
                    repository.updatePublishingJob(
                        jobId,
                        mapOf(
                            "status" to "FAILED",
                            "retryCount" to 1L,
                            "errorMessage" to (err.localizedMessage ?: "YouTube API upload failed").take(900)
                        )
                    )
                }
            }

            updateStep(14, "STEP 13–14: Recording AI operational memory")
            repository.addAiMemory(
                AiMemoryRecord(
                    userId = userId,
                    memoryType = "TOPIC_OUTCOME",
                    topic = best.topic,
                    platform = targetPlatform.name,
                    outcomeScore = best.opportunityScore,
                    summary = "Created '${scriptPkg.title}' ($format, ${language.label}). Policy=${audit.overallVerdict}.",
                    lessonLearned = if (audit.passed) {
                        "Topic scored ${best.opportunityScore}/100 and passed Policy Guardian (${audit.score}/100)."
                    } else {
                        "Blocked by Policy Guardian: ${audit.violations.joinToString()}"
                    }
                )
            )

            val finalMsg = when {
                publishedUrl != null -> "Published '${scriptPkg.title}' to YouTube ($publishedUrl)"
                queueStatus == "BLOCKED" -> "Created '${scriptPkg.title}' locally; publishing blocked: $queueNote"
                else -> "Created & queued '${scriptPkg.title}' for ${targetPlatform.label}"
            }

            repository.logActivity(
                category = "AUTOPILOT",
                severity = if (queueStatus == "BLOCKED") "WARNING" else "SUCCESS",
                title = "Autopilot Cycle Completed",
                message = finalMsg
            )

            _cycleState.value = AutopilotCycleState(
                running = false,
                currentStepNumber = 14,
                currentStepLabel = "Cycle Complete",
                lastRunSummary = finalMsg
            )
            Result.success(finalMsg)
        } catch (e: CancellationException) {
            _cycleState.value = AutopilotCycleState(running = false, currentStepLabel = "Cancelled by Owner")
            throw e
        } catch (e: Exception) {
            val errMsg = e.localizedMessage ?: "Autopilot cycle failed"
            _cycleState.value = AutopilotCycleState(
                running = false,
                currentStepLabel = "Error",
                lastError = errMsg
            )
            repository.logActivity(
                category = "AUTOPILOT",
                severity = "ERROR",
                title = "Autopilot Cycle Failed",
                message = errMsg
            )
            Result.failure(e)
        }
    }

    private fun updateStep(step: Int, label: String) {
        _cycleState.value = _cycleState.value.copy(
            running = true,
            currentStepNumber = step,
            currentStepLabel = label,
            lastError = null
        )
    }

    private fun selectTargetPlatform(proposed: String, settings: AutomationSettings): SocialPlatform {
        val candidate = SocialPlatform.fromRaw(proposed)
        return when {
            candidate == SocialPlatform.YOUTUBE && settings.youtubeEnabled -> SocialPlatform.YOUTUBE
            candidate == SocialPlatform.INSTAGRAM && settings.instagramEnabled -> SocialPlatform.INSTAGRAM
            candidate == SocialPlatform.FACEBOOK && settings.facebookEnabled -> SocialPlatform.FACEBOOK
            settings.youtubeEnabled -> SocialPlatform.YOUTUBE
            settings.instagramEnabled -> SocialPlatform.INSTAGRAM
            settings.facebookEnabled -> SocialPlatform.FACEBOOK
            else -> SocialPlatform.YOUTUBE
        }
    }
}
