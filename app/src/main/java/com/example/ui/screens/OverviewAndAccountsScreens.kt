package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.autopilot.AutopilotCycleState
import com.example.data.model.SocialPlatform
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
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald

@Composable
fun OverviewScreen(
    snapshot: ShivamDashboardSnapshot,
    autopilotState: AutopilotCycleState,
    onToggleAutopilot: (Boolean) -> Unit,
    onRunCycle: (String) -> Unit,
    onStopCycle: () -> Unit,
    onNavigate: (String) -> Unit
) {
    var focusNiche by remember { mutableStateOf("AI Tools, Automation & Creator Economy") }

    val connectedCount = snapshot.accounts.count { it.status == "CONNECTED" }
    val publishedCount = snapshot.publishingQueue.count { it.status == "PUBLISHED" }
    val totalViews = snapshot.analytics.sumOf { it.views }
    val pendingReplies = snapshot.comments.count { it.status == "NEEDS_APPROVAL" || it.status == "ESCALATED" }
    val blockedPolicies = snapshot.policyChecks.count { !it.passed }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Hero Autopilot Command Panel
        item {
            Box(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .border(
                        1.dp,
                        if (snapshot.settings.autopilotEnabled) NeonCyan.copy(alpha = 0.7f) else GlassBorder,
                        RoundedCornerShape(22.dp)
                    )
            ) {
                AsyncImage(
                    model = R.drawable.img_hero_brain,
                    contentDescription = tr("Shivam AI Command Center", "शिवम AI कमांड सेंटर"),
                    modifier = Modifier
                        .matchParentSize()
                        .alpha(0.32f),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(ObsidianBlack.copy(alpha = 0.55f), ObsidianBlack.copy(alpha = 0.92f))
                            )
                        )
                )
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SHIVAM AI",
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = tr("AUTONOMOUS MEDIA BRAIN", "ऑटोनॉमस मीडिया ब्रेन"),
                                style = MaterialTheme.typography.labelMedium,
                                color = NeonCyan
                            )
                        }
                        StatusPill(
                            text = if (snapshot.settings.autopilotEnabled) tr("AUTOPILOT ON", "ऑटोपायलट चालू") else tr("AUTOPILOT OFF", "ऑटोपायलट बंद"),
                            color = if (snapshot.settings.autopilotEnabled) StatusEmerald else StatusAmber
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("Master Autopilot Control", "मास्टर ऑटोपायलट कंट्रोल"),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = tr(
                                    "Authorizes AI strategy, MP4 production, compliance checks & scheduled publishing.",
                                    "AI रणनीति, MP4 वीडियो निर्माण, पॉलिसी जांच और ऑटो-पब्लिशिंग की अनुमति देता है।"
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = snapshot.settings.autopilotEnabled,
                            onCheckedChange = onToggleAutopilot,
                            modifier = Modifier.testTag("autopilot_master_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianBlack,
                                checkedTrackColor = NeonCyan
                            )
                        )
                    }

                    OutlinedTextField(
                        value = focusNiche,
                        onValueChange = { focusNiche = it },
                        label = { Text(tr("Autonomous Strategy Niche / Focus", "ऑटोमैटिक चैनल विषय / निश")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("overview_niche_input")
                    )

                    if (autopilotState.running) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = autopilotState.currentStepLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = NeonCyan
                            )
                            LinearProgressIndicator(
                                progress = { (autopilotState.currentStepNumber / 14f).coerceIn(0.05f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                color = NeonCyan
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onRunCycle(focusNiche) },
                            enabled = snapshot.settings.autopilotEnabled && !autopilotState.running,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("run_autopilot_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = ObsidianBlack)
                        ) {
                            Icon(Icons.Filled.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(tr("Run Cycle", "साइकल चलाएँ"), fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onStopCycle,
                            modifier = Modifier.height(48.dp).testTag("stop_autopilot_button")
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = null, tint = StatusCrimson, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(tr("Pause All", "सब रोकें"), color = StatusCrimson)
                        }
                    }

                    autopilotState.lastRunSummary?.let { summary ->
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = StatusEmerald
                        )
                    }
                    autopilotState.lastError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodyMedium,
                            color = StatusCrimson
                        )
                    }
                }
            }
        }

        // KPI Grid
        item {
            Column(
                modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(tr("CONNECTED ACCOUNTS", "जुड़े अकाउंट्स"), "$connectedCount / 3", NeonCyan, Modifier.weight(1f))
                    MetricTile(tr("VIDEOS PUBLISHED", "पब्लिश हुए वीडियो"), "$publishedCount", StatusEmerald, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(tr("SYNCED VIEWS", "सिंक हुए व्यूज़"), "$totalViews", CyberBlue, Modifier.weight(1f))
                    MetricTile(tr("COMMENTS PENDING", "बाकी कमेंट्स"), "$pendingReplies", ElectricPurple, Modifier.weight(1f))
                }
            }
        }

        // Platform Connection Status Summary
        item {
            NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(tr("Platform Channels", "प्लेटफ़ॉर्म चैनल्स"), style = MaterialTheme.typography.titleLarge)
                    OutlinedButton(
                        onClick = { onNavigate("accounts") },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("overview_manage_oauth_button")
                    ) {
                        Text(tr("Manage OAuth", "OAuth जोड़ें"))
                    }
                }
                SocialPlatform.entries.forEach { platform ->
                    val acct = snapshot.accounts.firstOrNull { it.platform == platform.name }
                    val status = acct?.status ?: "DISCONNECTED"
                    val displayStatus = if (status == "CONNECTED") tr("CONNECTED", "जुड़ा हुआ") else tr("DISCONNECTED", "जुड़ा नहीं")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianBlack.copy(alpha = 0.45f))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(platform.label, style = MaterialTheme.typography.titleMedium, color = platformColor(platform.name))
                            Text(
                                text = acct?.accountHandle ?: tr("OAuth not connected", "OAuth जुड़ा नहीं है"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(text = displayStatus, color = statusColor(status))
                    }
                }
            }
        }

        // Warnings & AI Generated Queue Snapshot
        item {
            NeonCard(
                modifier = Modifier.widthIn(max = 840.dp),
                accentColor = if (blockedPolicies > 0) StatusAmber else GlassBorder
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = if (blockedPolicies > 0) Icons.Filled.Warning else Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = if (blockedPolicies > 0) StatusAmber else NeonCyan
                    )
                    Text(tr("Live Pipeline & Policy Alerts", "लाइव पाइपलाइन और पॉलिसी अलर्ट"), style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    text = tr(
                        "Projects: ${snapshot.projects.size} • Publishing Queue: ${snapshot.publishingQueue.size} • Policy Blocks: $blockedPolicies • AI Memories: ${snapshot.memories.size}",
                        "प्रोजेक्ट्स: ${snapshot.projects.size} • पब्लिशिंग कतार: ${snapshot.publishingQueue.size} • पॉलिसी ब्लॉक: $blockedPolicies • AI मेमोरी: ${snapshot.memories.size}"
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onNavigate("video_generator") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("overview_video_studio_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(tr("Video Studio", "वीडियो स्टूडियो"))
                    }
                    OutlinedButton(
                        onClick = { onNavigate("logs") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("overview_logs_button")
                    ) {
                        Text(tr("Activity Logs (${snapshot.logs.size})", "लॉग्स (${snapshot.logs.size})"))
                    }
                }
                OutlinedButton(
                    onClick = { onNavigate("monetization") },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_monetization_dashboard_button")
                ) {
                    Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(tr("Monetization Dashboard & Earnings", "मोनेटाइजेशन डैशबोर्ड और कमाई"))
                }
            }
        }
    }
}

