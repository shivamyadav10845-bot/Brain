package com.example.network

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class PlatformAccountInfo(
    val externalId: String,
    val displayName: String,
    val handle: String,
    val followerCount: Long,
    val videoCount: Long,
    val permissionsSummary: String
)

data class RemoteCommentItem(
    val remoteId: String,
    val authorName: String,
    val text: String
)

data class RemoteAnalyticsSummary(
    val views: Long,
    val watchTimeMinutes: Long,
    val likes: Long,
    val commentsCount: Long,
    val shares: Long
)

data class RemotePublishResponse(
    val remoteMediaId: String,
    val remoteUrl: String
)

data class YouTubeRevenueReport(
    val estimatedRevenueUsd: Double,
    val estimatedAdRevenueUsd: Double = 0.0,
    val adImpressions: Long = 0L,
    val views: Long,
    val watchTimeMinutes: Long,
    val periodLabel: String
)

data class MetaInsightsReport(
    val impressions: Long,
    val videoViews: Long,
    val adBreakEarningsUsd: Double,
    val monetizationActive: Boolean,
    val note: String
)

class SocialPlatformClients {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    // ==================== OAUTH 2.0 URL BUILDERS ====================

    fun buildGoogleYouTubeOAuthUrl(clientId: String, redirectUri: String = DEFAULT_REDIRECT_URI): String {
        return Uri.parse("https://accounts.google.com/o/oauth2/v2/auth").buildUpon()
            .appendQueryParameter("client_id", clientId.trim())
            .appendQueryParameter("redirect_uri", redirectUri)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("access_type", "offline")
            .appendQueryParameter("prompt", "consent")
            .appendQueryParameter(
                "scope",
                "https://www.googleapis.com/auth/youtube.upload https://www.googleapis.com/auth/youtube.force-ssl https://www.googleapis.com/auth/youtube.readonly https://www.googleapis.com/auth/yt-analytics.readonly https://www.googleapis.com/auth/yt-analytics-monetary.readonly"
            )
            .appendQueryParameter("state", "youtube_oauth")
            .build()
            .toString()
    }

    fun buildMetaOAuthUrl(appId: String, redirectUri: String = DEFAULT_REDIRECT_URI): String {
        return Uri.parse("https://www.facebook.com/v21.0/dialog/oauth").buildUpon()
            .appendQueryParameter("client_id", appId.trim())
            .appendQueryParameter("redirect_uri", redirectUri)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter(
                "scope",
                "pages_show_list,pages_read_engagement,pages_manage_posts,pages_manage_engagement,read_insights,instagram_basic,instagram_content_publish,instagram_manage_comments,instagram_manage_insights"
            )
            .appendQueryParameter("state", "meta_oauth")
            .build()
            .toString()
    }

