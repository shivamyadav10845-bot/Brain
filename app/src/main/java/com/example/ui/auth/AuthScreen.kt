package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.i18n.AppUiLanguage
import com.example.ui.i18n.CompactLanguageToggleButton
import com.example.ui.i18n.tr
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthMissingActivityForRecaptchaException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

private enum class AuthMethodTab {
    GOOGLE,
    PHONE,
    EMAIL
}

private data class AppSigningDigests(
    val sha1: String,
    val sha256: String
)

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Suppress("DEPRECATION")
private fun readAppSigningDigests(context: Context): AppSigningDigests? = runCatching {
    val pm = context.packageManager
    val pkg = context.packageName
    val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
        val signingInfo = info.signingInfo
        val sig = signingInfo?.apkContentsSigners?.firstOrNull()
            ?: signingInfo?.signingCertificateHistory?.firstOrNull()
        sig?.toByteArray()
    } else {
        val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES)
        info.signatures?.firstOrNull()?.toByteArray()
    }
    if (certBytes == null) return@runCatching null

    fun digest(algorithm: String): String =
        MessageDigest.getInstance(algorithm)
            .digest(certBytes)
            .joinToString(":") { byte -> "%02X".format(byte) }

    AppSigningDigests(sha1 = digest("SHA-1"), sha256 = digest("SHA-256"))
}.getOrNull()

fun normalizePhoneForFirebase(rawPhone: String): String? {
    val cleaned = rawPhone.trim()
        .replace(" ", "")
        .replace("-", "")
        .replace("(", "")
        .replace(")", "")
        .replace(".", "")
    if (cleaned.isBlank()) return null
    return when {
        cleaned.startsWith("+") && cleaned.drop(1).all { it.isDigit() } && cleaned.length in 9..16 -> cleaned
        cleaned.length == 11 && cleaned.startsWith("0") && cleaned.drop(1).all { it.isDigit() } -> "+91${cleaned.drop(1)}"
        cleaned.length == 10 && cleaned.all { it.isDigit() } -> "+91$cleaned"
        cleaned.length in 11..15 && cleaned.all { it.isDigit() } && !cleaned.startsWith("0") -> "+$cleaned"
        else -> null
    }
}

