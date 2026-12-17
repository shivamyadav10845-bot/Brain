package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AiMemoryRecord
import com.example.data.model.AnalyticsSnapshot
import com.example.data.model.AudienceComment
import com.example.data.model.ContentLanguage
import com.example.data.model.SocialPlatform
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

data class TopicProposal(
    val topic: String,
    val platform: String,
    val format: String,
    val language: String,
    val opportunityScore: Long,
    val reasoning: String,
    val targetAudienceSegment: String,
    val trendSignal: String
)

data class GeneratedScriptPackage(
    val title: String,
    val hook: String,
    val scriptBody: String,
    val cta: String,
    val hashtags: List<String>,
    val thumbnailPrompt: String,
    val estimatedDurationSec: Long
)

data class PolicyAuditResult(
    val passed: Boolean,
    val overallVerdict: String,
    val scriptCheckPassed: Boolean,
    val mediaLicensingCheckPassed: Boolean,
    val captionHashtagCheckPassed: Boolean,
    val syntheticDisclosurePassed: Boolean,
    val violations: List<String>,
    val warnings: List<String>,
    val score: Long,
    val summary: String
)

data class CommentTriageResult(
    val languageDetected: String,
    val category: String,
    val riskLevel: String,
    val suggestedReply: String,
    val reasoning: String
)

data class EarningBlueprint(
    val streamType: String,
    val title: String,
    val videoTopic: String,
    val affiliateOrOfferCta: String,
    val sponsorPitchMessage: String,
    val monetizationTips: String
)

class ShivamAiBrain {