    suspend fun exchangeGoogleAuthCode(
        code: String,
        clientId: String,
        clientSecret: String,
        redirectUri: String = DEFAULT_REDIRECT_URI
    ): Result<Pair<String, String?>> = withContext(Dispatchers.IO) {
        runCatching {
            val body = FormBody.Builder()
                .add("code", code)
                .add("client_id", clientId)
                .add("client_secret", clientSecret)
                .add("redirect_uri", redirectUri)
                .add("grant_type", "authorization_code")
                .build()
            val req = Request.Builder().url("https://oauth2.googleapis.com/token").post(body).build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Google OAuth token exchange failed (${resp.code}): $raw")
                val json = JSONObject(raw)
                val access = json.getString("access_token")
                val refresh = json.optString("refresh_token").takeIf { it.isNotBlank() }
                access to refresh
            }
        }
    }

    suspend fun refreshGoogleAccessToken(
        refreshToken: String,
        clientId: String,
        clientSecret: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val body = FormBody.Builder()
                .add("refresh_token", refreshToken)
                .add("client_id", clientId)
                .add("client_secret", clientSecret)
                .add("grant_type", "refresh_token")
                .build()
            val req = Request.Builder().url("https://oauth2.googleapis.com/token").post(body).build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Google token refresh failed (${resp.code}): $raw")
                JSONObject(raw).getString("access_token")
            }
        }
    }

    suspend fun revokeGoogleToken(token: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val body = FormBody.Builder().add("token", token).build()
            val req = Request.Builder().url("https://oauth2.googleapis.com/revoke").post(body).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 400) {
                    error("Google token revocation failed (${resp.code})")
                }
            }
        }
    }

    // ==================== YOUTUBE DATA API v3 & ANALYTICS ====================

    suspend fun fetchYouTubeChannel(accessToken: String): Result<PlatformAccountInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://www.googleapis.com/youtube/v3/channels?part=snippet,statistics&mine=true")
                .header("Authorization", "Bearer $accessToken")
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("YouTube channels API failed (${resp.code}): $raw")
                val items = JSONObject(raw).optJSONArray("items")
                if (items == null || items.length() == 0) {
                    error("No YouTube channel found for authorized Google account.")
                }
                val ch = items.getJSONObject(0)
                val snippet = ch.getJSONObject("snippet")
                val stats = ch.getJSONObject("statistics")
                PlatformAccountInfo(
                    externalId = ch.getString("id"),
                    displayName = snippet.optString("title", "YouTube Channel"),
                    handle = snippet.optString("customUrl", "@channel"),
                    followerCount = stats.optString("subscriberCount", "0").toLongOrNull() ?: 0L,
                    videoCount = stats.optString("videoCount", "0").toLongOrNull() ?: 0L,
                    permissionsSummary = "YouTube Data v3 + Analytics authorized"
                )
            }
        }
    }

    suspend fun fetchYouTubeComments(accessToken: String, channelId: String): Result<List<RemoteCommentItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://www.googleapis.com/youtube/v3/commentThreads?part=snippet&allThreadsRelatedToChannelId=$channelId&maxResults=15"
                val req = Request.Builder().url(url).header("Authorization", "Bearer $accessToken").build()
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error("YouTube comments API failed (${resp.code}): $raw")
                    val items = JSONObject(raw).optJSONArray("items") ?: return@use emptyList()
                    (0 until items.length()).map { i ->
                        val top = items.getJSONObject(i).getJSONObject("snippet").getJSONObject("topLevelComment")
                        val sn = top.getJSONObject("snippet")
                        RemoteCommentItem(
                            remoteId = top.getString("id"),
                            authorName = sn.optString("authorDisplayName", "Viewer"),
                            text = sn.optString("textOriginal", sn.optString("textDisplay", ""))
                        )
                    }
                }
            }
        }

    suspend fun replyToYouTubeComment(
        accessToken: String,
        parentCommentId: String,
        replyText: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("snippet", JSONObject().apply {
                    put("parentId", parentCommentId)
                    put("textOriginal", replyText)
                })
            }.toString()
            val req = Request.Builder()
                .url("https://www.googleapis.com/youtube/v3/comments?part=snippet")
                .header("Authorization", "Bearer $accessToken")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("YouTube comment reply failed (${resp.code}): ${resp.body?.string()}")
                }
            }
        }
    }

    suspend fun uploadYouTubeVideo(
        accessToken: String,
        videoFile: File,
        title: String,
        description: String,
        tags: List<String>,
        privacyStatus: String = "private",
        containsSyntheticMedia: Boolean = true
    ): Result<RemotePublishResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val metadata = JSONObject().apply {
                put("snippet", JSONObject().apply {
                    put("title", title.take(100))
                    put("description", description)
                    put("tags", org.json.JSONArray(tags.map { it.removePrefix("#") }.take(15)))
                    put("categoryId", "28")
                })
                put("status", JSONObject().apply {
                    put("privacyStatus", privacyStatus)
                    put("selfDeclaredMadeForKids", false)
                    put("containsSyntheticMedia", containsSyntheticMedia)
                })
            }.toString()

            val initReq = Request.Builder()
                .url("https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status")
                .header("Authorization", "Bearer $accessToken")
                .header("X-Upload-Content-Length", videoFile.length().toString())
                .header("X-Upload-Content-Type", "video/mp4")
                .post(metadata.toRequestBody("application/json; charset=UTF-8".toMediaType()))
                .build()

            val uploadUrl = client.newCall(initReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("YouTube resumable upload init failed (${resp.code}): ${resp.body?.string()}")
                }
                resp.header("Location") ?: error("YouTube upload init missing Location header")
            }

            val uploadReq = Request.Builder()
                .url(uploadUrl)
                .put(videoFile.asRequestBody("video/mp4".toMediaType()))
                .build()

            client.newCall(uploadReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("YouTube video upload failed (${resp.code}): $raw")
                val id = JSONObject(raw).getString("id")
                RemotePublishResponse(
                    remoteMediaId = id,
                    remoteUrl = "https://www.youtube.com/watch?v=$id"
                )
            }
        }
    }

    suspend fun uploadYouTubeThumbnail(
        accessToken: String,
        videoId: String,
        thumbnailFile: File
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://www.googleapis.com/upload/youtube/v3/thumbnails/set?videoId=$videoId")
                .header("Authorization", "Bearer $accessToken")
                .post(thumbnailFile.asRequestBody("image/jpeg".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("YouTube thumbnail upload failed (${resp.code}): ${resp.body?.string()}")
                }
            }
        }
    }

    suspend fun fetchYouTubeRevenueReport(accessToken: String): Result<YouTubeRevenueReport> =
        withContext(Dispatchers.IO) {
            runCatching {
                val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                val endCal = java.util.Calendar.getInstance()
                val endDate = fmt.format(endCal.time)
                endCal.add(java.util.Calendar.DAY_OF_YEAR, -30)
                val startDate = fmt.format(endCal.time)

                val fullUrl = "https://youtubeanalytics.googleapis.com/v2/reports" +
                    "?ids=channel==MINE" +
                    "&startDate=$startDate" +
                    "&endDate=$endDate" +
                    "&metrics=estimatedRevenue,estimatedAdRevenue,adImpressions,views,estimatedMinutesWatched"
                val fullReq = Request.Builder()
                    .url(fullUrl)
                    .header("Authorization", "Bearer $accessToken")
                    .build()

                val fullResp = client.newCall(fullReq).execute().use { resp ->
                    resp.isSuccessful to resp.body?.string().orEmpty()
                }
                if (fullResp.first) {
                    val rows = JSONObject(fullResp.second).optJSONArray("rows")
                    var revenue = 0.0
                    var adRevenue = 0.0
                    var adImpressions = 0L
                    var views = 0L
                    var watchMinutes = 0L
                    if (rows != null && rows.length() > 0) {
                        val row = rows.getJSONArray(0)
                        revenue = row.optDouble(0, 0.0).coerceAtLeast(0.0)
                        adRevenue = row.optDouble(1, 0.0).coerceAtLeast(0.0)
                        adImpressions = row.optLong(2, 0L).coerceAtLeast(0L)
                        views = row.optLong(3, 0L).coerceAtLeast(0L)
                        watchMinutes = row.optLong(4, 0L).coerceAtLeast(0L)
                    }
                    return@runCatching YouTubeRevenueReport(
                        estimatedRevenueUsd = revenue,
                        estimatedAdRevenueUsd = adRevenue,
                        adImpressions = adImpressions,
                        views = views,
                        watchTimeMinutes = watchMinutes,
                        periodLabel = "$startDate to $endDate"
                    )
                }

                // Fallback query when adImpressions metric isn't supported for the channel
                val basicUrl = "https://youtubeanalytics.googleapis.com/v2/reports" +
                    "?ids=channel==MINE" +
                    "&startDate=$startDate" +
                    "&endDate=$endDate" +
                    "&metrics=estimatedRevenue,views,estimatedMinutesWatched"
                val basicReq = Request.Builder()
                    .url(basicUrl)
                    .header("Authorization", "Bearer $accessToken")
                    .build()

                client.newCall(basicReq).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        error("YouTube Analytics API (${resp.code}): requires YPP monetization & yt-analytics-monetary.readonly scope.")
                    }
                    val json = JSONObject(raw)
                    val rows = json.optJSONArray("rows")
                    var revenue = 0.0
                    var views = 0L
                    var watchMinutes = 0L
                    if (rows != null && rows.length() > 0) {
                        val row = rows.getJSONArray(0)
                        revenue = row.optDouble(0, 0.0).coerceAtLeast(0.0)
                        views = row.optLong(1, 0L).coerceAtLeast(0L)
                        watchMinutes = row.optLong(2, 0L).coerceAtLeast(0L)
                    }
                    YouTubeRevenueReport(
                        estimatedRevenueUsd = revenue,
                        estimatedAdRevenueUsd = revenue,
                        adImpressions = 0L,
                        views = views,
                        watchTimeMinutes = watchMinutes,
                        periodLabel = "$startDate to $endDate"
                    )
                }
            }
        }

    // ==================== INSTAGRAM PROFESSIONAL API ====================

    suspend fun fetchInstagramAccount(
        igUserId: String,
        accessToken: String
    ): Result<PlatformAccountInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://graph.facebook.com/v21.0/$igUserId?fields=id,username,name,followers_count,media_count&access_token=$accessToken"
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Instagram Graph API failed (${resp.code}): $raw")
                val j = JSONObject(raw)
                PlatformAccountInfo(
                    externalId = j.getString("id"),
                    displayName = j.optString("name", j.optString("username", "Instagram Pro")),
                    handle = "@${j.optString("username", "instagram")}",
                    followerCount = j.optLong("followers_count", 0L),
                    videoCount = j.optLong("media_count", 0L),
                    permissionsSummary = "Instagram Professional API (media, publish, insights, comments)"
                )
            }
        }
    }

    suspend fun publishInstagramReelFromPublicUrl(
        igUserId: String,
        accessToken: String,
        publicVideoUrl: String,
        caption: String
    ): Result<RemotePublishResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val createBody = FormBody.Builder()
                .add("media_type", "REELS")
                .add("video_url", publicVideoUrl)
                .add("caption", caption)
                .add("access_token", accessToken)
                .build()
            val createReq = Request.Builder()
                .url("https://graph.facebook.com/v21.0/$igUserId/media")
                .post(createBody)
                .build()
            val containerId = client.newCall(createReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Instagram container creation failed (${resp.code}): $raw")
                JSONObject(raw).getString("id")
            }

            val pubBody = FormBody.Builder()
                .add("creation_id", containerId)
                .add("access_token", accessToken)
                .build()
            val pubReq = Request.Builder()
                .url("https://graph.facebook.com/v21.0/$igUserId/media_publish")
                .post(pubBody)
                .build()
            client.newCall(pubReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Instagram media_publish failed (${resp.code}): $raw")
                val id = JSONObject(raw).getString("id")
                RemotePublishResponse(remoteMediaId = id, remoteUrl = "https://www.instagram.com/reel/$id")
            }
        }
    }

    // ==================== FACEBOOK GRAPH API ====================

    suspend fun fetchFacebookPage(
        pageId: String,
        pageAccessToken: String
    ): Result<PlatformAccountInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://graph.facebook.com/v21.0/$pageId?fields=id,name,username,followers_count,fan_count&access_token=$pageAccessToken"
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Facebook Page API failed (${resp.code}): $raw")
                val j = JSONObject(raw)
                PlatformAccountInfo(
                    externalId = j.getString("id"),
                    displayName = j.optString("name", "Facebook Page"),
                    handle = j.optString("username", j.optString("name", "fbpage")),
                    followerCount = j.optLong("followers_count", j.optLong("fan_count", 0L)),
                    videoCount = 0L,
                    permissionsSummary = "Facebook Page Graph API (videos, reels, insights, comments)"
                )
            }
        }
    }

    suspend fun publishFacebookVideo(
        pageId: String,
        pageAccessToken: String,
        videoFile: File,
        title: String,
        description: String
    ): Result<RemotePublishResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("access_token", pageAccessToken)
                .addFormDataPart("title", title)
                .addFormDataPart("description", description)
                .addFormDataPart("source", videoFile.name, videoFile.asRequestBody("video/mp4".toMediaType()))
                .build()
            val req = Request.Builder()
                .url("https://graph-video.facebook.com/v21.0/$pageId/videos")
                .post(multipart)
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Facebook video upload failed (${resp.code}): $raw")
                val id = JSONObject(raw).getString("id")
                RemotePublishResponse(remoteMediaId = id, remoteUrl = "https://www.facebook.com/$pageId/videos/$id")
            }
        }
    }

    suspend fun fetchInstagramInsightsSummary(
        igUserId: String,
        accessToken: String
    ): Result<MetaInsightsReport> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://graph.facebook.com/v21.0/$igUserId/insights?metric=reach,views&period=day&access_token=$accessToken"
            val req = Request.Builder().url(url).build()
            var reach = 0L
            var views = 0L
            val ok = client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val data = JSONObject(raw).optJSONArray("data")
                    if (data != null) {
                        for (i in 0 until data.length()) {
                            val metric = data.getJSONObject(i)
                            val name = metric.optString("name")
                            val values = metric.optJSONArray("values")
                            val latest = if (values != null && values.length() > 0) {
                                values.getJSONObject(values.length() - 1).optLong("value", 0L)
                            } else 0L
                            if (name == "reach") reach = latest
                            if (name == "views") views = latest
                        }
                    }
                    true
                } else {
                    false
                }
            }
            MetaInsightsReport(
                impressions = reach,
                videoViews = views,
                adBreakEarningsUsd = 0.0,
                monetizationActive = false,
                note = if (ok) {
                    "Instagram Graph API insights synced. Instagram ad/bonus payouts are managed inside Meta Professional Dashboard."
                } else {
                    "Connected to Instagram Professional API. Add instagram_manage_insights permission to view daily reach/views."
                }
            )
        }
    }

    suspend fun fetchFacebookInsightsAndAdEarnings(
        pageId: String,
        pageAccessToken: String
    ): Result<MetaInsightsReport> = withContext(Dispatchers.IO) {
        runCatching {
            // 1. Standard 28-day Page reach & video views
            var impressions = 0L
            var videoViews = 0L
            val insightsUrl = "https://graph.facebook.com/v21.0/$pageId/insights?metric=page_impressions,page_video_views&period=days_28&access_token=$pageAccessToken"
            client.newCall(Request.Builder().url(insightsUrl).build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val data = JSONObject(raw).optJSONArray("data")
                    if (data != null) {
                        for (i in 0 until data.length()) {
                            val metric = data.getJSONObject(i)
                            val name = metric.optString("name")
                            val values = metric.optJSONArray("values")
                            val latest = if (values != null && values.length() > 0) {
                                values.getJSONObject(values.length() - 1).optLong("value", 0L)
                            } else 0L
                            if (name == "page_impressions") impressions = latest
                            if (name == "page_video_views") videoViews = latest
                        }
                    }
                }
            }

            // 2. Attempt Facebook In-Stream Ads earnings metric (returns data only if page has active Meta In-Stream Ads + read_insights)
            var adEarnings = 0.0
            var monetizationActive = false
            val adBreakUrl = "https://graph.facebook.com/v21.0/$pageId/insights?metric=page_video_ad_break_earnings&period=days_28&access_token=$pageAccessToken"
            client.newCall(Request.Builder().url(adBreakUrl).build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val data = JSONObject(raw).optJSONArray("data")
                    if (data != null && data.length() > 0) {
                        val values = data.getJSONObject(0).optJSONArray("values")
                        if (values != null && values.length() > 0) {
                            adEarnings = values.getJSONObject(values.length() - 1).optDouble("value", 0.0).coerceAtLeast(0.0)
                            monetizationActive = true
                        }
                    }
                }
            }

            MetaInsightsReport(
                impressions = impressions,
                videoViews = videoViews,
                adBreakEarningsUsd = adEarnings,
                monetizationActive = monetizationActive,
                note = if (monetizationActive) {
                    "Verified via Facebook Graph API v21.0 In-Stream Ads"
                } else {
                    "Page views synced. Enable Facebook In-Stream Ads & read_insights in Meta Business Suite for live ad revenue."
                }
            )
        }
    }

    // ==================== CLOUD FFMPEG WORKER BRIDGE ====================

    suspend fun checkCloudWorkerHealth(workerBaseUrl: String, bearerToken: String?): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanUrl = workerBaseUrl.trim().trimEnd('/')
                val reqBuilder = Request.Builder().url("$cleanUrl/health")
                if (!bearerToken.isNullOrBlank()) {
                    reqBuilder.header("Authorization", "Bearer $bearerToken")
                }
                client.newCall(reqBuilder.build()).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error("Cloud FFmpeg worker unreachable (${resp.code})")
                    raw.ifBlank { "Worker online (HTTP ${resp.code})" }
                }
            }
        }

    companion object {
        const val DEFAULT_REDIRECT_URI = "shivamai://oauth/callback"
    }
}
