package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.ai.ShivamAiBrain
import com.example.autopilot.AutopilotOrchestrator
import com.example.data.firestore.ShivamFirestoreRepository
import com.example.data.model.EarningStreamRecord
import com.example.data.model.MonetizationStatusRecord
import com.example.media.VideoProductionEngine
import com.example.network.SocialPlatformClients
import com.example.security.SecureCredentialVault
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.normalizePhoneForFirebase
import com.example.ui.i18n.AppUiLanguage
import com.example.ui.i18n.CompactLanguageToggleButton
import com.example.ui.i18n.DrawerLanguageSelector
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.navigation.ShivamControlShell
import com.example.ui.screens.AutomationSettingsScreen
import com.example.ui.screens.MonetizationDashboardScreen
import com.example.ui.state.ShivamDashboardSnapshot
import com.example.ui.state.ShivamViewModel
import com.example.ui.theme.ShivamAiTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun setupFirebaseForRobolectric() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId("1:000000000000:android:test")
                    .setApiKey("test-api-key")
                    .setProjectId("test-project")
                    .build()
            )
        }
    }

    @Test
    fun `app name and firestore database id are configured`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Shivam AI", context.getString(R.string.app_name))
        val dbId = context.getString(R.string.firestore_database_id)
        assertTrue("Expected provisioned firestore_database_id", dbId.startsWith("ai-studio-android-"))
    }

    @Test
    fun `oauth url builders include required official scopes and redirect`() {
        val clients = SocialPlatformClients()

        val ytUrl = clients.buildGoogleYouTubeOAuthUrl("test-google-client-id")
        assertTrue(ytUrl.startsWith("https://accounts.google.com/o/oauth2/v2/auth"))
        assertTrue(ytUrl.contains("youtube.upload"))
        assertTrue(ytUrl.contains("yt-analytics.readonly"))
        assertTrue(ytUrl.contains("yt-analytics-monetary.readonly"))
        assertTrue(ytUrl.contains("shivamai%3A%2F%2Foauth%2Fcallback"))

        val metaUrl = clients.buildMetaOAuthUrl("test-meta-app-id")
        assertTrue(metaUrl.startsWith("https://www.facebook.com/v21.0/dialog/oauth"))
        assertTrue(metaUrl.contains("instagram_content_publish"))
        assertTrue(metaUrl.contains("pages_manage_posts"))
        assertTrue(metaUrl.contains("read_insights"))
    }

    @Test
    fun `auth screen renders Shivam AI branding and google sign in button`() {
        composeRule.setContent {
            ShivamAiTheme {
                AuthScreen(onAuthSuccess = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("SHIVAM AI").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("AUTONOMOUS MEDIA BRAIN").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("top_language_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_tab_google").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("google_auth_help_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("google_auth_help_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("auth_tab_phone").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("phone_number_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("send_otp_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("phone_otp_help_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("phone_otp_help_card").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("auth_tab_email").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("email_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("password_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("email_auth_submit_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("forgot_password_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("email_mode_signup").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("email_name_input").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `phone normalization formats indian 10 digit and e164 numbers`() {
        assertEquals("+919876543210", normalizePhoneForFirebase("9876543210"))
        assertEquals("+919876543210", normalizePhoneForFirebase("09876543210"))
        assertEquals("+919876543210", normalizePhoneForFirebase(" 98765-43210 "))
        assertEquals("+919876543210", normalizePhoneForFirebase("(987) 654-3210"))
        assertEquals("+14155552671", normalizePhoneForFirebase("+1 415 555 2671"))
        assertEquals(null, normalizePhoneForFirebase("12345"))
        assertEquals(null, normalizePhoneForFirebase("012345"))
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-xhdpi")
    fun `monetization dashboard renders earnings sync ai earning engine and offer manager`() {
        var savedOfferTitle: String? = null
        val snapshot = ShivamDashboardSnapshot(
            monetization = listOf(
                MonetizationStatusRecord(
                    id = "YOUTUBE",
                    platform = "YOUTUBE",
                    statusLabel = "CONNECTED",
                    estimatedRevenueUsd = 42.50
                )
            ),
            earningStreams = listOf(
                EarningStreamRecord(
                    id = "earn_1",
                    userId = "test-uid",
                    title = "Amazon AI Mic Affiliate",
                    streamType = "AFFILIATE",
                    platform = "YOUTUBE",
                    ctaText = "Link in pinned comment",
                    loggedRevenueUsd = 15.0,
                    status = "EARNING"
                )
            )
        )
        composeRule.setContent {
            ShivamAiTheme {
                MonetizationDashboardScreen(
                    snapshot = snapshot,
                    onSyncEarnings = {},
                    onSaveOffer = { title, _, _, _, _, _ -> savedOfferTitle = title }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Monetization & Earning System").assertIsDisplayed()
        composeRule.onNodeWithText("$42.50 / $100.00").assertIsDisplayed()
        composeRule.onNodeWithTag("payout_threshold_progress").assertIsDisplayed()
        composeRule.onNodeWithTag("sync_earnings_button").assertIsDisplayed()
        composeRule.onNodeWithText("Sync Ads & Revenue (YT + IG + FB)").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_earning_niche_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("generate_earning_plan_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_add_offer_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("offer_title_input").performScrollTo().performTextReplacement("Hostinger Deal")
        composeRule.onNodeWithTag("offer_cta_input").performScrollTo().performTextReplacement("Use code SHIVAM in pinned comment")
        composeRule.onNodeWithTag("save_new_offer_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("Hostinger Deal", savedOfferTitle)

        composeRule.onNodeWithTag("open_adsense_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("open_meta_ads_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("open_google_ads_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("open_meta_payouts_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-xhdpi")
    fun `monetization dashboard shows busy state while syncing all platforms`() {
        composeRule.setContent {
            ShivamAiTheme {
                MonetizationDashboardScreen(
                    snapshot = ShivamDashboardSnapshot(),
                    onSyncEarnings = {},
                    isSyncingEarnings = true
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sync_earnings_button").assertIsNotEnabled()
        composeRule.onNodeWithText("Syncing YT, IG & FB Revenue...").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-xhdpi")
    fun `hindi language provider switches auth and monetization screens to hindi`() {
        val snapshot = ShivamDashboardSnapshot(
            monetization = listOf(
                MonetizationStatusRecord(
                    id = "YOUTUBE",
                    platform = "YOUTUBE",
                    statusLabel = "CONNECTED",
                    estimatedRevenueUsd = 42.50
                )
            )
        )
        var activeLang by mutableStateOf(AppUiLanguage.EN)
        var showMonetization by mutableStateOf(false)
        composeRule.setContent {
            ShivamAiTheme {
                CompositionLocalProvider(LocalAppLanguage provides activeLang) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (showMonetization) {
                            DrawerLanguageSelector(
                                current = activeLang,
                                onSelect = { activeLang = it }
                            )
                            MonetizationDashboardScreen(snapshot = snapshot, onSyncEarnings = {})
                        } else {
                            AuthScreen(
                                onAuthSuccess = {},
                                uiLanguage = activeLang,
                                onToggleLanguage = { activeLang = it }
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Sign in with Google").assertIsDisplayed()
        composeRule.onNodeWithTag("top_language_toggle").performClick()
        composeRule.waitForIdle()

        assertEquals(AppUiLanguage.HI, activeLang)
        composeRule.onNodeWithText("Google से साइन इन करें").assertIsDisplayed()

        composeRule.runOnUiThread { showMonetization = true }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("मोनेटाइजेशन और कमाई सिस्टम").assertIsDisplayed()
        composeRule.onNodeWithText("तीनों प्लेटफॉर्म के एड्स व कमाई सिंक करें").assertIsDisplayed()

        composeRule.onNodeWithTag("drawer_lang_en").performClick()
        composeRule.waitForIdle()
        assertEquals(AppUiLanguage.EN, activeLang)
        composeRule.onNodeWithText("Monetization & Earning System").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-xhdpi")
    fun `control shell navigates smoothly across bottom bar drawer and text inputs`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = FirebaseFirestore.getInstance()
        val repo = ShivamFirestoreRepository(db, Firebase.auth)
        val aiBrain = ShivamAiBrain()
        val videoEngine = VideoProductionEngine(context)
        val platformClients = SocialPlatformClients()
        val vault = SecureCredentialVault(context)
        val orchestrator = AutopilotOrchestrator(repo, aiBrain, videoEngine, platformClients, vault)
        val vm = ShivamViewModel(
            repository = repo,
            aiBrain = aiBrain,
            videoEngine = videoEngine,
            platformClients = platformClients,
            vault = vault,
            orchestrator = orchestrator,
            currentUserId = "test-uid",
            ownerDisplayName = "Shivam",
            ownerEmail = "shivam@example.com",
            ownerPhotoUrl = null
        )

        var activeLang by mutableStateOf(AppUiLanguage.EN)
        composeRule.setContent {
            ShivamAiTheme {
                CompositionLocalProvider(LocalAppLanguage provides activeLang) {
                    ShivamControlShell(
                        viewModel = vm,
                        currentUserId = "test-uid",
                        ownerEmail = "shivam@example.com",
                        uiLanguage = activeLang,
                        onSetUiLanguage = { activeLang = it }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Overview screen mounts immediately without blocking behind Firestore Loading
        composeRule.onNodeWithTag("overview_niche_input").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_niche_input").performTextReplacement("Tech Shorts & AI")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Tech Shorts & AI").assertIsDisplayed()

        // Bottom bar navigation works across modules
        composeRule.onNodeWithTag("bottom_nav_monetization").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sync_earnings_button").assertIsDisplayed()

        composeRule.onNodeWithTag("bottom_nav_ai_brain").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_brain_prompt_input").assertIsDisplayed()

        // Drawer opens, switches language to Hindi, and navigates to Connected Accounts
        composeRule.onNodeWithTag("open_modules_drawer_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_lang_hi").performClick()
        composeRule.waitForIdle()
        assertEquals(AppUiLanguage.HI, activeLang)

        composeRule.onNodeWithTag("drawer_nav_accounts").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("YouTube").assertIsDisplayed()
        composeRule.onNodeWithText("Instagram").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-xhdpi")
    fun `automation settings exposes apk download and share controls`() {
        composeRule.setContent {
            ShivamAiTheme {
                AutomationSettingsScreen(
                    snapshot = ShivamDashboardSnapshot(),
                    onUpdateSettings = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Download & Install App (APK)").assertIsDisplayed()
        composeRule.onNodeWithTag("download_apk_button").assertIsDisplayed()
        composeRule.onNodeWithTag("share_apk_button").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-xhdpi")
    fun `main activity launches and displays auth screen without crashing`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertTrue("MainActivity should not be finishing on launch", !activity.isFinishing)
            }
        }
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-xhdpi")
    fun `firebase config missing screen renders recovery instructions in hindi and english`() {
        var lang by mutableStateOf(AppUiLanguage.HI)
        composeRule.setContent {
            ShivamAiTheme {
                CompositionLocalProvider(LocalAppLanguage provides lang) {
                    FirebaseConfigMissingScreen(
                        uiLanguage = lang,
                        onToggleLanguage = { lang = it }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("firebase_missing_config_card").assertIsDisplayed()
        composeRule.onNodeWithText("Firebase कॉन्फ़िगरेशन अधूरा है").assertIsDisplayed()
        composeRule.onNodeWithTag("top_language_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Firebase Configuration Missing").assertIsDisplayed()
    }
}
