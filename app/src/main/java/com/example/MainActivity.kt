package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.ShivamAiBrain
import com.example.autopilot.AutopilotOrchestrator
import com.example.data.firestore.ShivamFirestoreRepository
import com.example.media.VideoProductionEngine
import com.example.network.SocialPlatformClients
import com.example.security.SecureCredentialVault
import com.example.security.configureAppCheck
import com.example.ui.auth.AuthScreen
import com.example.ui.i18n.AppLanguagePreferences
import com.example.ui.i18n.AppUiLanguage
import com.example.ui.i18n.CompactLanguageToggleButton
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.tr
import com.example.ui.navigation.ShivamControlShell
import com.example.ui.state.ShivamViewModel
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ShivamAiTheme
import com.example.ui.theme.StatusAmber
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var pendingOAuthUri by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        // CRITICAL: Configure Firebase App Check with launch intent BEFORE setContent or ViewModels
        configureAppCheck(this, intent)

        if (intent?.action == Intent.ACTION_VIEW) {
            pendingOAuthUri = intent.data
        }

        setContent {
            val context = LocalContext.current
            val langPrefs = remember(context) { AppLanguagePreferences(context.applicationContext) }
            val uiLanguage by langPrefs.languageFlow.collectAsStateWithLifecycle(initialValue = AppUiLanguage.EN)
            val scope = rememberCoroutineScope()

            ShivamAiTheme {
                CompositionLocalProvider(LocalAppLanguage provides uiLanguage) {
                    AppContent(
                        pendingOAuthUri = pendingOAuthUri,
                        onOAuthUriConsumed = { pendingOAuthUri = null },
                        uiLanguage = uiLanguage,
                        onSetUiLanguage = { chosen ->
                            scope.launch { langPrefs.setLanguage(chosen) }
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_VIEW) {
            pendingOAuthUri = intent.data
        }
    }
}

@Composable
fun AppContent(
    pendingOAuthUri: Uri?,
    onOAuthUriConsumed: () -> Unit,
    uiLanguage: AppUiLanguage,
    onSetUiLanguage: (AppUiLanguage) -> Unit
) {
    val context = LocalContext.current
    val firebaseReady = remember(context) {
        FirebaseApp.getApps(context).isNotEmpty() ||
            runCatching { FirebaseApp.initializeApp(context) != null }.getOrDefault(false)
    }

    if (!firebaseReady) {
        FirebaseConfigMissingScreen(
            uiLanguage = uiLanguage,
            onToggleLanguage = onSetUiLanguage
        )
        return
    }

    var currentUser by remember {
        mutableStateOf(runCatching { Firebase.auth.currentUser }.getOrNull())
    }

    DisposableEffect(Unit) {
        val auth = runCatching { Firebase.auth }.getOrNull() ?: return@DisposableEffect onDispose {}
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = runCatching { Firebase.auth.currentUser }.getOrNull() },
            uiLanguage = uiLanguage,
            onToggleLanguage = onSetUiLanguage
        )
    } else {
        key(user.uid) {
            val shivamViewModel: ShivamViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        val repo = ShivamFirestoreRepository(db)
                        val aiBrain = ShivamAiBrain()
                        val videoEngine = VideoProductionEngine(app)
                        val platformClients = SocialPlatformClients()
                        val vault = SecureCredentialVault(app)
                        val orchestrator = AutopilotOrchestrator(repo, aiBrain, videoEngine, platformClients, vault)
                        ShivamViewModel(
                            repository = repo,
                            aiBrain = aiBrain,
                            videoEngine = videoEngine,
                            platformClients = platformClients,
                            vault = vault,
                            orchestrator = orchestrator,
                            currentUserId = user.uid,
                            ownerDisplayName = user.displayName?.takeIf { it.isNotBlank() }
                                ?: user.email
                                ?: user.phoneNumber
                                ?: "Owner",
                            ownerEmail = user.email ?: user.phoneNumber,
                            ownerPhotoUrl = user.photoUrl?.toString()
                        )
                    }
                }
            )

            LaunchedEffect(pendingOAuthUri) {
                if (pendingOAuthUri != null) {
                    shivamViewModel.handleOAuthCallback(pendingOAuthUri)
                    onOAuthUriConsumed()
                }
            }

            ShivamControlShell(
                viewModel = shivamViewModel,
                currentUserId = user.uid,
                ownerEmail = user.email,
                uiLanguage = uiLanguage,
                onSetUiLanguage = onSetUiLanguage
            )
        }
    }
}

@Composable
fun FirebaseConfigMissingScreen(
    uiLanguage: AppUiLanguage,
    onToggleLanguage: (AppUiLanguage) -> Unit
) {
    Scaffold(containerColor = ObsidianBlack) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(ObsidianBlack),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
            ) {
                CompactLanguageToggleButton(current = uiLanguage, onToggle = onToggleLanguage)
            }
            Surface(
                modifier = Modifier
                    .padding(24.dp)
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .border(1.dp, GlassBorder, RoundedCornerShape(22.dp))
                    .testTag("firebase_missing_config_card"),
                shape = RoundedCornerShape(22.dp),
                color = MidnightSurface
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WarningAmber,
                            contentDescription = null,
                            tint = StatusAmber,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = tr("Firebase Configuration Missing", "Firebase कॉन्फ़िगरेशन अधूरा है"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = tr(
                            "This APK was built without app/google-services.json (for example, on GitHub Actions without the GOOGLE_SERVICES_JSON secret), so Firebase Auth, Firestore, and Gemini AI cannot initialize.",
                            "यह APK बिना app/google-services.json के बना है (जैसे GitHub Actions में GOOGLE_SERVICES_JSON सीक्रेट डाले बिना), इसलिए Firebase लॉगिन, डेटाबेस और Gemini AI शुरू नहीं हो पा रहे हैं।"
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = DeepNavy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = tr("How to fix in 2 minutes:", "2 मिनट में कैसे ठीक करें:"),
                                style = MaterialTheme.typography.labelLarge,
                                color = NeonCyan
                            )
                            Text(
                                text = tr(
                                    "1. Download the APK directly from AI Studio (Settings → Generate APK), OR\n2. Copy app/google-services.json from AI Studio into GitHub Secrets as GOOGLE_SERVICES_JSON and re-run the workflow.",
                                    "1. सीधे AI Studio से APK डाउनलोड करें (Settings → Generate APK), या\n2. AI Studio से app/google-services.json कॉपी करके GitHub Secrets में GOOGLE_SERVICES_JSON नाम से सेव करें और नया APK बिल्ड करें।"
                                ),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }
}
