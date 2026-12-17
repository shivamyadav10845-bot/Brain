package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.ui.platform.LocalContext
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
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.navigation.ShivamControlShell
import com.example.ui.state.ShivamViewModel
import com.example.ui.theme.ShivamAiTheme
import com.google.firebase.Firebase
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
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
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
                            ownerDisplayName = user.displayName ?: "Owner",
                            ownerEmail = user.email,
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