private fun formatFirebaseAuthError(error: Throwable, isHindi: Boolean): String {
    val code = (error as? FirebaseAuthException)?.errorCode.orEmpty()
    val rawMsg = error.localizedMessage.orEmpty()
    val combined = "$code $rawMsg".uppercase()
    val codeSuffix = if (code.isNotBlank()) " [$code]" else ""

    return when {
        error is FirebaseNetworkException || combined.contains("NETWORK") -> {
            if (isHindi) {
                "इंटरनेट कनेक्शन उपलब्ध नहीं है या Firebase से संपर्क नहीं हो पा रहा। कृपया नेटवर्क जांचें।"
            } else {
                "Network error while contacting Firebase. Check your internet connection."
            }
        }
        combined.contains("BILLING_NOT_ENABLED") -> {
            if (isHindi) {
                "Firebase के फ़्री Spark प्लान पर असली SMS OTP बंद हैं (BILLING_NOT_ENABLED)। फ़्री टेस्टिंग के लिए Firebase Console → Phone → 'Phone numbers for testing' में अपना नंबर + कोड जोड़ें, या Blaze प्लान चालू करें।"
            } else {
                "Firebase Spark (free) plan blocks real SMS OTPs (BILLING_NOT_ENABLED). Add a Test Phone Number under Firebase Console → Phone → 'Phone numbers for testing', or upgrade to Blaze."
            }
        }
        combined.contains("SMS_NOT_SUPPORTED") || combined.contains("UNSUPPORTED_REGION") || combined.contains("REGION") -> {
            if (isHindi) {
                "इस देश (+91) के लिए SMS OTP चालू नहीं है। Firebase Console → Authentication → Settings → SMS region policy में India (+91) Allow करें।"
            } else {
                "SMS is blocked for this region. Allow India (+91) in Firebase Console → Authentication → Settings → SMS region policy."
            }
        }
        code == "ERROR_APP_NOT_AUTHORIZED" ||
            code == "ERROR_INVALID_APP_CREDENTIAL" ||
            combined.contains("APP_NOT_AUTHORIZED") ||
            combined.contains("INVALID_APP_CREDENTIAL") ||
            combined.contains("MISSING_CLIENT_IDENTIFIER") ||
            combined.contains("CAPTCHA_CHECK_FAILED") ||
            combined.contains("PLAY_INTEGRITY") ||
            error is FirebaseAuthMissingActivityForRecaptchaException -> {
            if (isHindi) {
                "इस APK की SHA-1 / SHA-256 की Firebase Console में रजिस्टर नहीं है या Play Integrity/reCAPTCHA विफल हुआ$codeSuffix। नीचे 'OTP क्यों नहीं आ रहा?' से अपनी SHA-1 व SHA-256 कॉपी करके Firebase Console में जोड़ें (या Email टैब से तुरंत लॉगिन करें)।"
            } else {
                "APK SHA-1 / SHA-256 not authorized in Firebase Console or Play Integrity/reCAPTCHA failed$codeSuffix. Tap 'Why is OTP not arriving?' below to copy your SHA-1 & SHA-256 into Firebase Console."
            }
        }
        combined.contains("APP CHECK") || combined.contains("ATTESTATION") -> {
            if (isHindi) {
                "Firebase App Check ने इस अनरजिस्टर्ड डिबग APK को ब्लॉक किया$codeSuffix। Firebase Console → App Check में Authentication को Unenforced रखें या Debug Token जोड़ें।"
            } else {
                "Firebase App Check blocked this debug build$codeSuffix. Keep Authentication unenforced in App Check or register the debug token."
            }
        }
        code == "ERROR_OPERATION_NOT_ALLOWED" || combined.contains("OPERATION_NOT_ALLOWED") -> {
            if (isHindi) {
                "Firebase Console में यह साइन-इन तरीका (Phone या Email/Password) चालू नहीं है। कृपया Authentication → Sign-in method में इसे Enable करें।"
            } else {
                "This sign-in provider is disabled in Firebase Console. Enable Phone / Email-Password under Authentication → Sign-in method."
            }
        }
        error is FirebaseTooManyRequestsException || code == "ERROR_TOO_MANY_REQUESTS" || code == "ERROR_QUOTA_EXCEEDED" || combined.contains("QUOTA_EXCEEDED") -> {
            if (isHindi) "SMS/OTP कोटा पूरा हो गया है या बहुत अधिक प्रयास हुए$codeSuffix। कुछ समय बाद पुनः प्रयास करें या Test Phone Number इस्तेमाल करें।"
            else "Too many OTP requests or SMS quota exceeded$codeSuffix. Try again later or use a Firebase Test Phone Number."
        }
        code == "ERROR_INVALID_VERIFICATION_CODE" -> {
            if (isHindi) "दर्ज किया गया OTP गलत है। कृपया सही 6-अंकीय OTP डालें।"
            else "Invalid OTP code. Please check the 6-digit code and try again."
        }
        code == "ERROR_SESSION_EXPIRED" -> {
            if (isHindi) "OTP की समय-सीमा समाप्त हो गई है। कृपया नया OTP भेजें।"
            else "OTP expired. Please request a new verification code."
        }
        error is FirebaseAuthInvalidCredentialsException || code == "ERROR_WRONG_PASSWORD" || code == "ERROR_INVALID_EMAIL" || code == "ERROR_INVALID_CREDENTIAL" -> {
            if (isHindi) "ईमेल, फ़ोन नंबर या पासवर्ड गलत है$codeSuffix।"
            else "Invalid email, phone number, or password$codeSuffix."
        }
        code == "ERROR_EMAIL_ALREADY_IN_USE" -> {
            if (isHindi) "यह ईमेल पहले से पंजीकृत है। कृपया 'साइन इन' चुनें।"
            else "An account with this email already exists. Switch to Sign In."
        }
        code == "ERROR_WEAK_PASSWORD" -> {
            if (isHindi) "पासवर्ड कम से कम 6 अक्षरों का होना चाहिए।"
            else "Password must be at least 6 characters long."
        }
        code == "ERROR_USER_NOT_FOUND" -> {
            if (isHindi) "इस ईमेल से कोई अकाउंट नहीं मिला। कृपया 'नया अकाउंट' बनाएँ।"
            else "No account found for this email. Switch to Create Account."
        }
        else -> rawMsg.ifBlank {
            if (isHindi) "प्रमाणीकरण विफल रहा$codeSuffix। पुनः प्रयास करें।" else "Authentication failed$codeSuffix. Please try again."
        }
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
): kotlinx.coroutines.Job? {
    val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
    if (currentUser != null) {
        onAuthSuccess()
        return null
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return null
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return null
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    return scope.launch {
        try {
            val cred = withTimeout(10_000L) {
                credentialManager.getCredential(activity, request).credential
            }
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) onUnauthenticated() else throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

private suspend fun signInWithGoogleCredentialToken(
    cred: Credential,
    onDiagnostic: (String) -> Unit
): Result<String> {
    onDiagnostic("Step 2: Credential class=${cred::class.java.simpleName}, type=${cred.type}")
    if (cred !is CustomCredential || cred.type != TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        return Result.failure(
            IllegalStateException("Unexpected credential type returned by Google Sign-In: ${cred.type}")
        )
    }
    val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
    if (idToken.isBlank()) {
        return Result.failure(IllegalStateException("Google returned an empty ID token."))
    }
    onDiagnostic("Step 3: Google ID token received (len=${idToken.length}). Signing into Firebase Auth...")
    val authResult = Firebase.auth.signInWithCredential(
        GoogleAuthProvider.getCredential(idToken, null)
    ).await()
    val firebaseUser = authResult.user ?: Firebase.auth.currentUser
    return if (firebaseUser != null) {
        onDiagnostic("Step 4: Firebase Auth session active (uid=${firebaseUser.uid}). Opening dashboard...")
        Result.success(firebaseUser.uid)
    } else {
        onDiagnostic("Step 4 FAILED: Firebase.auth.currentUser remained null after signInWithCredential.")
        Result.failure(IllegalStateException("Firebase Auth did not establish a user session."))
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: (String?) -> Unit = {},
    isHindi: Boolean = false,
    onDiagnostic: (String) -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        onDiagnostic("Failed: No Activity context found.")
        onAuthError(
            if (isHindi) "Activity कॉन्टेक्स्ट न मिलने से Google साइन-इन शुरू नहीं हो सका।"
            else "Unable to launch Google Sign-In without an Activity context"
        )
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onDiagnostic("Failed: R.string.default_web_client_id missing.")
        onAuthError(
            if (isHindi) "Google Sign-In कॉन्फ़िगरेशन (default_web_client_id) गायब है। कृपया app/google-services.json जोड़कर बिल्ड करें।"
            else "Google Sign-In configuration missing: add app/google-services.json or GOOGLE_SERVICES_JSON secret before building."
        )
        return
    }

    onDiagnostic("Step 1: Launching Google account picker (pkg=${context.packageName})...")
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred: Credential = try {
                withTimeout(120_000L) {
                    credentialManager.getCredential(activity, primaryRequest).credential
                }
            } catch (primaryErr: Exception) {
                if (primaryErr is NoCredentialException ||
                    primaryErr is GetCredentialProviderConfigurationException ||
                    primaryErr is GetCredentialUnsupportedException ||
                    primaryErr is GetCredentialUnknownException
                ) {
                    onDiagnostic(
                        "Step 1b: Primary picker failed (${primaryErr::class.java.simpleName}: ${primaryErr.message}). Retrying with GoogleIdOption fallback..."
                    )
                    val fallbackOption = GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(clientId)
                        .setAutoSelectEnabled(false)
                        .build()
                    val fallbackRequest = GetCredentialRequest.Builder()
                        .addCredentialOption(fallbackOption)
                        .build()
                    withTimeout(120_000L) {
                        credentialManager.getCredential(activity, fallbackRequest).credential
                    }
                } else {
                    throw primaryErr
                }
            }

            signInWithGoogleCredentialToken(cred, onDiagnostic)
                .onSuccess { onAuthSuccess() }
                .onFailure { err ->
                    Log.e("Auth", "Firebase Google credential sign-in failed", err)
                    onAuthError(formatFirebaseAuthError(err, isHindi))
                }
        } catch (e: GetCredentialCancellationException) {
            val detail = e.errorMessage?.toString()?.takeIf { it.isNotBlank() } ?: e.message
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: $detail", e)
            onDiagnostic("Cancelled/Rejected by Credential Manager: ${e::class.java.simpleName} ($detail)")
            onAuthCancelled(detail)
        } catch (e: NoCredentialException) {
            val detail = e.errorMessage?.toString()?.takeIf { it.isNotBlank() } ?: e.message
            Log.w("Auth", "No Google credentials available: $detail", e)
            onDiagnostic("NoCredentialException: $detail")
            onAuthError(
                if (isHindi) {
                    "Google अकाउंट से टोकन नहीं मिल सका ($detail)। अक्सर ऐसा ZIP/GitHub से बने APK की SHA-1 Firebase Console में न होने पर होता है — नीचे अपनी SHA-1 कॉपी करके Firebase में जोड़ें या ईमेल टैब से लॉगिन करें।"
                } else {
                    "No Google credential returned ($detail). Check device Google account & register this APK's SHA-1 in Firebase Console, or sign in via Email/Password."
                }
            )
        } catch (e: GetCredentialException) {
            val detail = e.errorMessage?.toString()?.takeIf { it.isNotBlank() } ?: e.message
            Log.e("Auth", "Google CredentialManager error (${e.type}): $detail", e)
            onDiagnostic("GetCredentialException [${e.type}]: $detail")
            onAuthError(
                if (isHindi) {
                    "Google साइन-इन त्रुटि [${e.type}]: ${detail ?: "क्रेडेंशियल सत्यापन विफल"}। नीचे SHA-1 की जांच करें।"
                } else {
                    "Google Sign-In error [${e.type}]: ${detail ?: "Credential verification failed"}. Check SHA-1 setup below."
                }
            )
        } catch (e: TimeoutCancellationException) {
            Log.w("Auth", "Google Sign-In timed out", e)
            onDiagnostic("Timed out waiting for Google Sign-In response.")
            onAuthError(
                if (isHindi) "Google साइन-इन का समय समाप्त हो गया। कृपया पुनः प्रयास करें या ईमेल / फ़ोन OTP चुनें।"
                else "Google Sign-In timed out. Please tap again or use Email / Phone OTP."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onDiagnostic("Exception ${e::class.java.simpleName}: ${e.localizedMessage}")
            onAuthError(formatFirebaseAuthError(e, isHindi))
        }
    }
}

fun signOutOwner(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
                onSignOutComplete()
            }
        }
    }
}

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    uiLanguage: AppUiLanguage = AppUiLanguage.EN,
    onToggleLanguage: (AppUiLanguage) -> Unit = {}
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val signingDigests = remember(context) { readAppSigningDigests(context) }
    val isHindi = uiLanguage == AppUiLanguage.HI

    var activeTabName by rememberSaveable { mutableStateOf(AuthMethodTab.GOOGLE.name) }
    val activeTab = remember(activeTabName) {
        runCatching { AuthMethodTab.valueOf(activeTabName) }.getOrDefault(AuthMethodTab.GOOGLE)
    }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var autoSignInJob by remember { mutableStateOf<Job?>(null) }
    var phoneTimeoutJob by remember { mutableStateOf<Job?>(null) }
    var showGoogleHelp by rememberSaveable { mutableStateOf(false) }
    var googleDiagnosticLog by rememberSaveable { mutableStateOf("") }

    // Phone OTP state (saved across reCAPTCHA Chrome Custom Tab redirects / activity recreation)
    var phoneInput by rememberSaveable { mutableStateOf("") }
    var otpInput by rememberSaveable { mutableStateOf("") }
    var verificationId by rememberSaveable { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var resendSecondsRemaining by rememberSaveable { mutableIntStateOf(0) }
    var showOtpHelp by rememberSaveable { mutableStateOf(false) }

    // Email & Password state
    var isCreateEmailMode by rememberSaveable { mutableStateOf(false) }
    var displayNameInput by rememberSaveable { mutableStateOf("") }
    var emailInput by rememberSaveable { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    val invalidPhoneMsg = tr(
        "Enter a valid mobile number (e.g. 9876543210 or +919876543210).",
        "कृपया मान्य मोबाइल नंबर दर्ज करें (जैसे 9876543210 या +919876543210)।"
    )
    val invalidOtpMsg = tr(
        "Please enter the 6-digit OTP code.",
        "कृपया 6-अंकीय OTP कोड दर्ज करें।"
    )
    val otpSentBanner = tr(
        "OTP sent via SMS. Enter the 6-digit verification code below.",
        "आपके नंबर पर SMS द्वारा OTP भेज दिया गया है। नीचे 6-अंकीय कोड दर्ज करें।"
    )
    val otpTimeoutPromptMsg = tr(
        "Verification request timed out or reCAPTCHA browser check was closed. Check 'Why is OTP not arriving?' below or tap Send OTP again.",
        "OTP अनुरोध का समय समाप्त हो गया या reCAPTCHA जांच पूरी नहीं हुई। नीचे 'OTP क्यों नहीं आ रहा?' देखें या दोबारा प्रयास करें।"
    )
    val missingActivityMsg = tr(
        "Phone verification requires an active screen context.",
        "फ़ोन सत्यापन के लिए सक्रिय स्क्रीन कॉन्टेक्स्ट आवश्यक है।"
    )
    val invalidEmailMsg = tr(
        "Enter a valid email address and at least a 6-character password.",
        "कृपया सही ईमेल और कम से कम 6 अक्षरों का पासवर्ड दर्ज करें।"
    )
    val resetEmailPromptMsg = tr(
        "Enter your registered email address first to receive a password reset link.",
        "पासवर्ड रीसेट लिंक पाने के लिए पहले अपना पंजीकृत ईमेल दर्ज करें।"
    )
    val resetSentMsg = tr(
        "Password reset link sent to your email inbox.",
        "पासवर्ड रीसेट लिंक आपके ईमेल पर भेज दिया गया है।"
    )

    LaunchedEffect(Unit) {
        androidx.compose.runtime.withFrameNanos { }
        delay(350L)
        autoSignInJob = attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    LaunchedEffect(resendSecondsRemaining) {
        if (resendSecondsRemaining > 0) {
            delay(1000L)
            resendSecondsRemaining -= 1
        }
    }

    fun startPhoneVerification(forceResend: Boolean) {
        autoSignInJob?.cancel()
        phoneTimeoutJob?.cancel()
        errorMessage = null
        infoMessage = null
        val formattedPhone = normalizePhoneForFirebase(phoneInput)
        if (formattedPhone == null) {
            errorMessage = invalidPhoneMsg
            return
        }
        val activity = context.findActivity()
        if (activity == null) {
            errorMessage = missingActivityMsg
            return
        }
        isLoading = true
        phoneTimeoutJob = scope.launch {
            delay(45_000L)
            if (isLoading && verificationId.isNullOrBlank()) {
                isLoading = false
                errorMessage = otpTimeoutPromptMsg
                showOtpHelp = true
            }
        }

        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                phoneTimeoutJob?.cancel()
                scope.launch {
                    try {
                        Firebase.auth.signInWithCredential(credential).await()
                        isLoading = false
                        onAuthSuccess()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        isLoading = false
                        errorMessage = formatFirebaseAuthError(e, isHindi)
                    }
                }
            }

            override fun onVerificationFailed(e: FirebaseException) {
                phoneTimeoutJob?.cancel()
                Log.e("Auth", "Phone verification failed for $formattedPhone", e)
                isLoading = false
                errorMessage = formatFirebaseAuthError(e, isHindi)
                showOtpHelp = true
            }

            override fun onCodeSent(
                verifId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                phoneTimeoutJob?.cancel()
                isLoading = false
                verificationId = verifId
                resendToken = token
                resendSecondsRemaining = 60
                infoMessage = "$otpSentBanner ($formattedPhone)"
            }

            override fun onCodeAutoRetrievalTimeOut(verifId: String) {
                phoneTimeoutJob?.cancel()
                isLoading = false
                if (verificationId.isNullOrBlank()) {
                    verificationId = verifId
                }
            }
        }

        val optionsBuilder = PhoneAuthOptions.newBuilder(Firebase.auth)
            .setPhoneNumber(formattedPhone)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
        if (forceResend && resendToken != null) {
            optionsBuilder.setForceResendingToken(resendToken!!)
        }
        PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
    }

    fun verifyEnteredOtp() {
        errorMessage = null
        infoMessage = null
        val verifId = verificationId
        val code = otpInput.trim()
        if (verifId.isNullOrBlank() || code.length < 6) {
            errorMessage = invalidOtpMsg
            return
        }
        isLoading = true
        scope.launch {
            try {
                val credential = PhoneAuthProvider.getCredential(verifId, code)
                Firebase.auth.signInWithCredential(credential).await()
                isLoading = false
                onAuthSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                isLoading = false
                errorMessage = formatFirebaseAuthError(e, isHindi)
            }
        }
    }

    fun submitEmailAuth() {
        autoSignInJob?.cancel()
        errorMessage = null
        infoMessage = null
        val cleanEmail = emailInput.trim()
        val cleanPassword = passwordInput
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".") || cleanPassword.length < 6) {
            errorMessage = invalidEmailMsg
            return
        }
        isLoading = true
        scope.launch {
            try {
                if (isCreateEmailMode) {
                    val result = Firebase.auth.createUserWithEmailAndPassword(cleanEmail, cleanPassword).await()
                    val cleanName = displayNameInput.trim()
                    if (cleanName.isNotBlank()) {
                        runCatching {
                            result.user?.updateProfile(
                                userProfileChangeRequest { displayName = cleanName }
                            )?.await()
                        }
                    }
                } else {
                    val credential = EmailAuthProvider.getCredential(cleanEmail, cleanPassword)
                    Firebase.auth.signInWithCredential(credential).await()
                }
                isLoading = false
                onAuthSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                isLoading = false
                errorMessage = formatFirebaseAuthError(e, isHindi)
            }
        }
    }

    fun sendPasswordReset() {
        errorMessage = null
        infoMessage = null
        val cleanEmail = emailInput.trim()
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            errorMessage = resetEmailPromptMsg
            return
        }
        isLoading = true
        scope.launch {
            try {
                Firebase.auth.sendPasswordResetEmail(cleanEmail).await()
                isLoading = false
                infoMessage = resetSentMsg
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                isLoading = false
                errorMessage = formatFirebaseAuthError(e, isHindi)
            }
        }
    }

    Scaffold(
        containerColor = ObsidianBlack
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(
                    Brush.verticalGradient(
                        listOf(ObsidianBlack, DeepNavy, ObsidianBlack)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = R.drawable.img_hero_brain,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.22f),
                contentScale = ContentScale.Crop
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 64.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                        .border(1.dp, GlassBorder, RoundedCornerShape(24.dp)),
                    shape = RoundedCornerShape(24.dp),
                    color = MidnightSurface.copy(alpha = 0.94f)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(NeonCyan.copy(alpha = 0.2f), ElectricPurple.copy(alpha = 0.25f))
                                    )
                                )
                                .border(1.dp, NeonCyan.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "Shivam AI Core",
                                tint = NeonCyan,
                                modifier = Modifier.size(30.dp)
                            )
                        }

                        Text(
                            text = "SHIVAM AI",
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "AUTONOMOUS MEDIA BRAIN",
                            style = MaterialTheme.typography.labelLarge,
                            color = NeonCyan
                        )

                        Text(
                            text = tr(
                                "Command center for autonomous YouTube, Instagram, and Facebook strategy, original video generation, compliance auditing, and monetization.",
                                "YouTube, Instagram और Facebook के लिए ऑटोनॉमस AI रणनीति, ओरिजिनल वीडियो जनरेशन, पॉलिसी जांच और कमाई कंट्रोल सेंटर।"
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(ObsidianBlack.copy(alpha = 0.6f))
                                .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = "Zero-trust security",
                                tint = StatusEmerald,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = tr(
                                    "Zero-Trust Owner Isolation • Android Keystore AES-256 Vault",
                                    "सुरक्षित ओनर आइसोलेशन • Android Keystore AES-256 वॉल्ट"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Auth provider tabs: Google | Phone OTP | Email
                        TabRow(
                            selectedTabIndex = activeTab.ordinal,
                            containerColor = ObsidianBlack.copy(alpha = 0.65f),
                            contentColor = NeonCyan,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                        ) {
                            Tab(
                                selected = activeTab == AuthMethodTab.GOOGLE,
                                onClick = {
                                    activeTabName = AuthMethodTab.GOOGLE.name
                                    errorMessage = null
                                    infoMessage = null
                                },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("auth_tab_google"),
                                text = {
                                    Text(
                                        text = tr("Google", "Google"),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                            Tab(
                                selected = activeTab == AuthMethodTab.PHONE,
                                onClick = {
                                    activeTabName = AuthMethodTab.PHONE.name
                                    errorMessage = null
                                    infoMessage = null
                                },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("auth_tab_phone"),
                                text = {
                                    Text(
                                        text = tr("Phone OTP", "फ़ोन OTP"),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                            Tab(
                                selected = activeTab == AuthMethodTab.EMAIL,
                                onClick = {
                                    activeTabName = AuthMethodTab.EMAIL.name
                                    errorMessage = null
                                    infoMessage = null
                                },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("auth_tab_email"),
                                text = {
                                    Text(
                                        text = tr("Email", "ईमेल"),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }

                        if (!infoMessage.isNullOrBlank()) {
                            Surface(
                                color = StatusEmerald.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = infoMessage.orEmpty(),
                                    color = StatusEmerald,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = errorMessage.orEmpty(),
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        when (activeTab) {
                            AuthMethodTab.GOOGLE -> {
                                Button(
                                    onClick = {
                                        autoSignInJob?.cancel()
                                        errorMessage = null
                                        infoMessage = null
                                        googleDiagnosticLog = ""
                                        isLoading = true
                                        onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = credentialManager,
                                            onAuthSuccess = {
                                                isLoading = false
                                                onAuthSuccess()
                                            },
                                            onAuthError = { msg ->
                                                isLoading = false
                                                errorMessage = msg
                                                showGoogleHelp = true
                                            },
                                            scope = scope,
                                            onAuthCancelled = { reason ->
                                                isLoading = false
                                                val detailSuffix = reason?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                                                errorMessage = if (isHindi) {
                                                    "अकाउंट चुनने के बाद Google साइन-इन पूरा नहीं हुआ$detailSuffix। यदि आपने ZIP/GitHub से नया APK बनाया है, तो नीचे दिख रही SHA-1 की Firebase Console में जोड़ें या 'ईमेल' टैब से तुरंत लॉगिन करें।"
                                                } else {
                                                    "Google Sign-In did not complete after picking an account$detailSuffix. For ZIP/GitHub builds, add the APK's SHA-1 below in Firebase Console or use the Email tab."
                                                }
                                                showGoogleHelp = true
                                            },
                                            isHindi = isHindi,
                                            onDiagnostic = { step ->
                                                googleDiagnosticLog = if (googleDiagnosticLog.isBlank()) step
                                                else "$googleDiagnosticLog\n$step"
                                            }
                                        )
                                    },
                                    enabled = !isLoading,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("google_sign_in_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NeonCyan,
                                        contentColor = ObsidianBlack
                                    )
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            color = ObsidianBlack,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.Security,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.size(8.dp))
                                        Text(
                                            text = tr("Sign in with Google", "Google से साइन इन करें"),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Text(
                                    text = tr(
                                        "Prefer OTP or Email? Switch tabs above to sign in with Phone OTP or Email/Password.",
                                        "यदि Google साइन-इन न खुले, तो ऊपर फ़ोन OTP या ईमेल विकल्प चुनें।"
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )

                                TextButton(
                                    onClick = { showGoogleHelp = !showGoogleHelp },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("google_auth_help_toggle")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                        contentDescription = null,
                                        tint = StatusAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(
                                        text = tr(
                                            "Google Sign-In returning to login? (SHA-1 & Logs)",
                                            "अकाउंट चुनने के बाद लॉगिन वापस आ रहा है? (SHA-1 व लॉग देखें)"
                                        ),
                                        color = StatusAmber
                                    )
                                }

                                AnimatedVisibility(visible = showGoogleHelp) {
                                    Surface(
                                        color = ObsidianBlack.copy(alpha = 0.78f),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                                            .testTag("google_auth_help_card")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = tr(
                                                    "Why Google Sign-In loops after picking an account:",
                                                    "अकाउंट चुनने के बाद Google लॉगिन क्यों रुकता है:"
                                                ),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = NeonCyan,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = tr(
                                                    "1. An APK built from a downloaded ZIP or GitHub uses a new debug keystore whose SHA-1 must be added to Firebase Console → Project Settings → Your app (${context.packageName}) so Google Play Services can issue a login token.\n2. Copy the SHA-1 & SHA-256 below, add them in Firebase Console, and download/use the updated google-services.json.\n3. Need instant access right now? Switch to the Email tab → Create Account (works without SHA-1).",
                                                    "1. ZIP डाउनलोड या GitHub से बने APK की debug keystore SHA-1 अलग होती है। अकाउंट चुनने के बाद Play Services तभी लॉगिन टोकन देता है जब यह SHA-1 Firebase Console → Project Settings → Your apps (${context.packageName}) में जुड़ी हो।\n2. नीचे से SHA-1 व SHA-256 कॉपी करके Firebase Console में जोड़ें।\n3. तुरंत ऐप खोलने के लिए ऊपर 'ईमेल' टैब → 'नया अकाउंट' से बिना SHA-1 के लॉगिन करें।"
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (googleDiagnosticLog.isNotBlank()) {
                                                Surface(
                                                    color = DeepNavy.copy(alpha = 0.75f),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = googleDiagnosticLog,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontFamily = FontFamily.Monospace,
                                                        color = StatusAmber,
                                                        modifier = Modifier.padding(10.dp)
                                                    )
                                                }
                                            }
                                            if (signingDigests != null) {
                                                val copiedShaMsg = tr(
                                                    "SHA-1 & SHA-256 copied to clipboard.",
                                                    "SHA-1 और SHA-256 क्लिपबोर्ड पर कॉपी हो गए हैं।"
                                                )
                                                Surface(
                                                    color = DeepNavy.copy(alpha = 0.7f),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(10.dp),
                                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Text(
                                                            text = "SHA-1: ${signingDigests.sha1}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontFamily = FontFamily.Monospace,
                                                            color = NeonCyan
                                                        )
                                                        Text(
                                                            text = "SHA-256: ${signingDigests.sha256}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontFamily = FontFamily.Monospace,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        TextButton(
                                                            onClick = {
                                                                clipboardManager.setText(
                                                                    AnnotatedString(
                                                                        "Package: ${context.packageName}\nSHA-1: ${signingDigests.sha1}\nSHA-256: ${signingDigests.sha256}"
                                                                    )
                                                                )
                                                                infoMessage = copiedShaMsg
                                                            },
                                                            modifier = Modifier.heightIn(min = 48.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Filled.ContentCopy,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(16.dp),
                                                                tint = StatusEmerald
                                                            )
                                                            Spacer(modifier = Modifier.size(6.dp))
                                                            Text(
                                                                text = tr("Copy SHA-1 & SHA-256", "SHA-1 व SHA-256 कॉपी करें"),
                                                                color = StatusEmerald
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            AuthMethodTab.PHONE -> {
                                OutlinedTextField(
                                    value = phoneInput,
                                    onValueChange = { phoneInput = it },
                                    label = { Text(tr("Mobile Number (+91 or 10 digits)", "मोबाइल नंबर (+91 या 10 अंक)")) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = NeonCyan)
                                    },
                                    singleLine = true,
                                    enabled = !isLoading,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier.fillMaxWidth().testTag("phone_number_input")
                                )

                                Button(
                                    onClick = { startPhoneVerification(forceResend = false) },
                                    enabled = !isLoading && phoneInput.isNotBlank(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("send_otp_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NeonCyan,
                                        contentColor = ObsidianBlack
                                    )
                                ) {
                                    if (isLoading && verificationId == null) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            color = ObsidianBlack,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Text(
                                            text = tr("Send OTP", "OTP भेजें"),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                AnimatedVisibility(visible = !verificationId.isNullOrBlank()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = otpInput,
                                            onValueChange = { input ->
                                                otpInput = input.filter { it.isDigit() }.take(6)
                                            },
                                            label = { Text(tr("6-Digit OTP Code", "6-अंकीय OTP कोड")) },
                                            singleLine = true,
                                            enabled = !isLoading,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.fillMaxWidth().testTag("otp_code_input")
                                        )
                                        Button(
                                            onClick = { verifyEnteredOtp() },
                                            enabled = !isLoading && otpInput.length >= 6,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp)
                                                .testTag("verify_otp_button"),
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = StatusEmerald,
                                                contentColor = ObsidianBlack
                                            )
                                        ) {
                                            if (isLoading) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(22.dp),
                                                    color = ObsidianBlack,
                                                    strokeWidth = 2.dp
                                                )
                                            } else {
                                                Text(
                                                    text = tr("Verify OTP & Sign In", "OTP सत्यापित करें"),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = { startPhoneVerification(forceResend = true) },
                                            enabled = !isLoading && resendSecondsRemaining == 0,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("resend_otp_button")
                                        ) {
                                            Text(
                                                text = if (resendSecondsRemaining > 0) {
                                                    tr("Resend OTP in ${resendSecondsRemaining}s", "${resendSecondsRemaining}s में दोबारा OTP भेजें")
                                                } else {
                                                    tr("Resend OTP", "OTP दोबारा भेजें")
                                                }
                                            )
                                        }
                                    }
                                }

                                TextButton(
                                    onClick = { showOtpHelp = !showOtpHelp },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("phone_otp_help_toggle")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                        contentDescription = null,
                                        tint = StatusAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(
                                        text = tr(
                                            "Why is OTP not arriving? (Setup & SHA Keys)",
                                            "OTP क्यों नहीं आ रहा? (सेटअप और SHA-1/SHA-256 देखें)"
                                        ),
                                        color = StatusAmber
                                    )
                                }

                                AnimatedVisibility(visible = showOtpHelp) {
                                    Surface(
                                        color = ObsidianBlack.copy(alpha = 0.78f),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                                            .testTag("phone_otp_help_card")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = tr(
                                                    "Firebase SMS OTP Checklist:",
                                                    "Firebase SMS OTP चेकलिस्ट:"
                                                ),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = NeonCyan,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = tr(
                                                    "1. Free Spark Plan blocks real SMS: Add your phone under Firebase Console → Phone → 'Phone numbers for testing' (e.g. +919876543210 → 123456), OR upgrade Firebase to the Blaze plan.\n2. Allow India (+91): Authentication → Settings → SMS region policy.\n3. Add BOTH SHA-1 & SHA-256 below in Firebase Console → Project Settings → Your app (${context.packageName}).\n4. Tip: The Email tab works immediately without SHA-1 or Blaze!",
                                                    "1. Firebase के फ़्री Spark प्लान पर असली SMS बंद हैं: फ़्री टेस्टिंग के लिए Firebase Console → Phone → 'Phone numbers for testing' में अपना नंबर + टेस्ट OTP (जैसे 123456) जोड़ें, या Blaze प्लान चालू करें।\n2. SMS Region Policy (Settings) में India (+91) Allow करें।\n3. नीचे दी गई SHA-1 और SHA-256 दोनों Firebase Console → Project Settings → Your apps (${context.packageName}) में जोड़ें।\n4. सुझाव: Email टैब बिना SHA-1 या Blaze के तुरंत काम करता है!"
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (signingDigests != null) {
                                                val copiedShaMsg = tr(
                                                    "SHA-1 & SHA-256 copied to clipboard.",
                                                    "SHA-1 और SHA-256 क्लिपबोर्ड पर कॉपी हो गए हैं।"
                                                )
                                                Surface(
                                                    color = DeepNavy.copy(alpha = 0.7f),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(10.dp),
                                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Text(
                                                            text = "SHA-1: ${signingDigests.sha1}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontFamily = FontFamily.Monospace,
                                                            color = NeonCyan
                                                        )
                                                        Text(
                                                            text = "SHA-256: ${signingDigests.sha256}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontFamily = FontFamily.Monospace,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        TextButton(
                                                            onClick = {
                                                                clipboardManager.setText(
                                                                    AnnotatedString(
                                                                        "Package: ${context.packageName}\nSHA-1: ${signingDigests.sha1}\nSHA-256: ${signingDigests.sha256}"
                                                                    )
                                                                )
                                                                infoMessage = copiedShaMsg
                                                            },
                                                            modifier = Modifier.heightIn(min = 48.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Filled.ContentCopy,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(16.dp),
                                                                tint = StatusEmerald
                                                            )
                                                            Spacer(modifier = Modifier.size(6.dp))
                                                            Text(
                                                                text = tr("Copy SHA-1 & SHA-256", "SHA-1 व SHA-256 कॉपी करें"),
                                                                color = StatusEmerald
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            AuthMethodTab.EMAIL -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = !isCreateEmailMode,
                                        onClick = {
                                            isCreateEmailMode = false
                                            errorMessage = null
                                            infoMessage = null
                                        },
                                        label = { Text(tr("Sign In", "साइन इन")) },
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("email_mode_signin"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = NeonCyan,
                                            selectedLabelColor = ObsidianBlack
                                        )
                                    )
                                    FilterChip(
                                        selected = isCreateEmailMode,
                                        onClick = {
                                            isCreateEmailMode = true
                                            errorMessage = null
                                            infoMessage = null
                                        },
                                        label = { Text(tr("Create Account", "नया अकाउंट")) },
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("email_mode_signup"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = NeonCyan,
                                            selectedLabelColor = ObsidianBlack
                                        )
                                    )
                                }

                                AnimatedVisibility(visible = isCreateEmailMode) {
                                    OutlinedTextField(
                                        value = displayNameInput,
                                        onValueChange = { displayNameInput = it },
                                        label = { Text(tr("Your Name (Optional)", "आपका नाम (वैकल्पिक)")) },
                                        singleLine = true,
                                        enabled = !isLoading,
                                        modifier = Modifier.fillMaxWidth().testTag("email_name_input")
                                    )
                                }

                                OutlinedTextField(
                                    value = emailInput,
                                    onValueChange = { emailInput = it },
                                    label = { Text(tr("Email Address", "ईमेल पता")) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Email, contentDescription = null, tint = NeonCyan)
                                    },
                                    singleLine = true,
                                    enabled = !isLoading,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    modifier = Modifier.fillMaxWidth().testTag("email_input")
                                )

                                OutlinedTextField(
                                    value = passwordInput,
                                    onValueChange = { passwordInput = it },
                                    label = { Text(tr("Password (min 6 chars)", "पासवर्ड (कम से कम 6 अक्षर)")) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Lock, contentDescription = null, tint = NeonCyan)
                                    },
                                    trailingIcon = {
                                        IconButton(onClick = { showPassword = !showPassword }) {
                                            Icon(
                                                imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                contentDescription = tr("Toggle password visibility", "पासवर्ड दिखाएँ/छुपाएँ")
                                            )
                                        }
                                    },
                                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    enabled = !isLoading,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    modifier = Modifier.fillMaxWidth().testTag("password_input")
                                )

                                Button(
                                    onClick = { submitEmailAuth() },
                                    enabled = !isLoading && emailInput.isNotBlank() && passwordInput.length >= 6,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("email_auth_submit_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NeonCyan,
                                        contentColor = ObsidianBlack
                                    )
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            color = ObsidianBlack,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Text(
                                            text = if (isCreateEmailMode) {
                                                tr("Create Account", "नया अकाउंट बनाएँ")
                                            } else {
                                                tr("Sign In with Email", "ईमेल से साइन इन करें")
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                if (!isCreateEmailMode) {
                                    TextButton(
                                        onClick = { sendPasswordReset() },
                                        enabled = !isLoading,
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("forgot_password_button")
                                    ) {
                                        Text(tr("Forgot Password?", "पासवर्ड भूल गए?"), color = NeonCyan)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            ) {
                CompactLanguageToggleButton(
                    current = uiLanguage,
                    onToggle = onToggleLanguage
                )
            }
        }
    }
}
