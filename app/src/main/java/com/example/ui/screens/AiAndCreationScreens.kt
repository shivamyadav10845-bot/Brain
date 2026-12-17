package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.ScheduleSend
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.ContentLanguage
import com.example.data.model.SocialPlatform
import com.example.data.model.VideoProject
import com.example.ui.components.NeonCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.VideoPreviewDialog
import com.example.ui.components.platformColor
import com.example.ui.components.statusColor
import com.example.ui.i18n.tr
import com.example.ui.state.BrainChatState
import com.example.ui.state.ShivamDashboardSnapshot
import com.example.ui.state.StudioActionState
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import java.io.File

@Composable
fun AiBrainScreen(
    snapshot: ShivamDashboardSnapshot,
    chatState: BrainChatState,
    onAskBrain: (String) -> Unit,
    onAddMemory: (String, String, String, String) -> Unit
) {
    var prompt by remember { mutableStateOf("") }
    var memTopic by remember { mutableStateOf("") }
    var memLesson by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth()) {
                SectionHeader(
                    title = tr("AI Brain & Operational Memory", "AI ब्रेन और स्थायी मेमोरी"),
                    subtitle = tr(
                        "Gemini strategic reasoning grounded in your persistent memory and platform snapshots.",
                        "आपकी स्थायी मेमोरी और चैनल डेटा पर आधारित Gemini AI की स्मार्ट रणनीति।"
                    )
                )
            }
        }

        item {
            NeonCard(modifier = Modifier.widthIn(max = 840.dp), accentColor = NeonCyan.copy(alpha = 0.5f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Psychology, contentDescription = null, tint = NeonCyan)
                    Text(tr("Consult Strategy Brain", "रणनीति ब्रेन से पूछें"), style = MaterialTheme.typography.titleLarge)
                }
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text(tr("Ask about content strategy, retention, posting schedule, or Hindi/English mix", "कंटेंट रणनीति, व्यूज़, समय या हिंदी/इंग्लिश के बारे में पूछें")) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("ai_brain_prompt_input")
                )
                Button(
                    onClick = { onAskBrain(prompt) },
                    enabled = !chatState.streaming && prompt.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_brain_ask_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = ObsidianBlack)
                ) {
                    if (chatState.streaming) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = ObsidianBlack, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(tr("Analyze with Shivam AI Brain", "शिवम AI ब्रेन से सलाह लें"))
                    }
                }
                if (chatState.responseText.isNotBlank()) {
                    Text(
                        text = chatState.responseText,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                chatState.errorMessage?.let {
                    Text(text = it, color = StatusCrimson, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        item {
            NeonCard(modifier = Modifier.widthIn(max = 840.dp), accentColor = ElectricPurple.copy(alpha = 0.4f)) {
                Text(tr("Teach Persistent Strategy Memory", "AI को स्थायी नियम सिखाएँ"), style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = memTopic,
                    onValueChange = { memTopic = it },
                    label = { Text(tr("Topic / Rule Name", "विषय / नियम का नाम")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = memLesson,
                    onValueChange = { memLesson = it },
                    label = { Text(tr("Lesson Learned / Audience Preference", "सीख / दर्शकों की पसंद")) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        onAddMemory(memTopic, "ALL", memTopic, memLesson)
                        memTopic = ""
                        memLesson = ""
                    },
                    enabled = memTopic.isNotBlank() && memLesson.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(tr("Commit to Long-Term AI Memory", "स्थायी AI मेमोरी में सेव करें"))
                }
            }
        }

        items(snapshot.memories, key = { it.id }) { mem ->
            NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(mem.topic, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    StatusPill(text = "${mem.memoryType} • ${mem.outcomeScore}/100", color = ElectricPurple)
                }
                Text(mem.summary, style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = tr("Lesson: ${mem.lessonLearned}", "सीख: ${mem.lessonLearned}"),
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonCyan
                )
            }
        }
    }
}

@Composable
fun ContentStudioScreen(
    snapshot: ShivamDashboardSnapshot,
    studioState: StudioActionState,
    onDiscoverOpportunities: (String) -> Unit,
    onGenerateScript: (String, SocialPlatform, String, ContentLanguage, Int) -> Unit
) {
    var nicheInput by remember { mutableStateOf("AI Productivity & Tech") }
    var customTopic by remember { mutableStateOf("") }
    var selectedPlatform by remember { mutableStateOf(SocialPlatform.YOUTUBE) }
    var selectedFormat by remember { mutableStateOf("SHORTS") }
    var selectedLang by remember { mutableStateOf(ContentLanguage.HINGLISH) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth()) {
                SectionHeader(
                    title = tr("Content Studio", "कंटेंट स्टूडियो"),
                    subtitle = tr(
                        "Discover transparent data-backed opportunities and generate Hindi, English, or Hinglish scripts.",
                        "बेहतरीन ट्रेंडिंग टॉपिक खोजें और हिंदी, इंग्लिश या हिंग्लिश में वीडियो स्क्रिप्ट बनाएँ।"
                    )
                )
            }
        }

        item {
            NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                Text(tr("1. AI Opportunity Discovery", "1. AI टॉपिक खोज"), style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = nicheInput,
                    onValueChange = { nicheInput = it },
                    label = { Text(tr("Channel Focus / Niche", "चैनल विषय / निश")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onDiscoverOpportunities(nicheInput) },
                    enabled = !studioState.busy,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("discover_topics_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = ObsidianBlack)
                ) {
                    Text(tr("Discover Content Opportunities", "नए कंटेंट आइडिया खोजें"))
                }

                if (studioState.busy) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = NeonCyan)
                    studioState.statusText?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = NeonCyan) }
                } else {
                    studioState.statusText?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = StatusEmerald) }
                    studioState.errorText?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = StatusCrimson) }
                }
            }
        }

        item {
            NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                Text(tr("2. Script Architect (EN / HI / Hinglish)", "2. स्क्रिप्ट लेखक (EN / HI / Hinglish)"), style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = customTopic,
                    onValueChange = { customTopic = it },
                    label = { Text(tr("Video Topic", "वीडियो का टॉपिक")) },
                    modifier = Modifier.fillMaxWidth().testTag("script_topic_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SocialPlatform.entries.forEach { p ->
                        FilterChip(
                            selected = selectedPlatform == p,
                            onClick = { selectedPlatform = p },
                            label = { Text(p.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("SHORTS", "REELS", "STANDARD_VIDEO").forEach { fmt ->
                        FilterChip(
                            selected = selectedFormat == fmt,
                            onClick = { selectedFormat = fmt },
                            label = { Text(fmt.replace("_", " ")) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ContentLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = selectedLang == lang,
                            onClick = { selectedLang = lang },
                            label = { Text(lang.label) }
                        )
                    }
                }
                Button(
                    onClick = {
                        onGenerateScript(customTopic, selectedPlatform, selectedFormat, selectedLang, 45)
                        customTopic = ""
                    },
                    enabled = !studioState.busy && customTopic.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("generate_script_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple)
                ) {
                    Text(tr("Generate Original Script", "नई स्क्रिप्ट बनाएँ"))
                }
            }
        }

        items(snapshot.ideas, key = { it.id }) { idea ->
            NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(idea.topic, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    StatusPill(text = "${tr("Score", "स्कोर")} ${idea.opportunityScore}/100", color = NeonCyan)
                }
                Text(
                    text = "${idea.platform} • ${idea.format} • ${idea.language}",
                    style = MaterialTheme.typography.labelMedium,
                    color = platformColor(idea.platform)
                )
                Text(idea.reasoning, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(
                    onClick = {
                        onGenerateScript(
                            idea.topic,
                            SocialPlatform.fromRaw(idea.platform),
                            idea.format,
                            ContentLanguage.fromRaw(idea.language),
                            45
                        )
                    },
                    enabled = !studioState.busy,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(tr("Turn Topic Into Script", "इस टॉपिक की स्क्रिप्ट बनाएँ"))
                }
            }
        }
    }
}

@Composable
fun VideoGeneratorScreen(
    snapshot: ShivamDashboardSnapshot,
    studioState: StudioActionState,
    onProduceVideo: (VideoProject) -> Unit,
    onSchedulePublish: (VideoProject) -> Unit
) {
    var previewProject by remember { mutableStateOf<VideoProject?>(null) }

    previewProject?.let { proj ->
        val path = proj.localVideoPath
        if (!path.isNullOrBlank()) {
            VideoPreviewDialog(
                title = proj.title,
                videoPath = path,
                audioPath = proj.localAudioPath,
                onDismiss = { previewProject = null }
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth()) {
                SectionHeader(
                    title = tr("Autonomous Video Generator", "ऑटोमैटिक वीडियो जनरेटर"),
                    subtitle = tr(
                        "Generates AI thumbnails, Hindi/English TTS narration, H.264 MP4 renders, and runs Policy Guardian.",
                        "AI थंबनेल, हिंदी/इंग्लिश वॉइसओवर, MP4 वीडियो रेंडर और पॉलिसी गार्डियन जांच करता है।"
                    )
                )
            }
        }

        if (studioState.busy || studioState.statusText != null || studioState.errorText != null) {
            item {
                NeonCard(modifier = Modifier.widthIn(max = 840.dp), accentColor = NeonCyan) {
                    studioState.statusText?.let { Text(it, style = MaterialTheme.typography.titleMedium, color = NeonCyan) }
                    if (studioState.busy) {
                        LinearProgressIndicator(
                            progress = { studioState.renderProgress.coerceIn(0.05f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(6.dp)
                        )
                    }
                    studioState.errorText?.let { Text(it, color = StatusCrimson) }
                }
            }
        }

        if (snapshot.projects.isEmpty()) {
            item {
                NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                    Icon(Icons.Filled.MovieCreation, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(36.dp))
                    Text(tr("No video projects yet", "अभी कोई वीडियो प्रोजेक्ट नहीं है"), style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = tr(
                            "Generate a script in Content Studio or run an Autopilot cycle on Overview to produce your first MP4 video.",
                            "अपना पहला MP4 वीडियो बनाने के लिए कंटेंट स्टूडियो में स्क्रिप्ट बनाएँ या ओवरव्यू से ऑटोपायलट चलाएँ।"
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(snapshot.projects, key = { it.id }) { proj ->
            NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(proj.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    StatusPill(text = proj.status, color = statusColor(proj.status))
                }
                Text(
                    text = "${proj.platform} • ${proj.format} (${proj.aspectRatio}) • ${proj.language} • ${proj.durationSec}s",
                    style = MaterialTheme.typography.labelMedium,
                    color = platformColor(proj.platform)
                )

                val thumbPath = proj.localThumbnailPath
                if (!thumbPath.isNullOrBlank() && File(thumbPath).exists()) {
                    val bmp = remember(thumbPath) { BitmapFactory.decodeFile(thumbPath) }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Thumbnail for ${proj.title}",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, NeonCyan.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                }

                Text(
                    text = proj.hook?.ifBlank { null } ?: proj.scriptBody.take(180),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                proj.policyNotes?.let { notes ->
                    Text(
                        text = "${tr("Policy Score", "पॉलिसी स्कोर")} ${proj.policyScore}/100: $notes",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (proj.status == "POLICY_BLOCKED") StatusCrimson else StatusEmerald
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onProduceVideo(proj) },
                        enabled = !studioState.busy,
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple)
                    ) {
                        Icon(Icons.Filled.MovieCreation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(if (proj.localVideoPath.isNullOrBlank()) tr("Render MP4", "MP4 बनाएँ") else tr("Re-Render", "फिर से बनाएँ"))
                    }

                    if (!proj.localVideoPath.isNullOrBlank() && File(proj.localVideoPath).exists()) {
                        OutlinedButton(
                            onClick = { previewProject = proj },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Filled.PlayCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(tr("Preview", "प्रीव्यू देखें"))
                        }
                    }
                }

                if (!proj.localVideoPath.isNullOrBlank() && proj.status != "POLICY_BLOCKED") {
                    Button(
                        onClick = { onSchedulePublish(proj) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = ObsidianBlack)
                    ) {
                        Icon(Icons.Filled.ScheduleSend, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(tr("Queue for Official Publishing", "पब्लिश करने के लिए कतार में लगाएँ"))
                    }
                }
            }
        }
    }
}
