package com.example.ui.navigation

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.activity.compose.BackHandler
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.auth.signOutOwner
import com.example.ui.components.StatusPill
import com.example.ui.i18n.AppUiLanguage
import com.example.ui.i18n.CompactLanguageToggleButton
import com.example.ui.i18n.DrawerLanguageSelector
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.tr
import com.example.ui.screens.ActivityLogsScreen
import com.example.ui.screens.AiBrainScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.ApiConfigurationScreen
import com.example.ui.screens.AudienceIntelligenceScreen
import com.example.ui.screens.AutomationSettingsScreen
import com.example.ui.screens.CommentsManagerScreen
import com.example.ui.screens.ConnectedAccountsScreen
import com.example.ui.screens.ContentStudioScreen
import com.example.ui.screens.MonetizationDashboardScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.PolicyGuardianScreen
import com.example.ui.screens.PublishingManagerScreen
import com.example.ui.screens.SecuritySettingsScreen
import com.example.ui.screens.VideoGeneratorScreen
import com.example.ui.state.ShivamDashboardSnapshot
import com.example.ui.state.ShivamViewModel
import com.example.ui.state.UiState
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import kotlinx.coroutines.launch

data class ControlModuleDestination(
    val route: String,
    val labelEn: String,
    val labelHi: String,
    val shortEn: String,
    val shortHi: String,
    val icon: ImageVector
) {
    fun label(lang: AppUiLanguage): String = if (lang == AppUiLanguage.HI) labelHi else labelEn
    fun shortLabel(lang: AppUiLanguage): String = if (lang == AppUiLanguage.HI) shortHi else shortEn
}

val ALL_CONTROL_MODULES = listOf(
    ControlModuleDestination("overview", "Overview", "ओवरव्यू", "Overview", "ओवरव्यू", Icons.Filled.Dashboard),
    ControlModuleDestination("accounts", "Connected Accounts", "जुड़े अकाउंट्स", "Accounts", "अकाउंट्स", Icons.Filled.Link),
    ControlModuleDestination("ai_brain", "AI Brain", "AI ब्रेन", "AI Brain", "AI ब्रेन", Icons.Filled.Psychology),
    ControlModuleDestination("content_studio", "Content Studio", "कंटेंट स्टूडियो", "Studio", "स्टूडियो", Icons.Filled.EditNote),
    ControlModuleDestination("video_generator", "Video Generator", "वीडियो जनरेटर", "Video", "वीडियो", Icons.Filled.MovieCreation),
    ControlModuleDestination("publishing", "Publishing Manager", "पब्लिशिंग मैनेजर", "Publish", "पब्लिश", Icons.Filled.CloudUpload),
    ControlModuleDestination("audience", "Audience Intelligence", "ऑडियंस इंटेलिजेंस", "Audience", "ऑडियंस", Icons.Filled.Insights),
    ControlModuleDestination("comments", "Comments Manager", "कमेंट्स मैनेजर", "Comments", "कमेंट्स", Icons.Filled.Forum),
    ControlModuleDestination("analytics", "Analytics", "एनालिटिक्स", "Analytics", "एनालिटिक्स", Icons.Filled.Analytics),
    ControlModuleDestination("monetization", "Monetization Dashboard", "मोनेटाइजेशन डैशबोर्ड", "Monetize", "कमाई", Icons.Filled.MonetizationOn),
    ControlModuleDestination("policy", "Policy Guardian", "पॉलिसी गार्डियन", "Policy", "पॉलिसी", Icons.Filled.Gavel),
    ControlModuleDestination("automation", "Automation Settings", "ऑटोमेशन सेटिंग्स", "Automation", "ऑटोमेशन", Icons.Filled.Tune),
    ControlModuleDestination("api_config", "API Configuration", "API कॉन्फ़िगरेशन", "API", "API", Icons.Filled.Key),
    ControlModuleDestination("logs", "Activity Logs", "एक्टिविटी लॉग्स", "Logs", "लॉग्स", Icons.Filled.History),
    ControlModuleDestination("security", "Security Settings", "सिक्योरिटी सेटिंग्स", "Security", "सुरक्षा", Icons.Filled.Security)
)

