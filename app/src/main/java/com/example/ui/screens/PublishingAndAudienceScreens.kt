package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AudienceComment
import com.example.data.model.PublishingJob
import com.example.data.model.SocialPlatform
import com.example.data.model.VideoProject
import com.example.ui.components.MetricTile
import com.example.ui.components.NeonCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.platformColor
import com.example.ui.components.statusColor
import com.example.ui.i18n.tr
import com.example.ui.state.ShivamDashboardSnapshot
import com.example.ui.theme.CyberBlue
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PublishingManagerScreen(
    snapshot: ShivamDashboardSnapshot,
    onExecuteJobNow: (PublishingJob, VideoProject?) -> Unit,
    onCancelJob: (String) -> Unit
) {
    val formatter = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth()) {
                SectionHeader(
                    title = tr("Publishing Manager", "पब्लिशिंग मैनेजर"),
                    subtitle = tr(
                        "Persistent multi-platform scheduler with policy gates, retry recovery, and confirmed API delivery.",
                        "पॉलिसी जांच, री-ट्राय और API डिलीवरी कन्फर्मेशन के साथ ऑटोमैटिक शेड्यूलर।"
                    )
                )
            }
        }

        if (snapshot.publishingQueue.isEmpty()) {
            item {
                NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(34.dp))
                    Text(tr("Publishing Queue Empty", "पब्लिशिंग कतार खाली है"), style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = tr(
                            "Render a video in Video Generator and tap 'Queue for Official Publishing'. Real uploads require verified OAuth authorization.",
                            "वीडियो जनरेटर में वीडियो बनाएँ और 'पब्लिश करने के लिए कतार में लगाएँ' पर टैप करें। अपलोड के लिए OAuth लॉगिन ज़रूरी है।"
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(snapshot.publishingQueue, key = { it.id }) { job ->
            val project = snapshot.projects.firstOrNull { it.id == job.projectId }
            NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(job.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    StatusPill(text = job.status, color = statusColor(job.status))
                }
                Text(
                    text = "${job.platform} • ${job.format} • ${tr("Scheduled", "निर्धारित")}: ${formatter.format(Date(job.scheduledTimeMillis))} • ${tr("Retries", "पुनः प्रयास")}: ${job.retryCount}",
                    style = MaterialTheme.typography.labelMedium,
                    color = platformColor(job.platform)
                )
                job.errorMessage?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodyMedium, color = StatusCrimson)
                }
                job.remoteUrl?.let { url ->
                    Text("${tr("Confirmed URL", "पब्लिश लिंक")}: $url", style = MaterialTheme.typography.labelMedium, color = StatusEmerald)
                }

                if (job.status != "PUBLISHED" && job.status != "CANCELLED") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onExecuteJobNow(job, project) },
                            modifier = Modifier.weight(1f).height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = ObsidianBlack)
                        ) {
                            Text(if (job.status == "FAILED") tr("Retry Upload", "फिर से अपलोड करें") else tr("Publish Now", "अभी पब्लिश करें"))
                        }
                        OutlinedButton(
                            onClick = { onCancelJob(job.id) },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Filled.Cancel, contentDescription = null, tint = StatusCrimson, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(tr("Cancel", "रद्द करें"), color = StatusCrimson)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AudienceIntelligenceScreen(
    snapshot: ShivamDashboardSnapshot,
    onDiscoverOpportunities: (String) -> Unit
) {
    val avgRetention = snapshot.analytics.map { it.retentionPercent }.filter { it > 0.0 }.average().takeIf { !it.isNaN() } ?: 0.0
    val topIdeas = snapshot.ideas.sortedByDescending { it.opportunityScore }
    val viewerQuestions = snapshot.comments.filter { it.category == "QUESTION" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth()) {
                SectionHeader(
                    title = tr("Audience Intelligence", "ऑडियंस इंटेलिजेंस"),
                    subtitle = tr(
                        "Identifies high-retention topics, viewer questions, and transparent opportunity scores.",
                        "बेहतर रिटेंशन वाले विषय, दर्शकों के सवाल और साफ़ अवसर स्कोर दिखाता है।"
                    )
                )
            }
        }

        item {
            Row(
                modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(tr("AVG RETENTION", "औसत रिटेंशन"), String.format(Locale.US, "%.1f%%", avgRetention), NeonCyan, Modifier.weight(1f))
                MetricTile(tr("VIEWER QUESTIONS", "दर्शकों के सवाल"), "${viewerQuestions.size}", ElectricPurple, Modifier.weight(1f))
                MetricTile(tr("OPPORTUNITIES", "नए अवसर"), "${topIdeas.size}", CyberBlue, Modifier.weight(1f))
            }
        }

        item {
            NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Insights, contentDescription = null, tint = NeonCyan)
                    Text(tr("Recommendation Engine", "सुझाव इंजन"), style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    text = tr(
                        "Opportunity scores are calculated transparently from synced retention, comment questions, and historical AI memory. Viral success is never promised.",
                        "अवसर स्कोर आपके सिंक किए गए रिटेंशन, कमेंट सवालों और AI मेमोरी पर आधारित हैं। वायरल होने का कोई झूठा दावा नहीं किया जाता।"
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { onDiscoverOpportunities("Audience-Requested Deep Dives") },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = ObsidianBlack)
                ) {
                    Text(tr("Refresh Audience Opportunities", "दर्शकों के नए सुझाव खोजें"))
                }
            }
        }

        items(topIdeas, key = { it.id }) { idea ->
            NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(idea.topic, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    StatusPill(text = "${tr("Score", "स्कोर")} ${idea.opportunityScore}", color = NeonCyan)
                }
                idea.targetAudienceSegment?.let {
                    Text("${tr("Segment", "वर्ग")}: $it", style = MaterialTheme.typography.labelMedium, color = ElectricPurple)
                }
                idea.trendSignal?.let {
                    Text("${tr("Signal", "संकेत")}: $it", style = MaterialTheme.typography.labelMedium, color = StatusEmerald)
                }
                Text("${tr("Why selected", "चयन का कारण")}: ${idea.reasoning}", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun CommentsManagerScreen(
    snapshot: ShivamDashboardSnapshot,
    onAnalyzeComment: (SocialPlatform, String, String) -> Unit,
    onApproveReply: (AudienceComment, String) -> Unit
) {
    var selectedPlatform by remember { mutableStateOf(SocialPlatform.YOUTUBE) }
    var authorName by remember { mutableStateOf("") }
    var commentText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth()) {
                SectionHeader(
                    title = tr("Comments Manager", "कमेंट्स मैनेजर"),
                    subtitle = tr(
                        "Understands Hindi, English & Hinglish comments. Escalates high-risk issues to owner; never claims to be human.",
                        "हिंदी, इंग्लिश और हिंग्लिश कमेंट समझता है। संवेदनशील कमेंट ओनर की मंज़ूरी के लिए भेजता है।"
                    )
                )
            }
        }

        item {
            NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Forum, contentDescription = null, tint = ElectricPurple)
                    Text(tr("Classify & Draft Contextual Reply", "कमेंट जांचें और रिप्लाई ड्राफ्ट करें"), style = MaterialTheme.typography.titleLarge)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SocialPlatform.entries.forEach { p ->
                        FilterChip(
                            selected = selectedPlatform == p,
                            onClick = { selectedPlatform = p },
                            label = { Text(p.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = authorName,
                    onValueChange = { authorName = it },
                    label = { Text(tr("Viewer Handle", "दर्शक का नाम / हैंडल")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { commentText = it },
                    label = { Text(tr("Comment Text (English, Hindi, or Hinglish)", "कमेंट टेक्स्ट (इंग्लिश, हिंदी या हिंग्लिश)")) },
                    modifier = Modifier.fillMaxWidth().testTag("comment_text_input")
                )
                Button(
                    onClick = {
                        onAnalyzeComment(selectedPlatform, authorName, commentText)
                        commentText = ""
                        authorName = ""
                    },
                    enabled = commentText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("analyze_comment_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple)
                ) {
                    Text(tr("Triage & Draft AI Reply", "AI से रिप्लाई तैयार करें"))
                }
            }
        }

        items(snapshot.comments, key = { it.id }) { comment ->
            var replyDraft by remember(comment.id, comment.suggestedReply) {
                mutableStateOf(comment.finalReply ?: comment.suggestedReply.orEmpty())
            }
            NeonCard(
                modifier = Modifier.widthIn(max = 840.dp),
                accentColor = if (comment.riskLevel == "HIGH") StatusCrimson else platformColor(comment.platform).copy(alpha = 0.4f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("@${comment.authorName} • ${comment.platform}", style = MaterialTheme.typography.titleMedium)
                    StatusPill(text = "${comment.category} • ${comment.riskLevel}", color = statusColor(comment.status))
                }
                Text(comment.commentText, style = MaterialTheme.typography.bodyLarge)
                comment.languageDetected?.let {
                    Text("${tr("Language", "भाषा")}: $it • ${tr("Status", "स्थिति")}: ${comment.status}", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                }

                if (comment.status != "REPLIED" && comment.status != "HIDDEN") {
                    OutlinedTextField(
                        value = replyDraft,
                        onValueChange = { replyDraft = it },
                        label = { Text(tr("Owner-Editable Reply", "संपादित करने योग्य रिप्लाई")) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onApproveReply(comment, replyDraft) },
                        enabled = replyDraft.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = ObsidianBlack)
                    ) {
                        Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(if (comment.remoteCommentId != null) tr("Approve & Post Live Reply", "मंज़ूर करें और लाइव भेजें") else tr("Approve Reply", "रिप्लाई मंज़ूर करें"))
                    }
                } else if (!comment.finalReply.isNullOrBlank()) {
                    Text("${tr("Replied", "भेजा गया रिप्लाई")}: ${comment.finalReply}", style = MaterialTheme.typography.bodyMedium, color = StatusEmerald)
                }
            }
        }
    }
}
