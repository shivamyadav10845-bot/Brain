package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.ContentLanguage
import com.example.ui.components.MetricTile
import com.example.ui.components.NeonCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.platformColor
import com.example.ui.components.statusColor
import com.example.ui.i18n.AppUiLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.tr
import com.example.ui.state.EarningGeneratorState
import com.example.ui.state.ShivamDashboardSnapshot
import com.example.ui.theme.CyberBlue
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import java.util.Locale

@Composable
fun AnalyticsScreen(snapshot: ShivamDashboardSnapshot) {
    val totalViews = snapshot.analytics.sumOf { it.views }
    val totalWatchMins = snapshot.analytics.sumOf { it.watchTimeMinutes }
    val totalLikes = snapshot.analytics.sumOf { it.likes }
    val totalShares = snapshot.analytics.sumOf { it.shares }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth()) {
                SectionHeader(
                    title = tr("Analytics", "एनालिटिक्स"),
                    subtitle = tr(
                        "Authorized platform metrics only. Zero fabricated projections.",
                        "केवल अधिकृत प्लेटफ़ॉर्म आंकड़े। कोई नकली अनुमान नहीं।"
                    )
                )
            }
        }

        item {
            Column(
                modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(tr("TOTAL VIEWS", "कुल व्यूज़"), "$totalViews", NeonCyan, Modifier.weight(1f))
                    MetricTile(tr("WATCH TIME (MIN)", "वॉच टाइम (मिनट)"), "$totalWatchMins", ElectricPurple, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(tr("LIKES", "लाइक्स"), "$totalLikes", StatusEmerald, Modifier.weight(1f))
                    MetricTile(tr("SHARES", "शेयर्स"), "$totalShares", CyberBlue, Modifier.weight(1f))
                }
            }
        }

        if (snapshot.analytics.isEmpty()) {
            item {
                NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                    Icon(Icons.Filled.Analytics, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(34.dp))
                    Text(tr("No Platform Analytics Synced Yet", "अभी कोई एनालिटिक्स सिंक नहीं हुआ"), style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = tr(
                            "Connect YouTube, Instagram Professional, or Facebook Page in Connected Accounts to collect live authorized metrics.",
                            "लाइव आंकड़े देखने के लिए 'जुड़े अकाउंट्स' में अपना YouTube, Instagram या Facebook पेज जोड़ें।"
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(snapshot.analytics, key = { it.id }) { snap ->
            NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${snap.platform} • ${snap.periodLabel}", style = MaterialTheme.typography.titleLarge, color = platformColor(snap.platform))
                    StatusPill(text = snap.source, color = NeonCyan)
                }
                Text(
                    text = tr(
                        "Views: ${snap.views} • Retention: ${snap.retentionPercent}% • Completion: ${snap.completionRatePercent}% • Avg Duration: ${snap.avgViewDurationSec}s",
                        "व्यूज़: ${snap.views} • रिटेंशन: ${snap.retentionPercent}% • कम्प्लीशन: ${snap.completionRatePercent}% • औसत समय: ${snap.avgViewDurationSec}s"
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = tr(
                        "Likes: ${snap.likes} • Comments: ${snap.commentsCount} • Shares: ${snap.shares} • Saves: ${snap.saves} • Follower Δ: ${snap.followerDelta}",
                        "लाइक्स: ${snap.likes} • कमेंट्स: ${snap.commentsCount} • शेयर्स: ${snap.shares} • सेव्स: ${snap.saves} • नए फॉलोअर्स: ${snap.followerDelta}"
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonetizationDashboardScreen(
    snapshot: ShivamDashboardSnapshot,
    onSyncEarnings: () -> Unit,
    isSyncingEarnings: Boolean = false,
    earningGenState: EarningGeneratorState = EarningGeneratorState(),
    onGenerateBlueprint: (String, String, ContentLanguage) -> Unit = { _, _, _ -> },
    onCreateVideoFromTopic: (String, ContentLanguage) -> Unit = { _, _ -> },
    onSaveOffer: (String, String, String, String, String, Double) -> Unit = { _, _, _, _, _, _ -> },
    onUpdateOffer: (String, String, Double) -> Unit = { _, _, _ -> },
    onDeleteOffer: (String) -> Unit = {},
    onNavigateToContentStudio: () -> Unit = {}
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val appLang = LocalAppLanguage.current
    val defaultContentLang = if (appLang == AppUiLanguage.HI) ContentLanguage.HI else ContentLanguage.HINGLISH

    val totalSyncedUsd = snapshot.monetization.sumOf { it.estimatedRevenueUsd }
    val totalOffersUsd = snapshot.earningStreams.sumOf { it.loggedRevenueUsd }
    val connectedCount = snapshot.accounts.count { it.status == "CONNECTED" }

    var nicheInput by remember { mutableStateOf("AI Tools, Tech & Creator Economy") }
    var selectedGoal by remember { mutableStateOf("High-RPM Video & Affiliate") }
    var showAddOfferForm by remember { mutableStateOf(false) }

    var offerTitle by remember { mutableStateOf("") }
    var offerType by remember { mutableStateOf("AFFILIATE") }
    var offerPlatform by remember { mutableStateOf("YOUTUBE") }
    var offerUrl by remember { mutableStateOf("") }
    var offerCta by remember { mutableStateOf("") }
    var offerRevenueInput by remember { mutableStateOf("") }
    var localCopiedNotice by remember { mutableStateOf<String?>(null) }

    val shareChooserTitle = tr("Send Brand Pitch via...", "ब्रांड पिच भेजें...")
    val copiedNoticeText = tr("Copied CTA & link to clipboard!", "CTA और लिंक कॉपी हो गया!")

    fun openExternalPortal(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    fun sharePitchText(title: String, pitchBody: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, pitchBody)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, shareChooserTitle))
        }
    }

    val goalOptions = listOf(
        "High-RPM Video & Affiliate" to tr("High-RPM + Affiliate", "हाई-RPM + एफिलिएट"),
        "Brand Sponsorship Deal" to tr("Brand Sponsorship", "ब्रांड स्पॉन्सरशिप"),
        "Digital Product / Course" to tr("Digital Product", "डिजिटल प्रोडक्ट / कोर्स"),
        "Freelance Creator Service" to tr("Creator Service", "क्रिएटर सर्विस")
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth()) {
                SectionHeader(
                    title = tr("Monetization & Earning System", "मोनेटाइजेशन और कमाई सिस्टम"),
                    subtitle = tr(
                        "Earn via AdSense, Affiliate CTAs, Brand Sponsorship Pitches & Digital Products — plus live YouTube sync and official payout portals.",
                        "AdSense, एफिलिएट लिंक, ब्रांड स्पॉन्सरशिप पिच और डिजिटल प्रोडक्ट से कमाई करें — साथ में लाइव YouTube सिंक और बैंक पेआउट पोर्टल।"
                    )
                )
            }
        }

        // 1. Earnings Overview & Live Sync
        item {
            NeonCard(
                modifier = Modifier.widthIn(max = 840.dp),
                accentColor = StatusEmerald.copy(alpha = 0.65f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = StatusEmerald)
                        Text(tr("Authorized Earnings Summary", "कमाई का सारांश"), style = MaterialTheme.typography.titleLarge)
                    }
                    StatusPill(
                        text = tr("$connectedCount / 3 LINKED", "$connectedCount / 3 जुड़े"),
                        color = if (connectedCount > 0) StatusEmerald else StatusAmber
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        label = tr("ADSENSE / API (USD)", "AdSense / API (USD)"),
                        value = "$${String.format(Locale.US, "%.2f", totalSyncedUsd)}",
                        accent = StatusEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = tr("DEALS & AFFILIATES", "डील्स व एफिलिएट"),
                        value = "$${String.format(Locale.US, "%.2f", totalOffersUsd)}",
                        accent = NeonCyan,
                        modifier = Modifier.weight(1f)
                    )
                }

                val payoutThresholdUsd = 100.0
                val payoutProgress = (totalSyncedUsd / payoutThresholdUsd).toFloat().coerceIn(0f, 1f)
                val formattedSynced = String.format(Locale.US, "%.2f", totalSyncedUsd)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr("Bank Withdrawal Threshold ($100)", "बैंक विथड्रॉल सीमा ($100)"),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = "$$formattedSynced / $100.00",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (totalSyncedUsd >= payoutThresholdUsd) StatusEmerald else StatusAmber
                        )
                    }
                    LinearProgressIndicator(
                        progress = { payoutProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .testTag("payout_threshold_progress"),
                        color = if (totalSyncedUsd >= payoutThresholdUsd) StatusEmerald else NeonCyan
                    )
                    Text(
                        text = if (totalSyncedUsd >= payoutThresholdUsd) {
                            tr(
                                "Minimum $100 threshold reached — eligible for AdSense / Meta payout cycle.",
                                "$100 की न्यूनतम सीमा पूरी हो गई है — अब बैंक पेआउट पोर्टल से विथड्रॉल कर सकते हैं।"
                            )
                        } else {
                            tr(
                                "YouTube AdSense & Meta transfer payouts once verified balance reaches $100.00.",
                                "AdSense और Meta में $100.00 पूरे होते ही बैंक खाते में पेआउट ट्रांसफर होता है।"
                            )
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Button(
                    onClick = onSyncEarnings,
                    enabled = !isSyncingEarnings,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sync_earnings_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = ObsidianBlack)
                ) {
                    if (isSyncingEarnings) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = ObsidianBlack
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(tr("Syncing YT, IG & FB Revenue...", "YT, IG और FB कमाई सिंक हो रही है..."))
                    } else {
                        Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(tr("Sync Ads & Revenue (YT + IG + FB)", "तीनों प्लेटफॉर्म के एड्स व कमाई सिंक करें"))
                    }
                }
            }
        }

        // 2. AI Income & Sponsor Pitch Generator (Works immediately even before 1K subs)
        item {
            NeonCard(
                modifier = Modifier.widthIn(max = 840.dp),
                accentColor = ElectricPurple.copy(alpha = 0.65f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = ElectricPurple)
                        Text(tr("AI Earning Engine", "AI कमाई इंजन"), style = MaterialTheme.typography.titleLarge)
                    }
                    StatusPill(text = tr("GEMINI AI", "GEMINI AI"), color = ElectricPurple)
                }
                Text(
                    text = tr(
                        "Generate a high-RPM video topic, compliant affiliate CTA, and ready-to-send brand sponsorship pitch tailored to your niche.",
                        "अपने चैनल के अनुसार हाई-कमाई वाला वीडियो टॉपिक, एफिलिएट CTA और ब्रांड स्पॉन्सरशिप पिच तुरंत तैयार करें।"
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = nicheInput,
                    onValueChange = { nicheInput = it },
                    label = { Text(tr("Your Channel Niche / Product Category", "आपका चैनल विषय / प्रोडक्ट श्रेणी")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ai_earning_niche_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    goalOptions.forEach { (rawGoal, displayLabel) ->
                        FilterChip(
                            selected = selectedGoal == rawGoal,
                            onClick = { selectedGoal = rawGoal },
                            label = { Text(displayLabel) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricPurple,
                                selectedLabelColor = ObsidianBlack
                            )
                        )
                    }
                }

                Button(
                    onClick = { onGenerateBlueprint(nicheInput, selectedGoal, defaultContentLang) },
                    enabled = !earningGenState.busy && nicheInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("generate_earning_plan_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple)
                ) {
                    if (earningGenState.busy) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(tr("Generate Earning Plan & Pitch", "कमाई प्लान और पिच बनाएँ"))
                    }
                }

                earningGenState.errorMessage?.let { err ->
                    Text(text = err, color = StatusCrimson, style = MaterialTheme.typography.bodyMedium)
                }

                earningGenState.blueprint?.let { bp ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(bp.title, style = MaterialTheme.typography.titleMedium, color = NeonCyan)
                        Text(
                            text = "${tr("High-RPM Video Topic", "कमाई वाला वीडियो टॉपिक")}: ${bp.videoTopic}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "${tr("Affiliate / Offer CTA", "एफिलिएट / ऑफर CTA")}: ${bp.affiliateOrOfferCta}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = StatusEmerald
                        )
                        Text(
                            text = "${tr("Brand Sponsor Pitch", "ब्रांड स्पॉन्सर पिच")}: ${bp.sponsorPitchMessage}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = bp.monetizationTips,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    onCreateVideoFromTopic(bp.videoTopic, defaultContentLang)
                                    onNavigateToContentStudio()
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("create_video_from_earning_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = ObsidianBlack)
                            ) {
                                Icon(Icons.Filled.MovieCreation, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text(tr("Make Video", "वीडियो बनाएँ"))
                            }
                            OutlinedButton(
                                onClick = { sharePitchText(bp.title, bp.sponsorPitchMessage) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("share_sponsor_pitch_button")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text(tr("Send Pitch", "पिच भेजें"))
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                onSaveOffer(
                                    bp.title,
                                    bp.streamType,
                                    "YOUTUBE",
                                    "",
                                    bp.affiliateOrOfferCta,
                                    0.0
                                )
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_blueprint_offer_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(tr("Save CTA to My Earning Offers", "मेरे कमाई ऑफर्स में सेव करें"))
                        }
                    }
                }
            }
        }

        // 3. Affiliate Links, Sponsorship Deals & Digital Product Manager
        item {
            NeonCard(
                modifier = Modifier.widthIn(max = 840.dp),
                accentColor = NeonCyan.copy(alpha = 0.5f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr("My Affiliate Links & Brand Deals", "मेरे एफिलिएट लिंक व ब्रांड डील्स"),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { showAddOfferForm = !showAddOfferForm },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("toggle_add_offer_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(if (showAddOfferForm) tr("Close", "बंद करें") else tr("Add Offer", "नया जोड़ें"))
                    }
                }

                if (!localCopiedNotice.isNullOrBlank()) {
                    Text(
                        text = localCopiedNotice!!,
                        style = MaterialTheme.typography.labelMedium,
                        color = StatusEmerald
                    )
                }

                AnimatedVisibility(visible = showAddOfferForm) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = offerTitle,
                            onValueChange = { offerTitle = it },
                            label = { Text(tr("Offer / Brand / Product Name", "ऑफर / ब्रांड / प्रोडक्ट का नाम")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("offer_title_input")
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "AFFILIATE" to tr("Affiliate", "एफिलिएट"),
                                "SPONSORSHIP" to tr("Sponsor", "स्पॉन्सर"),
                                "DIGITAL_PRODUCT" to tr("Product", "प्रोडक्ट"),
                                "SERVICE" to tr("Service", "सर्विस")
                            ).forEach { (typeKey, label) ->
                                FilterChip(
                                    selected = offerType == typeKey,
                                    onClick = { offerType = typeKey },
                                    label = { Text(label) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("YOUTUBE", "INSTAGRAM", "FACEBOOK", "ALL").forEach { plat ->
                                FilterChip(
                                    selected = offerPlatform == plat,
                                    onClick = { offerPlatform = plat },
                                    label = { Text(plat) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        OutlinedTextField(
                            value = offerUrl,
                            onValueChange = { offerUrl = it },
                            label = { Text(tr("Affiliate / Store / Payment Link (Optional)", "एफिलिएट / स्टोर / पेमेंट लिंक (वैकल्पिक)")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = offerCta,
                            onValueChange = { offerCta = it },
                            label = { Text(tr("Video Description / Pinned Comment CTA", "वीडियो डिस्क्रिप्शन या पिन कमेंट टेक्स्ट")) },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth().testTag("offer_cta_input")
                        )
                        OutlinedTextField(
                            value = offerRevenueInput,
                            onValueChange = { offerRevenueInput = it },
                            label = { Text(tr("Earned Amount So Far (USD, optional)", "अब तक की कमाई (USD, वैकल्पिक)")) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val parsed = offerRevenueInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                onSaveOffer(offerTitle, offerType, offerPlatform, offerUrl, offerCta, parsed)
                                offerTitle = ""
                                offerUrl = ""
                                offerCta = ""
                                offerRevenueInput = ""
                                showAddOfferForm = false
                            },
                            enabled = offerTitle.isNotBlank() && offerCta.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_new_offer_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = ObsidianBlack)
                        ) {
                            Text(tr("Save Earning Stream", "कमाई स्रोत सेव करें"))
                        }
                    }
                }

                if (snapshot.earningStreams.isEmpty()) {
                    Text(
                        text = tr(
                            "No affiliate links or sponsor deals added yet. Tap 'Add Offer' or generate one with AI above to attach earning CTAs to your videos.",
                            "अभी कोई एफिलिएट लिंक या स्पॉन्सर डील नहीं जोड़ी गई है। 'नया जोड़ें' दबाएँ या ऊपर AI से बनाएँ।"
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(snapshot.earningStreams, key = { it.id }) { stream ->
            NeonCard(
                modifier = Modifier.widthIn(max = 840.dp),
                accentColor = if (stream.loggedRevenueUsd > 0.0) StatusEmerald.copy(alpha = 0.6f) else NeonCyan.copy(alpha = 0.35f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stream.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${stream.streamType} • ${stream.platform}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan
                        )
                    }
                    StatusPill(
                        text = "$${String.format(Locale.US, "%.2f", stream.loggedRevenueUsd)}",
                        color = if (stream.loggedRevenueUsd > 0.0) StatusEmerald else StatusAmber
                    )
                }

                Text(stream.ctaText, style = MaterialTheme.typography.bodyMedium)
                if (!stream.actionUrl.isNullOrBlank()) {
                    Text(
                        text = stream.actionUrl,
                        style = MaterialTheme.typography.labelMedium,
                        color = CyberBlue
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            val combined = listOfNotNull(stream.ctaText, stream.actionUrl).joinToString("\n")
                            clipboard.setText(AnnotatedString(combined))
                            localCopiedNotice = copiedNoticeText
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(tr("Copy CTA", "कॉपी करें"))
                    }
                    OutlinedButton(
                        onClick = {
                            val nextAmount = stream.loggedRevenueUsd + 10.0
                            onUpdateOffer(stream.id, "EARNING", nextAmount)
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text(tr("+$10 Earned", "+$10 जोड़ें"))
                    }
                    IconButton(onClick = { onDeleteOffer(stream.id) }) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = tr("Delete offer", "ऑफर हटाएँ"),
                            tint = StatusCrimson
                        )
                    }
                }
            }
        }

        // 4. Ads Manager & Official Bank Payout Portals (Honest API boundary)
        item {
            NeonCard(
                modifier = Modifier.widthIn(max = 840.dp),
                accentColor = CyberBlue.copy(alpha = 0.5f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.AccountBalance, contentDescription = null, tint = CyberBlue)
                    Text(
                        text = tr("Ads Manager & Bank Payout Withdrawals", "एड्स चलाएँ और बैंक विथड्रॉल (Payout)"),
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                Text(
                    text = tr(
                        "Run paid or creator monetization ads on YouTube, Instagram, and Facebook via official ad managers. For banking & KYC security, Google AdSense and Meta only process bank/UPI withdrawals on their verified portals below:",
                        "YouTube, Instagram और Facebook पर एड्स चलाने और कमाई को अपने बैंक खाते में निकालने (विथड्रॉल) के लिए नीचे दिए गए आधिकारिक पोर्टल खोलें। बैंकिंग और KYC सुरक्षा के कारण कोई भी थर्ड-पार्टी ऐप सीधे बैंक ट्रांसफर नहीं कर सकता:"
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { openExternalPortal("https://www.google.com/adsense") },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_adsense_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusEmerald, contentColor = ObsidianBlack)
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(tr("Withdraw to Bank via Google AdSense", "Google AdSense से बैंक में पैसे निकालें"))
                }
                Button(
                    onClick = { openExternalPortal("https://adsmanager.facebook.com") },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_meta_ads_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = CyberBlue, contentColor = ObsidianBlack)
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(tr("Run Ads on Instagram & Facebook (Meta Ads)", "Instagram और Facebook पर एड्स चलाएँ (Meta Ads)"))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { openExternalPortal("https://ads.google.com") },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("open_google_ads_button")
                    ) {
                        Text(tr("YouTube / Google Ads", "YouTube / Google एड्स"))
                    }
                    OutlinedButton(
                        onClick = { openExternalPortal("https://studio.youtube.com") },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("open_yt_earn_button")
                    ) {
                        Text(tr("YouTube Earn", "YouTube कमाई"))
                    }
                }
                OutlinedButton(
                    onClick = { openExternalPortal("https://business.facebook.com/payouts") },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_meta_payouts_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(tr("Meta Bank Payouts (IG + FB Withdraw)", "Meta बैंक पेआउट (IG + FB विथड्रॉल)"))
                }
            }
        }

        // 5. Per-platform Earnings & Threshold Status
        items(snapshot.monetization, key = { it.id }) { item ->
            val followerRatio = if (item.requiredFollowers > 0) {
                (item.subscribersOrFollowers.toFloat() / item.requiredFollowers.toFloat()).coerceIn(0f, 1f)
            } else 0f

            NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = platformColor(item.platform))
                        Text(item.platform, style = MaterialTheme.typography.titleLarge, color = platformColor(item.platform))
                    }
                    StatusPill(
                        text = "$${String.format(Locale.US, "%.2f", item.estimatedRevenueUsd)} USD",
                        color = if (item.estimatedRevenueUsd > 0.0) StatusEmerald else NeonCyan
                    )
                }
                Text(item.statusLabel, style = MaterialTheme.typography.titleMedium, color = NeonCyan)
                Text(
                    text = "${item.revenuePeriodLabel}: ${item.revenueSourceNote}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = tr(
                        "Followers / Subscribers: ${item.subscribersOrFollowers} / ${item.requiredFollowers}",
                        "फ़ॉलोअर्स / सब्सक्राइबर्स: ${item.subscribersOrFollowers} / ${item.requiredFollowers}"
                    ),
                    style = MaterialTheme.typography.labelMedium
                )
                LinearProgressIndicator(
                    progress = { followerRatio },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                    color = platformColor(item.platform)
                )

                Text(
                    text = tr(
                        "Watch Hours / Views: ${item.watchHoursOrViews} / ${item.requiredWatchHoursOrViews}",
                        "वॉच घंटे / व्यूज़: ${item.watchHoursOrViews} / ${item.requiredWatchHoursOrViews}"
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (item.missingRequirements.isNotEmpty()) {
                    Text(tr("Missing Requirements:", "बची हुई शर्तें:"), style = MaterialTheme.typography.labelLarge, color = StatusAmber)
                    item.missingRequirements.forEach { req ->
                        Text("• $req", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (item.nextSteps.isNotEmpty()) {
                    Text(tr("Recommended Next Steps:", "अगले कदम:"), style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                    item.nextSteps.forEach { step ->
                        Text("• $step", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun PolicyGuardianScreen(snapshot: ShivamDashboardSnapshot) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth()) {
                SectionHeader(
                    title = tr("Policy Guardian", "पॉलिसी गार्डियन"),
                    subtitle = tr(
                        "Evaluates scripts, visuals, licensing, hashtags & synthetic-content disclosures. Automated checks do not guarantee platform approval.",
                        "स्क्रिप्ट, विज़ुअल, लाइसेंस, हैशटैग और AI डिस्क्लोज़र की जांच करता है। स्वचालित जांच प्लेटफ़ॉर्म मंज़ूरी की गारंटी नहीं देती।"
                    )
                )
            }
        }

        item {
            NeonCard(modifier = Modifier.widthIn(max = 840.dp), accentColor = ElectricPurple.copy(alpha = 0.5f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Gavel, contentDescription = null, tint = ElectricPurple)
                    Text(tr("Official Compliance References", "आधिकारिक नीति दिशानिर्देश"), style = MaterialTheme.typography.titleLarge)
                }
                Text("• YouTube: support.google.com/youtube (Synthetic Media & Advertiser-Friendly Guidelines)", style = MaterialTheme.typography.bodyMedium)
                Text("• Instagram: help.instagram.com (Recommendation & Originality Standards)", style = MaterialTheme.typography.bodyMedium)
                Text("• Facebook: facebook.com/business/help (Partner & Content Monetization Policies)", style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (snapshot.policyChecks.isEmpty()) {
            item {
                NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                    Text(tr("No policy audits recorded yet", "अभी कोई पॉलिसी जांच दर्ज नहीं है"), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = tr(
                            "Policy Guardian automatically inspects every video rendered in Video Generator or Autopilot.",
                            "वीडियो जनरेटर या ऑटोपायलट में बनने वाले हर वीडियो की पॉलिसी जांच अपने-आप होती है।"
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(snapshot.policyChecks, key = { it.id }) { chk ->
            NeonCard(
                modifier = Modifier.widthIn(max = 840.dp),
                accentColor = if (chk.passed) StatusEmerald else StatusCrimson
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${chk.platform} • ${tr("Project", "प्रोजेक्ट")} ${chk.projectId.takeLast(8)}", style = MaterialTheme.typography.titleMedium)
                    StatusPill(text = chk.overallVerdict, color = statusColor(chk.overallVerdict))
                }
                Text(
                    text = "Checked: ${chk.checkedDateIso} • Script=${chk.scriptCheckPassed} • Media=${chk.mediaLicensingCheckPassed} • Tags=${chk.captionHashtagCheckPassed} • AI Disclosure=${chk.syntheticDisclosurePassed}",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan
                )
                chk.violations.forEach { v ->
                    Text("${tr("BLOCKED", "ब्लॉक")}: $v", style = MaterialTheme.typography.bodyMedium, color = StatusCrimson)
                }
                chk.warnings.forEach { w ->
                    Text("${tr("WARNING", "चेतावनी")}: $w", style = MaterialTheme.typography.bodyMedium, color = StatusAmber)
                }
            }
        }
    }
}