@Composable
fun ConnectedAccountsScreen(
    snapshot: ShivamDashboardSnapshot,
    onLaunchOAuth: (SocialPlatform) -> String?,
    onVerifyDirectToken: (SocialPlatform, String, String) -> Unit,
    onDisconnect: (SocialPlatform) -> Unit
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth()) {
                SectionHeader(
                    title = tr("Connected Accounts", "जुड़े अकाउंट्स"),
                    subtitle = tr(
                        "Official OAuth 2.0 & API verification for YouTube, Instagram Professional, and Facebook Pages.",
                        "YouTube, Instagram Professional और Facebook पेज के लिए आधिकारिक OAuth 2.0 और टोकन वेरिफिकेशन।"
                    )
                )
            }
        }

        SocialPlatform.entries.forEach { platform ->
            item(key = platform.name) {
                val acct = snapshot.accounts.firstOrNull { it.platform == platform.name }
                val connected = acct?.status == "CONNECTED"
                var accessTokenInput by remember { mutableStateOf("") }
                var accountIdInput by remember { mutableStateOf("") }

                NeonCard(
                    modifier = Modifier.widthIn(max = 840.dp),
                    accentColor = if (connected) StatusEmerald else platformColor(platform.name).copy(alpha = 0.5f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = platform.label,
                                style = MaterialTheme.typography.titleLarge,
                                color = platformColor(platform.name)
                            )
                            Text(
                                text = acct?.displayName ?: tr("Not connected yet", "अभी जुड़ा नहीं है"),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        StatusPill(
                            text = if (connected) tr("CONNECTED", "जुड़ा हुआ") else tr("DISCONNECTED", "जुड़ा नहीं"),
                            color = statusColor(acct?.status ?: "DISCONNECTED")
                        )
                    }

                    if (acct != null && connected) {
                        Text(
                            text = tr(
                                "Handle: ${acct.accountHandle} • Followers: ${acct.followerCount} • Videos: ${acct.videoCount}",
                                "हैंडल: ${acct.accountHandle} • फॉलोअर्स: ${acct.followerCount} • वीडियो: ${acct.videoCount}"
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonCyan
                        )
                        acct.permissionsSummary?.let {
                            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        Text(
                            text = when (platform) {
                                SocialPlatform.YOUTUBE -> tr(
                                    "Requires YouTube Data API v3 + Analytics OAuth token. Personal/Channel authorization is verified live via Google APIs.",
                                    "YouTube Data API v3 + Analytics OAuth टोकन की ज़रूरत होती है। Google API के ज़रिए लाइव वेरिफिकेशन होता है।"
                                )
                                SocialPlatform.INSTAGRAM -> tr(
                                    "Requires Instagram Professional (Business/Creator) account linked to a Meta Page. Personal accounts cannot publish via API.",
                                    "Meta पेज से जुड़ा Instagram Professional (Business/Creator) अकाउंट ज़रूरी है।"
                                )
                                SocialPlatform.FACEBOOK -> tr(
                                    "Requires Facebook Page ID and Page Access Token with pages_manage_posts & pages_read_engagement permissions.",
                                    "Facebook Page ID और pages_manage_posts अनुमति वाला Page Access Token ज़रूरी है।"
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedTextField(
                        value = accessTokenInput,
                        onValueChange = { accessTokenInput = it },
                        label = { Text(tr("${platform.label} OAuth Access Token", "${platform.label} OAuth एक्सेस टोकन")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (platform != SocialPlatform.YOUTUBE) {
                        OutlinedTextField(
                            value = accountIdInput,
                            onValueChange = { accountIdInput = it },
                            label = {
                                Text(
                                    if (platform == SocialPlatform.INSTAGRAM)
                                        tr("Instagram Business User ID", "Instagram बिज़नेस यूज़र ID")
                                    else
                                        tr("Facebook Page ID", "Facebook पेज ID")
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onLaunchOAuth(platform)?.let { url ->
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            },
                            modifier = Modifier.weight(1f).height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = platformColor(platform.name))
                        ) {
                            Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(tr("OAuth Consent", "OAuth लॉगिन"))
                        }

                        OutlinedButton(
                            onClick = {
                                onVerifyDirectToken(platform, accessTokenInput, accountIdInput)
                                accessTokenInput = ""
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text(tr("Verify Token", "टोकन जाँचें"))
                        }
                    }

                    if (connected) {
                        OutlinedButton(
                            onClick = { onDisconnect(platform) },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Filled.LinkOff, contentDescription = null, tint = StatusCrimson, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(tr("Disconnect & Revoke Token", "अकाउंट हटाएँ और टोकन रद्द करें"), color = StatusCrimson)
                        }
                    }
                }
            }
        }
    }
}
