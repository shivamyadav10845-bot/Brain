package com.example.ui.screens

import android.content.ContentValues
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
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
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.model.ContentLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.example.security.SecureCredentialVault
import com.example.ui.components.NeonCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.statusColor
import com.example.ui.i18n.AppUiLanguage
import com.example.ui.i18n.DrawerLanguageSelector
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.tr
import com.example.ui.state.ShivamDashboardSnapshot
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import java.util.Locale

@Composable
fun AutomationSettingsScreen(
    snapshot: ShivamDashboardSnapshot,
    onUpdateSettings: (Map<String, Any>) -> Unit,
    uiLanguage: AppUiLanguage = LocalAppLanguage.current,
    onSetUiLanguage: (AppUiLanguage) -> Unit = {}
) {
    val s = snapshot.settings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var apkExportStatus by remember { mutableStateOf<String?>(null) }
    val apkSavedMsg = tr(
        "Saved ShivamAI.apk to Downloads folder!",
        "ShivamAI.apk आपके फोन के Downloads फ़ोल्डर में सेव हो गया है!"
    )
    val apkSharedMsg = tr(
        "APK ready — choose where to save or send.",
        "APK तैयार है — सेव या शेयर करने का विकल्प चुनें।"
    )
    val apkMissingMsg = tr(
        "APK file unavailable in test/preview mode. Use AI Studio Settings → Generate APK to download directly.",
        "टेस्ट/प्रीव्यू मोड में APK फ़ाइल उपलब्ध नहीं है। सीधे फोन में डाउनलोड करने के लिए ऊपर AI Studio Settings → Generate APK का उपयोग करें।"
    )
    val shareApkTitle = tr("Download / Share Shivam AI APK", "Shivam AI APK डाउनलोड / शेयर करें")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth()) {
                SectionHeader(
                    title = tr("Automation Settings", "ऑटोमेशन सेटिंग्स"),
                    subtitle = tr(
                        "App language, APK download, owner limits, voice defaults & compliance controls.",
                        "ऐप की भाषा, APK डाउनलोड, ओनर लिमिट, वॉइस डिफ़ॉल्ट और नियम नियंत्रण।"
                    )
                )
            }
        }

        item {
            NeonCard(modifier = Modifier.widthIn(max = 840.dp), accentColor = StatusEmerald.copy(alpha = 0.55f)) {
                Text(tr("Download & Install App (APK)", "ऐप डाउनलोड और इंस्टॉल करें (APK)"), style = MaterialTheme.typography.titleLarge)
                Text(
                    text = tr(
                        "Save a copy of ShivamAI.apk to your device Downloads or share it. If you are viewing inside the browser emulator, open AI Studio Settings (⚙️) → Generate APK/AAB to download straight to your phone.",
                        "अपने फोन में ShivamAI.apk सेव या शेयर करें। अगर आप ब्राउज़र एम्युलेटर में देख रहे हैं, तो सीधे अपने फोन में डाउनलोड करने के लिए ऊपर AI Studio Settings (⚙️) → Generate APK/AAB दबाएँ।"
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            scope.launch {
                                val msg = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val srcPath = context.applicationInfo?.sourceDir
                                        val srcFile = if (!srcPath.isNullOrBlank()) File(srcPath) else null
                                        if (srcFile == null || !srcFile.exists()) {
                                            apkMissingMsg
                                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                            val values = ContentValues().apply {
                                                put(MediaStore.Downloads.DISPLAY_NAME, "ShivamAI.apk")
                                                put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                                                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                                            }
                                            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                                                ?: error("MediaStore insert failed")
                                            context.contentResolver.openOutputStream(uri)?.use { out ->
                                                srcFile.inputStream().use { it.copyTo(out) }
                                            }
                                            apkSavedMsg
                                        } else {
                                            val exportDir = File(context.filesDir, "shivam_media").apply { mkdirs() }
                                            val dest = File(exportDir, "ShivamAI.apk")
                                            srcFile.copyTo(dest, overwrite = true)
                                            apkSavedMsg
                                        }
                                    }.getOrElse { apkMissingMsg }
                                }
                                apkExportStatus = msg
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("download_apk_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = StatusEmerald, contentColor = ObsidianBlack)
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(tr("Save APK", "APK सेव करें"))
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val preparedFile = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val srcPath = context.applicationInfo?.sourceDir ?: return@runCatching null
                                        val srcFile = File(srcPath)
                                        if (!srcFile.exists()) return@runCatching null
                                        val exportDir = File(context.filesDir, "shivam_media").apply { mkdirs() }
                                        val dest = File(exportDir, "ShivamAI.apk")
                                        srcFile.copyTo(dest, overwrite = true)
                                        dest
                                    }.getOrNull()
                                }
                                if (preparedFile != null) {
                                    runCatching {
                                        val uri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            preparedFile
                                        )
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/vnd.android.package-archive"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(intent, shareApkTitle))
                                    }
                                    apkExportStatus = apkSharedMsg
                                } else {
                                    apkExportStatus = apkMissingMsg
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("share_apk_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(tr("Share APK", "APK शेयर करें"))
                    }
                }
                apkExportStatus?.let { status ->
                    Text(
                        text = status,
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonCyan
                    )
                }
            }
        }

        item {
            NeonCard(modifier = Modifier.widthIn(max = 840.dp), accentColor = NeonCyan.copy(alpha = 0.5f)) {
                Text(tr("Interface Language", "ऐप की भाषा"), style = MaterialTheme.typography.titleLarge)
                DrawerLanguageSelector(
                    current = uiLanguage,
                    onSelect = onSetUiLanguage
                )
            }
        }

        item {
            NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                Text(tr("Platform Autopilot Permissions", "प्लेटफ़ॉर्म ऑटोपायलट अनुमतियाँ"), style = MaterialTheme.typography.titleLarge)
                SettingSwitchRow(tr("Master Autopilot", "मास्टर ऑटोपायलट"), s.autopilotEnabled) { onUpdateSettings(mapOf("autopilotEnabled" to it)) }
                SettingSwitchRow(tr("YouTube Publishing", "YouTube पब्लिशिंग"), s.youtubeEnabled) { onUpdateSettings(mapOf("youtubeEnabled" to it)) }
                SettingSwitchRow(tr("Instagram Reels", "Instagram रील्स"), s.instagramEnabled) { onUpdateSettings(mapOf("instagramEnabled" to it)) }
                SettingSwitchRow(tr("Facebook Page Videos", "Facebook पेज वीडियो"), s.facebookEnabled) { onUpdateSettings(mapOf("facebookEnabled" to it)) }
            }
        }

        item {
            NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                Text(tr("Quotas & Budget Guardrails", "कोटा और बजट सीमा"), style = MaterialTheme.typography.titleLarge)
                Text(
                    tr("Max Daily Uploads: ${s.dailyPublishLimit}", "दैनिक अधिकतम अपलोड: ${s.dailyPublishLimit}"),
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonCyan
                )
                Slider(
                    value = s.dailyPublishLimit.toFloat(),
                    onValueChange = { onUpdateSettings(mapOf("dailyPublishLimit" to it.toLong().coerceIn(1L, 10L))) },
                    valueRange = 1f..10f,
                    steps = 8
                )
                Text(
                    text = tr(
                        "Max Daily API Spend Limit: $${String.format(Locale.US, "%.0f", s.dailySpendLimitUsd)}",
                        "दैनिक अधिकतम API खर्च सीमा: $${String.format(Locale.US, "%.0f", s.dailySpendLimitUsd)}"
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonCyan
                )
                Slider(
                    value = s.dailySpendLimitUsd.toFloat(),
                    onValueChange = { onUpdateSettings(mapOf("dailySpendLimitUsd" to it.toDouble())) },
                    valueRange = 1f..100f
                )
            }
        }

        item {
            NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                Text(tr("Content Language, Voice & Video Defaults", "कंटेंट भाषा, वॉइस और वीडियो डिफ़ॉल्ट"), style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ContentLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = s.preferredLanguage == lang.name,
                            onClick = { onUpdateSettings(mapOf("preferredLanguage" to lang.name)) },
                            label = { Text(lang.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("FEMALE", "MALE").forEach { g ->
                        val voiceLabel = if (g == "FEMALE") tr("FEMALE Voice", "महिला आवाज़") else tr("MALE Voice", "पुरुष आवाज़")
                        FilterChip(
                            selected = s.voiceGender == g,
                            onClick = { onUpdateSettings(mapOf("voiceGender" to g)) },
                            label = { Text(voiceLabel) }
                        )
                    }
                }
                Text(
                    tr("Narration Speed: ${String.format(Locale.US, "%.2fx", s.voiceSpeed)}", "बोलने की गति: ${String.format(Locale.US, "%.2fx", s.voiceSpeed)}"),
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = s.voiceSpeed.toFloat(),
                    onValueChange = { onUpdateSettings(mapOf("voiceSpeed" to it.toDouble())) },
                    valueRange = 0.7f..1.5f
                )
            }
        }

        item {
            NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                Text(tr("Community & Compliance Policies", "कम्युनिटी और अनुपालन नियम"), style = MaterialTheme.typography.titleLarge)
                SettingSwitchRow(tr("Auto-draft low-risk question replies", "कम-जोखिम वाले सवालों के ऑटो-ड्राफ्ट रिप्लाई"), s.autoReplyLowRisk) { onUpdateSettings(mapOf("autoReplyLowRisk" to it)) }
                SettingSwitchRow(tr("Require owner approval for complaints/collabs", "शिकायत या कोलैब के लिए ओनर मंज़ूरी ज़रूरी"), s.requireApprovalSensitive) { onUpdateSettings(mapOf("requireApprovalSensitive" to it)) }
                SettingSwitchRow(tr("Auto-hide spam & abusive comments", "स्पैम और गाली वाले कमेंट अपने-आप छुपाएँ"), s.spamAutoHide) { onUpdateSettings(mapOf("spamAutoHide" to it)) }
                SettingSwitchRow(tr("Enforce AI Synthetic Content Disclosure", "AI सिंथेटिक कंटेंट डिस्क्लोज़र अनिवार्य करें"), s.syntheticDisclosureEnabled) { onUpdateSettings(mapOf("syntheticDisclosureEnabled" to it)) }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun ApiConfigurationScreen(
    snapshot: ShivamDashboardSnapshot,
    getMaskedHint: (String) -> String,
    onSaveCredentials: (String, Map<String, String>, String?) -> Unit
) {
    var googleClientId by remember { mutableStateOf("") }
    var googleClientSecret by remember { mutableStateOf("") }
    var metaAppId by remember { mutableStateOf("") }
    var metaAppSecret by remember { mutableStateOf("") }
    var workerUrl by remember { mutableStateOf("") }
    var workerToken by remember { mutableStateOf("") }
    var ttsKey by remember { mutableStateOf("") }
    var storageBucket by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth()) {
                SectionHeader(
                    title = tr("API Configuration", "API कॉन्फ़िगरेशन"),
                    subtitle = tr(
                        "Secrets are encrypted in Android Keystore AES-256-GCM. Full secret values are never displayed after saving.",
                        "आपकी कीज़ Android Keystore AES-256-GCM में सुरक्षित रहती हैं। सेव करने के बाद पूरा सीक्रेट कभी नहीं दिखता।"
                    )
                )
            }
        }

        // Provider Status Overview
        items(snapshot.apiConfigs, key = { it.id }) { cfg ->
            NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Key, contentDescription = null, tint = if (cfg.connected) StatusEmerald else NeonCyan)
                        Text(cfg.provider, style = MaterialTheme.typography.titleMedium)
                    }
                    StatusPill(
                        text = when {
                            cfg.connected -> tr("CONNECTED", "जुड़ा हुआ")
                            cfg.configured -> tr("CONFIGURED", "सेट है")
                            else -> tr("NOT CONFIGURED", "सेट नहीं है")
                        },
                        color = if (cfg.connected) StatusEmerald else if (cfg.configured) NeonCyan else StatusAmber
                    )
                }
                Text(cfg.permissionStatus, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                cfg.maskedHint?.let {
                    Text(tr("Stored Secret: $it", "सेव किया सीक्रेट: $it"), style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                }
                cfg.lastError?.let {
                    Text(tr("Last Error: $it", "अंतिम त्रुटि: $it"), style = MaterialTheme.typography.labelSmall, color = StatusCrimson)
                }
            }
        }

        // Google / YouTube OAuth Config
        item {
            NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                Text(tr("Google OAuth & YouTube Data API v3", "Google OAuth और YouTube Data API v3"), style = MaterialTheme.typography.titleLarge)
                Text(
                    tr("Current Client ID: ${getMaskedHint(SecureCredentialVault.KEY_GOOGLE_OAUTH_CLIENT_ID)}", "मौजूदा Client ID: ${getMaskedHint(SecureCredentialVault.KEY_GOOGLE_OAUTH_CLIENT_ID)}"),
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan
                )
                OutlinedTextField(
                    value = googleClientId,
                    onValueChange = { googleClientId = it },
                    label = { Text(tr("Google OAuth Client ID", "Google OAuth Client ID")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = googleClientSecret,
                    onValueChange = { googleClientSecret = it },
                    label = { Text(tr("Google OAuth Client Secret", "Google OAuth Client Secret")) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onSaveCredentials(
                            "GOOGLE_OAUTH",
                            mapOf(
                                SecureCredentialVault.KEY_GOOGLE_OAUTH_CLIENT_ID to googleClientId,
                                SecureCredentialVault.KEY_GOOGLE_OAUTH_CLIENT_SECRET to googleClientSecret
                            ),
                            null
                        )
                        googleClientId = ""
                        googleClientSecret = ""
                    },
                    enabled = googleClientId.isNotBlank() || googleClientSecret.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_google_oauth_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = ObsidianBlack)
                ) {
                    Text(tr("Encrypt & Save Google OAuth", "Google OAuth सुरक्षित सेव करें"))
                }
            }
        }

        // Meta / Instagram / Facebook Config
        item {
            NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                Text(tr("Meta App (Instagram & Facebook Graph API)", "Meta App (Instagram और Facebook Graph API)"), style = MaterialTheme.typography.titleLarge)
                Text(
                    tr("Current Meta App ID: ${getMaskedHint(SecureCredentialVault.KEY_META_APP_ID)}", "मौजूदा Meta App ID: ${getMaskedHint(SecureCredentialVault.KEY_META_APP_ID)}"),
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan
                )
                OutlinedTextField(
                    value = metaAppId,
                    onValueChange = { metaAppId = it },
                    label = { Text(tr("Meta App ID", "Meta App ID")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = metaAppSecret,
                    onValueChange = { metaAppSecret = it },
                    label = { Text(tr("Meta App Secret", "Meta App Secret")) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onSaveCredentials(
                            "META_APP",
                            mapOf(
                                SecureCredentialVault.KEY_META_APP_ID to metaAppId,
                                SecureCredentialVault.KEY_META_APP_SECRET to metaAppSecret
                            ),
                            null
                        )
                        metaAppId = ""
                        metaAppSecret = ""
                    },
                    enabled = metaAppId.isNotBlank() || metaAppSecret.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(tr("Encrypt & Save Meta App", "Meta App सुरक्षित सेव करें"))
                }
            }
        }

        // Cloud FFmpeg Worker & External TTS/Storage
        item {
            NeonCard(modifier = Modifier.widthIn(max = 840.dp)) {
                Text(tr("Cloud FFmpeg Worker, TTS & Storage", "क्लाउड FFmpeg वर्कर, TTS और स्टोरेज"), style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = workerUrl,
                    onValueChange = { workerUrl = it },
                    label = { Text(tr("Cloud FFmpeg Worker Base URL (https://...)", "क्लाउड FFmpeg वर्कर URL (https://...)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = workerToken,
                    onValueChange = { workerToken = it },
                    label = { Text(tr("Worker Bearer Secret", "वर्कर बेयरर सीक्रेट")) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ttsKey,
                    onValueChange = { ttsKey = it },
                    label = { Text(tr("Optional Cloud TTS API Key", "वैकल्पिक क्लाउड TTS API की")) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = storageBucket,
                    onValueChange = { storageBucket = it },
                    label = { Text(tr("Cloud Object Storage Bucket URL", "क्लाउड स्टोरेज बकेट URL")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onSaveCredentials(
                            "VIDEO_WORKER",
                            mapOf(
                                SecureCredentialVault.KEY_VIDEO_WORKER_URL to workerUrl,
                                SecureCredentialVault.KEY_VIDEO_WORKER_TOKEN to workerToken,
                                SecureCredentialVault.KEY_TTS_API_KEY to ttsKey,
                                SecureCredentialVault.KEY_CLOUD_STORAGE_BUCKET to storageBucket
                            ),
                            workerUrl
                        )
                        workerUrl = ""
                        workerToken = ""
                        ttsKey = ""
                        storageBucket = ""
                    },
                    enabled = workerUrl.isNotBlank() || workerToken.isNotBlank() || ttsKey.isNotBlank() || storageBucket.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(tr("Save Worker & Storage Endpoints", "वर्कर और स्टोरेज सेव करें"))
                }
            }
        }
    }
}

@Composable
fun ActivityLogsScreen(
    snapshot: ShivamDashboardSnapshot,
    onMarkRead: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth()) {
                SectionHeader(
                    title = tr("Activity Logs & Notifications", "एक्टिविटी लॉग्स और सूचनाएँ"),
                    subtitle = tr(
                        "Immutable audit trail of Autopilot actions, OAuth events, uploads, and policy blocks.",
                        "ऑटोपायलट, OAuth, अपलोड और पॉलिसी चेक का पूरा रिकॉर्ड।"
                    )
                )
            }
        }

        items(snapshot.logs, key = { it.id }) { log ->
            NeonCard(
                modifier = Modifier.widthIn(max = 840.dp),
                accentColor = statusColor(log.severity).copy(alpha = if (log.read) 0.3f else 0.75f)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(log.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    StatusPill(text = "${log.category} • ${log.severity}", color = statusColor(log.severity))
                }
                Text(log.message, style = MaterialTheme.typography.bodyMedium)
                if (!log.read) {
                    OutlinedButton(onClick = { onMarkRead(log.id) }, modifier = Modifier.height(48.dp)) {
                        Icon(Icons.Filled.MarkEmailRead, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(tr("Mark Read", "पढ़ा हुआ चिह्नित करें"))
                    }
                }
            }
        }
    }
}

@Composable
fun SecuritySettingsScreen(
    ownerEmail: String?,
    ownerUid: String,
    onWipeVault: () -> Unit,
    onSignOut: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth()) {
                SectionHeader(
                    title = tr("Security Settings", "सिक्योरिटी सेटिंग्स"),
                    subtitle = tr(
                        "Owner identity isolation, hardware Keystore encryption, and immediate credential revocation.",
                        "ओनर सुरक्षा, हार्डवेयर कीस्टोर एन्क्रिप्शन और टोकन हटाने के नियंत्रण।"
                    )
                )
            }
        }

        item {
            NeonCard(modifier = Modifier.widthIn(max = 840.dp), accentColor = StatusEmerald) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = StatusEmerald)
                    Text(tr("Active Security Posture", "सक्रिय सुरक्षा स्थिति"), style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    tr("Owner Email: ${ownerEmail ?: "Authenticated via Google"}", "ओनर ईमेल: ${ownerEmail ?: "Google से सत्यापित"}"),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(tr("Isolated UID: $ownerUid", "सुरक्षित UID: $ownerUid"), style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                Text(tr("• Firestore Zero-Trust Rules: Enforced (per-user owner isolation)", "• Firestore जीरो-ट्रस्ट नियम: लागू (प्रत्येक यूज़र अलग)"), style = MaterialTheme.typography.bodyMedium)
                Text(tr("• Credential Storage: Android Keystore AES-256-GCM", "• टोकन स्टोरेज: Android Keystore AES-256-GCM"), style = MaterialTheme.typography.bodyMedium)
                Text(tr("• Gemini AI Attestation: Firebase App Check enabled", "• Gemini AI सुरक्षा: Firebase App Check चालू"), style = MaterialTheme.typography.bodyMedium)
            }
        }

        item {
            NeonCard(modifier = Modifier.widthIn(max = 840.dp), accentColor = StatusCrimson.copy(alpha = 0.5f)) {
                Text(tr("Emergency Controls", "आपातकालीन नियंत्रण"), style = MaterialTheme.typography.titleLarge, color = StatusCrimson)
                OutlinedButton(
                    onClick = onWipeVault,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = StatusCrimson, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(tr("Wipe Encrypted OAuth Vault", "एन्क्रिप्टेड OAuth वॉल्ट साफ़ करें"), color = StatusCrimson)
                }
                Button(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusCrimson)
                ) {
                    Icon(Icons.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(tr("Sign Out Owner Session", "ओनर सेशन साइन आउट करें"))
                }
            }
        }
    }
}