    private fun buildTextModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema? = null,
        maxTokens: Int = 4096,
        systemPrompt: String? = null
    ): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                maxOutputTokens = maxTokens
                if (schema != null) {
                    responseMimeType = "application/json"
                    responseSchema = schema
                }
            },
            systemInstruction = systemPrompt?.let { content { text(it) } }
        )
    }

    private val primaryChatModel by lazy {
        buildTextModel(
            modelName = PRIMARY_MODEL,
            level = ThinkingLevel.LOW,
            systemPrompt = SYSTEM_BRAIN_PROMPT
        )
    }

    private val fallbackChatModel by lazy {
        buildTextModel(
            modelName = FALLBACK_MODEL,
            level = ThinkingLevel.MINIMAL,
            systemPrompt = SYSTEM_BRAIN_PROMPT
        )
    }

    private val thumbnailImageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = IMAGE_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(AspectRatio.LANDSCAPE_16x9)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        )
    }

    private val sceneImageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = IMAGE_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun streamStructuredJson(
        schema: Schema,
        prompt: String,
        maxTokens: Int = 4096
    ): String {
        val primary = buildTextModel(PRIMARY_MODEL, ThinkingLevel.LOW, schema, maxTokens, SYSTEM_BRAIN_PROMPT)
        val fallback = buildTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, schema, maxTokens, SYSTEM_BRAIN_PROMPT)
        return runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString().ifBlank {
                throw IllegalStateException("Gemini returned an empty structured response.")
            }
        }
    }

    suspend fun askStrategyBrainStream(
        prompt: String,
        memories: List<AiMemoryRecord>,
        analytics: List<AnalyticsSnapshot>,
        onChunk: (String) -> Unit
    ): String {
        val memoryContext = memories.take(8).joinToString("\n") {
            "- [${it.memoryType}] ${it.topic} (${it.platform ?: "ALL"}, score=${it.outcomeScore}): ${it.lessonLearned}"
        }.ifBlank { "No historical AI memory recorded yet." }

        val analyticsContext = analytics.take(6).joinToString("\n") {
            "- ${it.platform} (${it.periodLabel}, ${it.source}): views=${it.views}, retention=${it.retentionPercent}%, avgSec=${it.avgViewDurationSec}"
        }.ifBlank { "No platform analytics synced yet." }

        val fullPrompt = """
            Owner Strategy Query:
            $prompt

            Operational AI Memory:
            $memoryContext

            Available Analytics:
            $analyticsContext

            Provide a grounded, transparent recommendation. Never fabricate metrics or claim guaranteed viral outcomes.
        """.trimIndent()

        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val acc = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    acc.append(delta)
                    onChunk(acc.toString())
                }
            }
            acc.toString().ifBlank { throw IllegalStateException("AI Brain returned an empty response.") }
        }
    }

    suspend fun proposeContentOpportunities(
        focusNiche: String,
        preferredLanguage: ContentLanguage,
        memories: List<AiMemoryRecord>,
        analytics: List<AnalyticsSnapshot>,
        recentComments: List<AudienceComment>
    ): List<TopicProposal> {
        val schema = Schema.obj(
            properties = mapOf(
                "proposals" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "topic" to Schema.string("Distinct, non-repetitive video topic"),
                            "platform" to Schema.enumeration(listOf("YOUTUBE", "INSTAGRAM", "FACEBOOK")),
                            "format" to Schema.enumeration(listOf("SHORTS", "REELS", "STANDARD_VIDEO")),
                            "language" to Schema.enumeration(listOf("EN", "HI", "HINGLISH")),
                            "opportunityScore" to Schema.integer("Transparent 0-100 data-grounded score"),
                            "reasoning" to Schema.string("Why this topic was selected based on audience signals without claiming viral certainty"),
                            "targetAudienceSegment" to Schema.string("Target viewer segment"),
                            "trendSignal" to Schema.string("Observed question, retention pattern, or trend signal")
                        )
                    )
                )
            )
        )

        val pastTopics = memories.take(10).joinToString(", ") { it.topic }.ifBlank { "None yet" }
        val questionSignals = recentComments.filter { it.category == "QUESTION" }.take(6)
            .joinToString("\n") { "- (${it.platform}) ${it.commentText}" }
            .ifBlank { "No viewer questions synced yet." }
        val analyticsText = analytics.take(6).joinToString("\n") {
            "- ${it.platform}: views=${it.views}, retention=${it.retentionPercent}%, completion=${it.completionRatePercent}%, topTopics=${it.topTopics.joinToString()}"
        }.ifBlank { "No analytics snapshots available yet." }

        val prompt = """
            Generate 3 high-value, original video content opportunities for niche/focus: "${focusNiche.ifBlank { "Tech, AI Productivity & Creator Growth" }}".
            Preferred language: ${preferredLanguage.name}.
            Avoid repeating previously used topics: $pastTopics.

            Viewer Questions:
            $questionSignals

            Analytics Snapshots:
            $analyticsText

            Rules:
            - Calculate an honest, transparent opportunityScore (0-100) from the signals above.
            - Explain clearly why each topic was chosen.
            - Do not claim viral certainty.
        """.trimIndent()

        val jsonStr = streamStructuredJson(schema, prompt, maxTokens = 6144)
        val root = JSONObject(jsonStr)
        val arr = root.optJSONArray("proposals") ?: JSONArray()
        return (0 until arr.length()).map { idx ->
            val o = arr.getJSONObject(idx)
            TopicProposal(
                topic = o.optString("topic", "AI Workflow Breakdown"),
                platform = o.optString("platform", "YOUTUBE"),
                format = o.optString("format", "SHORTS"),
                language = o.optString("language", preferredLanguage.name),
                opportunityScore = o.optLong("opportunityScore", 70L).coerceIn(0L, 100L),
                reasoning = o.optString("reasoning", "Selected based on audience clarity and retention fit."),
                targetAudienceSegment = o.optString("targetAudienceSegment", "Creators & builders"),
                trendSignal = o.optString("trendSignal", "Practical educational demand")
            )
        }
    }

    suspend fun generateVideoScript(
        topic: String,
        platform: SocialPlatform,
        format: String,
        language: ContentLanguage,
        durationSec: Int,
        memories: List<AiMemoryRecord>
    ): GeneratedScriptPackage {
        val schema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Platform-optimized original title"),
                "hook" to Schema.string("Engaging opening line within 3 seconds without clickbait"),
                "scriptBody" to Schema.string("Structured narration script separated into clear short sentences/beats for subtitles"),
                "cta" to Schema.string("Clear, genuine call-to-action without manipulative engagement bait"),
                "hashtags" to Schema.array(Schema.string(), "5 to 8 relevant hashtags"),
                "thumbnailPrompt" to Schema.string("Visual prompt for custom thumbnail artwork"),
                "estimatedDurationSec" to Schema.integer("Estimated spoken duration in seconds")
            )
        )

        val strategyLessons = memories.take(5).joinToString("\n") { "- ${it.lessonLearned}" }
            .ifBlank { "Keep pacing tight and value-first." }

        val prompt = """
            Create an original, high-retention video script package.
            Topic: $topic
            Platform: ${platform.name}
            Format: $format
            Language: ${language.name} (If HINDI use natural Devanagari or clean conversational Hindi; if HINGLISH use natural Romanized Hindi+English; if EN use crisp English)
            Target Duration: $durationSec seconds

            Learned Strategy Memory:
            $strategyLessons

            Requirements:
            - Genuine, informative, original value — never repetitive filler.
            - Separate scriptBody into concise 1-sentence lines so TTS narration and video subtitles align cleanly.
            - No manipulative engagement bait ("like or bad luck", false promises).
        """.trimIndent()

        val jsonStr = streamStructuredJson(schema, prompt, maxTokens = 4096)
        val o = JSONObject(jsonStr)
        val tagsArr = o.optJSONArray("hashtags") ?: JSONArray()
        val tags = (0 until tagsArr.length()).mapNotNull {
            tagsArr.optString(it).takeIf { t -> t.isNotBlank() }
        }
        return GeneratedScriptPackage(
            title = o.optString("title", topic).take(190),
            hook = o.optString("hook", ""),
            scriptBody = o.optString("scriptBody", topic),
            cta = o.optString("cta", "Follow for practical breakdowns."),
            hashtags = tags,
            thumbnailPrompt = o.optString("thumbnailPrompt", "Sleek futuristic visual illustrating $topic, high contrast neon cyan and purple dark studio lighting, no text"),
            estimatedDurationSec = o.optLong("estimatedDurationSec", durationSec.toLong()).coerceIn(15L, 600L)
        )
    }

    suspend fun generateThumbnailArtwork(prompt: String, isLandscape: Boolean): Bitmap {
        val model = if (isLandscape) thumbnailImageModel else sceneImageModel
        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = model.generateContent(prompt)
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image ?: throw IllegalStateException("Gemini image model returned no image bytes.")
        }
    }

    suspend fun auditContentPolicy(
        platform: SocialPlatform,
        title: String,
        scriptBody: String,
        hashtags: List<String>,
        hasSyntheticDisclosure: Boolean,
        mediaSourceNote: String
    ): PolicyAuditResult {
        val schema = Schema.obj(
            properties = mapOf(
                "passed" to Schema.boolean("True only if no critical policy violations exist"),
                "overallVerdict" to Schema.enumeration(listOf("APPROVED", "WARNING", "BLOCKED")),
                "scriptCheckPassed" to Schema.boolean(),
                "mediaLicensingCheckPassed" to Schema.boolean(),
                "captionHashtagCheckPassed" to Schema.boolean(),
                "syntheticDisclosurePassed" to Schema.boolean(),
                "score" to Schema.integer("Compliance readiness score 0-100"),
                "violations" to Schema.array(Schema.string(), "Any clear policy violations blocking publication"),
                "warnings" to Schema.array(Schema.string(), "Advisory policy cautions"),
                "summary" to Schema.string("Clear explanation noting automated checks do not guarantee platform approval")
            )
        )

        val prompt = """
            Evaluate this content package against ${platform.name} Community Guidelines, Monetization Policies, Copyright/Originality rules, Spam/Deceptive practices, and Synthetic/Altered Content disclosure rules.
            Title: $title
            Script: $scriptBody
            Hashtags: ${hashtags.joinToString(" ")}
            Synthetic AI Content Disclosed: $hasSyntheticDisclosure
            Media & Audio Source: $mediaSourceNote

            Rules:
            - If syntheticDisclosure is false for AI-generated visuals/narration, flag syntheticDisclosurePassed=false and add a warning or violation per YouTube/Meta altered-content rules.
            - Block deceptive claims, hate speech, harassment, copyright infringement claims, or spammy hashtag stuffing (>15 irrelevant tags).
            - Never claim automated checks guarantee platform approval.
        """.trimIndent()

        val jsonStr = streamStructuredJson(schema, prompt, maxTokens = 4096)
        val o = JSONObject(jsonStr)
        val violationsArr = o.optJSONArray("violations") ?: JSONArray()
        val warningsArr = o.optJSONArray("warnings") ?: JSONArray()
        return PolicyAuditResult(
            passed = o.optBoolean("passed", false),
            overallVerdict = o.optString("overallVerdict", "WARNING"),
            scriptCheckPassed = o.optBoolean("scriptCheckPassed", true),
            mediaLicensingCheckPassed = o.optBoolean("mediaLicensingCheckPassed", true),
            captionHashtagCheckPassed = o.optBoolean("captionHashtagCheckPassed", true),
            syntheticDisclosurePassed = o.optBoolean("syntheticDisclosurePassed", hasSyntheticDisclosure),
            violations = (0 until violationsArr.length()).map { violationsArr.getString(it) },
            warnings = (0 until warningsArr.length()).map { warningsArr.getString(it) },
            score = o.optLong("score", 80L).coerceIn(0L, 100L),
            summary = o.optString("summary", "Automated policy review completed. Platform approval remains subject to official platform review.")
        )
    }

    suspend fun analyzeAndDraftReply(
        platform: SocialPlatform,
        authorName: String,
        commentText: String,
        recentMemory: List<AiMemoryRecord>
    ): CommentTriageResult {
        val schema = Schema.obj(
            properties = mapOf(
                "languageDetected" to Schema.string("English, Hindi, or Hinglish"),
                "category" to Schema.enumeration(listOf("QUESTION", "FEEDBACK", "SPAM", "ABUSIVE", "COMPLAINT", "COLLAB")),
                "riskLevel" to Schema.enumeration(listOf("LOW", "MEDIUM", "HIGH")),
                "suggestedReply" to Schema.string("Natural, helpful, non-repetitive contextual reply; empty if SPAM/ABUSIVE"),
                "reasoning" to Schema.string("Classification explanation")
            )
        )

        val contextNotes = recentMemory.take(4).joinToString("\n") { "- ${it.topic}: ${it.summary}" }
            .ifBlank { "No prior brand context." }

        val prompt = """
            Analyze this audience comment on ${platform.name} from @$authorName:
            "$commentText"

            Channel context:
            $contextNotes

            Instructions:
            - Understand English, Hindi, and mixed Hinglish comments accurately.
            - Classify into QUESTION, FEEDBACK, SPAM, ABUSIVE, COMPLAINT, or COLLAB.
            - Set riskLevel to HIGH for complaints, legal/financial claims, sensitive issues, abuse, or collaboration contracts (requires owner approval).
            - Draft a helpful, concise, natural reply matching the commenter's language. NEVER claim to be human. NEVER generate spam.
        """.trimIndent()

        val jsonStr = streamStructuredJson(schema, prompt, maxTokens = 2048)
        val o = JSONObject(jsonStr)
        return CommentTriageResult(
            languageDetected = o.optString("languageDetected", "English"),
            category = o.optString("category", "QUESTION"),
            riskLevel = o.optString("riskLevel", "LOW"),
            suggestedReply = o.optString("suggestedReply", ""),
            reasoning = o.optString("reasoning", "Classified by Shivam AI Comment Intelligence.")
        )
    }

    suspend fun generateEarningBlueprint(
        niche: String,
        goalType: String,
        language: ContentLanguage,
        connectedAccountsSummary: String
    ): EarningBlueprint {
        val schema = Schema.obj(
            properties = mapOf(
                "streamType" to Schema.enumeration(listOf("AFFILIATE", "SPONSORSHIP", "DIGITAL_PRODUCT", "SERVICE")),
                "title" to Schema.string("Short actionable name for this monetization offer or campaign"),
                "videoTopic" to Schema.string("Specific high-RPM or buyer-intent original video topic to produce"),
                "affiliateOrOfferCta" to Schema.string("Compliant pinned comment / video description CTA encouraging viewers cleanly without deceptive claims"),
                "sponsorPitchMessage" to Schema.string("Ready-to-send brand sponsorship outreach message or pitch email/DM"),
                "monetizationTips" to Schema.string("Practical tips including honest disclaimer that earnings depend on audience engagement and compliance")
            )
        )

        val prompt = """
            Build a practical, policy-compliant creator monetization blueprint for niche: "${niche.ifBlank { "AI Tools & Tech Tutorials" }}".
            Monetization Goal: $goalType
            Output Language: ${language.name} (If HI use crisp natural Hindi in Devanagari; if HINGLISH use natural conversational Hindi+English; if EN use clear English).
            Connected Channel Stats: $connectedAccountsSummary

            Rules:
            - Focus on real creator income paths: High-RPM AdSense videos, Affiliate product/tool recommendations (Amazon, Flipkart, SaaS), Brand Sponsorship outreach, or Digital Products/Services.
            - Suggest a concrete videoTopic designed for buyer intent or high advertiser demand.
            - Write a natural, compliant affiliateOrOfferCta ready to paste in a pinned comment or bio.
            - Write a polite, professional sponsorPitchMessage ready to send to a brand manager via email or DM.
            - Never guarantee revenue or fabricate earnings figures. Mention disclosure ("#ad" / affiliate disclosure) where applicable.
        """.trimIndent()

        val jsonStr = streamStructuredJson(schema, prompt, maxTokens = 4096)
        val o = JSONObject(jsonStr)
        return EarningBlueprint(
            streamType = o.optString("streamType", "AFFILIATE"),
            title = o.optString("title", "Creator Monetization Campaign").take(150),
            videoTopic = o.optString("videoTopic", "Top 5 Tools That Save Hours Weekly"),
            affiliateOrOfferCta = o.optString("affiliateOrOfferCta", "Check the pinned comment link for the official tools mentioned (affiliate disclosure)."),
            sponsorPitchMessage = o.optString("sponsorPitchMessage", "Hi Team, I create practical creator tech videos and would love to collaborate on an integrated review."),
            monetizationTips = o.optString("monetizationTips", "Disclose affiliate links clearly and focus on helpful tutorials.")
        )
    }

    companion object {
        private const val TAG = "ShivamAiBrain"
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val IMAGE_MODEL = "gemini-nano-banana-2.1"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private const val IMAGE_TIMEOUT_MS = 60_000L

        private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
        )

        private const val SYSTEM_BRAIN_PROMPT = """
            You are SHIVAM AI, an autonomous social media strategy, production, compliance, and community intelligence engine managing YouTube, Instagram, and Facebook for the owner.
            Core principles:
            1. Never fabricate analytics, earnings, or platform approvals.
            2. Never claim automated policy checks guarantee platform approval.
            3. Never claim to be a human when drafting replies.
            4. Respect platform policies, originality, synthetic-content disclosures, and owner limits.
        """
    }
}