private val PRIMARY_BOTTOM_MODULES = listOf(
    ALL_CONTROL_MODULES[0], // Overview
    ALL_CONTROL_MODULES[2], // AI Brain
    ALL_CONTROL_MODULES[4], // Video Generator
    ALL_CONTROL_MODULES[5], // Publishing Manager
    ALL_CONTROL_MODULES[9]  // Monetization Dashboard
)

@SuppressLint("UnusedBoxWithConstraintsScope")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShivamControlShell(
    viewModel: ShivamViewModel,
    currentUserId: String,
    ownerEmail: String?,
    uiLanguage: AppUiLanguage = LocalAppLanguage.current,
    onSetUiLanguage: (AppUiLanguage) -> Unit = {}
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "overview"
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val dashboardUi by viewModel.dashboardState.collectAsStateWithLifecycle()
    val initialSyncPending by viewModel.initialSyncPending.collectAsStateWithLifecycle()
    val autopilotState by viewModel.autopilotState.collectAsStateWithLifecycle()
    val brainChat by viewModel.brainChat.collectAsStateWithLifecycle()
    val studioState by viewModel.studioState.collectAsStateWithLifecycle()
    val earningGenState by viewModel.earningGenState.collectAsStateWithLifecycle()
    val isSyncingMonetization by viewModel.syncingMonetization.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val bootstrapError by viewModel.bootstrapError.collectAsStateWithLifecycle()

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(bannerMessage) {
        if (!bannerMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(bannerMessage!!)
            viewModel.clearBanner()
        }
    }

    fun navigateTo(route: String) {
        scope.launch { drawerState.close() }
        val liveRoute = navController.currentBackStackEntry?.destination?.route
        if (liveRoute == route) return
        runCatching {
            navController.navigate(route) {
                launchSingleTop = true
                restoreState = true
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
            }
        }.onFailure {
            runCatching { navController.navigate(route) }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(ObsidianBlack)) {
        val isExpanded = maxWidth >= 840.dp

        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = !isExpanded,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = DeepNavy,
                    modifier = Modifier.width(300.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 16.dp, horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = NeonCyan)
                            Column {
                                Text("SHIVAM AI", style = MaterialTheme.typography.titleLarge)
                                Text("AUTONOMOUS MEDIA BRAIN", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                            }
                        }
                        HorizontalDivider(color = GlassBorder, modifier = Modifier.padding(vertical = 8.dp))
                        DrawerLanguageSelector(
                            current = uiLanguage,
                            onSelect = onSetUiLanguage,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        ALL_CONTROL_MODULES.forEach { dest ->
                            val itemLabel = dest.label(uiLanguage)
                            NavigationDrawerItem(
                                selected = currentRoute == dest.route,
                                onClick = { navigateTo(dest.route) },
                                modifier = Modifier.testTag("drawer_nav_${dest.route}"),
                                icon = { Icon(dest.icon, contentDescription = null) },
                                label = { Text(itemLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = NeonCyan.copy(alpha = 0.16f),
                                    selectedIconColor = NeonCyan,
                                    selectedTextColor = NeonCyan
                                )
                            )
                        }
                    }
                }
            }
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (isExpanded) {
                    NavigationRail(
                        containerColor = DeepNavy,
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    ) {
                        Spacer(modifier = Modifier.size(12.dp))
                        ALL_CONTROL_MODULES.forEach { dest ->
                            val itemLabel = dest.label(uiLanguage)
                            NavigationRailItem(
                                selected = currentRoute == dest.route,
                                onClick = { navigateTo(dest.route) },
                                icon = { Icon(dest.icon, contentDescription = itemLabel) },
                                label = { Text(dest.shortLabel(uiLanguage), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                Scaffold(
                    containerColor = ObsidianBlack,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        val activeTitle = ALL_CONTROL_MODULES.firstOrNull { it.route == currentRoute }?.label(uiLanguage)
                            ?: tr("Overview", "ओवरव्यू")
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = DeepNavy),
                            navigationIcon = {
                                if (!isExpanded) {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.testTag("open_modules_drawer_button")
                                    ) {
                                        Icon(
                                            Icons.Filled.Menu,
                                            contentDescription = tr("Open all 15 modules", "सभी 15 मॉड्यूल खोलें"),
                                            tint = NeonCyan
                                        )
                                    }
                                }
                            },
                            title = {
                                Column {
                                    Text(
                                        text = activeTitle,
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = tr("SHIVAM AI • CONTROL CENTER", "SHIVAM AI • कंट्रोल सेंटर"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            actions = {
                                CompactLanguageToggleButton(
                                    current = uiLanguage,
                                    onToggle = onSetUiLanguage,
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                                val autoOn = (dashboardUi as? UiState.Success)?.data?.settings?.autopilotEnabled == true
                                StatusPill(
                                    text = if (autoOn) tr("AUTO ON", "ऑटो चालू") else tr("PAUSED", "रुका हुआ"),
                                    color = if (autoOn) StatusEmerald else StatusAmber,
                                    modifier = Modifier.padding(end = 10.dp)
                                )
                            }
                        )
                    },
                    bottomBar = {
                        if (!isExpanded) {
                            NavigationBar(
                                containerColor = DeepNavy,
                                modifier = Modifier
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                                    .border(1.dp, GlassBorder, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                            ) {
                                PRIMARY_BOTTOM_MODULES.forEach { dest ->
                                    val itemLabel = dest.label(uiLanguage)
                                    NavigationBarItem(
                                        selected = currentRoute == dest.route,
                                        onClick = { navigateTo(dest.route) },
                                        modifier = Modifier.testTag("bottom_nav_${dest.route}"),
                                        icon = { Icon(dest.icon, contentDescription = itemLabel) },
                                        label = { Text(dest.shortLabel(uiLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = NeonCyan,
                                            selectedTextColor = NeonCyan,
                                            indicatorColor = MidnightSurface
                                        )
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        if (initialSyncPending || dashboardUi is UiState.Loading) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = NeonCyan
                            )
                        }
                        if (!bootstrapError.isNullOrBlank()) {
                            Text(
                                text = bootstrapError!!,
                                color = StatusCrimson,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                        if (dashboardUi is UiState.Error) {
                            Text(
                                text = "${tr("Sync Error", "सिंक त्रुटि")}: ${(dashboardUi as UiState.Error).message}",
                                color = StatusCrimson,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }

                        val snapshot = (dashboardUi as? UiState.Success)?.data ?: ShivamDashboardSnapshot()
                        NavHost(navController = navController, startDestination = "overview") {
                                    composable("overview") {
                                        OverviewScreen(
                                            snapshot = snapshot,
                                            autopilotState = autopilotState,
                                            onToggleAutopilot = { viewModel.toggleAutopilot(it) },
                                            onRunCycle = { niche -> viewModel.runAutopilotCycleNow(snapshot, niche) },
                                            onStopCycle = { viewModel.stopAutopilotCycle() },
                                            onNavigate = { navigateTo(it) }
                                        )
                                    }
                                    composable("accounts") {
                                        ConnectedAccountsScreen(
                                            snapshot = snapshot,
                                            onLaunchOAuth = { viewModel.buildOAuthLaunchUrl(it) },
                                            onVerifyDirectToken = { p, tok, id -> viewModel.connectWithDirectToken(p, tok, id) },
                                            onDisconnect = { viewModel.disconnectPlatform(it) }
                                        )
                                    }
                                    composable("ai_brain") {
                                        AiBrainScreen(
                                            snapshot = snapshot,
                                            chatState = brainChat,
                                            onAskBrain = { viewModel.askAiBrain(it, snapshot) },
                                            onAddMemory = { t, p, s, l -> viewModel.addManualMemory(t, p, s, l) }
                                        )
                                    }
                                    composable("content_studio") {
                                        ContentStudioScreen(
                                            snapshot = snapshot,
                                            studioState = studioState,
                                            onDiscoverOpportunities = { viewModel.discoverOpportunities(it, snapshot) },
                                            onGenerateScript = { t, p, f, l, d ->
                                                viewModel.generateScriptProject(
                                                    t, p, f, l, d,
                                                    snapshot.memories,
                                                    snapshot.settings.syntheticDisclosureEnabled
                                                )
                                            }
                                        )
                                    }
                                    composable("video_generator") {
                                        VideoGeneratorScreen(
                                            snapshot = snapshot,
                                            studioState = studioState,
                                            onProduceVideo = { viewModel.produceFullVideoForProject(it, snapshot.settings) },
                                            onSchedulePublish = { viewModel.scheduleProjectForPublish(it, snapshot.accounts, 15L) }
                                        )
                                    }
                                    composable("publishing") {
                                        PublishingManagerScreen(
                                            snapshot = snapshot,
                                            onExecuteJobNow = { job, proj -> viewModel.executePublishJobNow(job, proj) },
                                            onCancelJob = { viewModel.cancelPublishingJob(it) }
                                        )
                                    }
                                    composable("audience") {
                                        AudienceIntelligenceScreen(
                                            snapshot = snapshot,
                                            onDiscoverOpportunities = { viewModel.discoverOpportunities(it, snapshot) }
                                        )
                                    }
                                    composable("comments") {
                                        CommentsManagerScreen(
                                            snapshot = snapshot,
                                            onAnalyzeComment = { p, a, txt -> viewModel.analyzeIncomingComment(p, a, txt, snapshot.memories) },
                                            onApproveReply = { cmt, rep -> viewModel.approveAndSendReply(cmt, rep) }
                                        )
                                    }
                                    composable("analytics") {
                                        AnalyticsScreen(snapshot = snapshot)
                                    }
                                    composable("monetization") {
                                        MonetizationDashboardScreen(
                                            snapshot = snapshot,
                                            onSyncEarnings = { viewModel.syncMonetizationDashboard(snapshot.accounts) },
                                            isSyncingEarnings = isSyncingMonetization,
                                            earningGenState = earningGenState,
                                            onGenerateBlueprint = { niche, goal, lang ->
                                                viewModel.generateEarningBlueprint(niche, goal, lang, snapshot.accounts)
                                            },
                                            onCreateVideoFromTopic = { topic, lang ->
                                                viewModel.createVideoFromEarningTopic(
                                                    topic = topic,
                                                    language = lang,
                                                    memories = snapshot.memories,
                                                    disclosureEnabled = snapshot.settings.syntheticDisclosureEnabled
                                                )
                                            },
                                            onSaveOffer = { title, type, plat, url, cta, rev ->
                                                viewModel.saveEarningOffer(title, type, plat, url, cta, rev)
                                            },
                                            onUpdateOffer = { id, status, rev ->
                                                viewModel.updateEarningOffer(id, status, rev)
                                            },
                                            onDeleteOffer = { viewModel.deleteEarningOffer(it) },
                                            onNavigateToContentStudio = { navigateTo("video_generator") }
                                        )
                                    }
                                    composable("policy") {
                                        PolicyGuardianScreen(snapshot = snapshot)
                                    }
                                    composable("automation") {
                                        AutomationSettingsScreen(
                                            snapshot = snapshot,
                                            onUpdateSettings = { viewModel.updateAutomationSetting(it) },
                                            uiLanguage = uiLanguage,
                                            onSetUiLanguage = onSetUiLanguage
                                        )
                                    }
                                    composable("api_config") {
                                        ApiConfigurationScreen(
                                            snapshot = snapshot,
                                            getMaskedHint = { viewModel.getVaultMaskedHint(it) },
                                            onSaveCredentials = { prov, map, url -> viewModel.saveApiCredentials(prov, map, url) }
                                        )
                                    }
                                    composable("logs") {
                                        ActivityLogsScreen(
                                            snapshot = snapshot,
                                            onMarkRead = { viewModel.markLogRead(it) }
                                        )
                                    }
                                    composable("security") {
                                        SecuritySettingsScreen(
                                            ownerEmail = ownerEmail,
                                            ownerUid = currentUserId,
                                            onWipeVault = { viewModel.wipeAllVaultSecrets() },
                                            onSignOut = {
                                                signOutOwner(credentialManager, scope)
                                            }
                                        )
                                    }
                        }
                    }
                }
            }
        }
    }
}
