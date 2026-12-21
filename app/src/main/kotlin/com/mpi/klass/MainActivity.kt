package com.mpi.klass

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.content.FileProvider
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.lifecycleScope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.mpi.klass.theme.initThemeContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_TAG = "KlassAuth"
private const val UPDATE_TAG = "KlassUpdate"
private const val LATEST_RELEASE_URL = "https://rofiqmpi.github.io/Klass/version.json"

class MainActivity : ComponentActivity() {

    private lateinit var credentialManager: CredentialManager
    private var pendingUpdateRelease: RemoteReleaseInfo? = null
    private var updateUiState by mutableStateOf<InAppUpdateUiState>(InAppUpdateUiState.Hidden)
    private var updateDownloadJob: Job? = null
    private var lastAutoUpdateCheckAtMillis: Long = 0L
    private var isCheckingUpdate: Boolean = false
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* popup still shows if denied; notification simply won't post */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        KlassRuntimeConfig.recaptchaSiteKey = BuildConfig.RECAPTCHA_SITE_KEY.trim().trim('"').trim()
        KlassRuntimeConfig.firestoreDatabaseId = BuildConfig.FIRESTORE_DATABASE_ID.trim().trim('"').trim()
        KlassRuntimeConfig.appUpdateUrl = BuildConfig.APP_UPDATE_URL.trim().trim('"').trim()
        KlassRuntimeConfig.installedVersionName = currentInstalledVersionName()
        KlassRuntimeConfig.onManualCheckForUpdate = { checkForReleaseUpdate(manual = true) }
        // Three flavor apps (admin/teacher/student): this install's role
        // is fixed by the flavor, before any UI runs.
        KlassAppRole.fixedRole = UserRole.fromRaw(BuildConfig.APP_ROLE)

        initThemeContext(this)
        AppStrings.preloadCacheSync()
        applyAppLocale(this, AppLanguage.ENGLISH)
        installSplashScreen()
        enableEdgeToEdge()

        super.onCreate(savedInstanceState)
        // Passwordless email-link sign-in: if this launch came from the
        // emailed link (deep link to the continue URL), capture it so
        // common can complete sign-in via completeEmailLinkSignInIfPresent().
        EmailLinkDeepLinkStore.capture(this, intent?.dataString)
        configureAppCheck(this, intent)
        ensurePushNotificationChannels(this)

        credentialManager = CredentialManager.create(this)

        setContent {
            App(
                onLaunchGoogleSignIn = { callback ->
                    launchGoogleSignIn(callback)
                },
                onSignOutGoogle = {
                    signOutGoogle()
                },
                onCloseApp = { finish() },
            )
            InAppUpdateOverlay(
                state = updateUiState,
                onStartDownload = { release ->
                    clearReleasePromptCooldown()
                    beginUpdateInstall(release)
                },
                onOpenInstallSettings = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:$packageName"),
                            ),
                        )
                    }
                },
                onInstallNow = { release ->
                    launchCachedApkInstaller(release)
                },
                onLater = { release ->
                    // Snooze this version's popup for 24h (manual check ignores it).
                    getSharedPreferences("klass_update", Context.MODE_PRIVATE).edit()
                        .putString("dismissed_tag", release.version)
                        .putLong("dismissed_at", System.currentTimeMillis())
                        .apply()
                    updateUiState = InAppUpdateUiState.Hidden
                },
            )
        }
        requestNotificationPermissionIfNeeded()
        if (!BuildConfig.DEBUG) {
            checkForReleaseUpdate(manual = false)
        }
    }

    override fun onStart() {
        super.onStart()
        val shouldAutoCheck = !BuildConfig.DEBUG
        val now = System.currentTimeMillis()
        if (shouldAutoCheck &&
            updateUiState is InAppUpdateUiState.Hidden &&
            now - lastAutoUpdateCheckAtMillis > 30L * 60L * 1000L
        ) {
            checkForReleaseUpdate(manual = false)
        }
    }

    override fun onResume() {
        super.onResume()
        val release = pendingUpdateRelease
        if (release != null &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || packageManager.canRequestPackageInstalls())
        ) {
            pendingUpdateRelease = null
            downloadAndInstallUpdate(release)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Same capture as onCreate: tapping the sign-in link while the
        // app is already running delivers the link here (singleTop).
        EmailLinkDeepLinkStore.capture(this, intent.dataString)
        configureAppCheck(this, intent)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        val prefs = getSharedPreferences("klass_update", Context.MODE_PRIVATE)
        if (!granted && !prefs.getBoolean("notif_permission_asked", false)) {
            prefs.edit().putBoolean("notif_permission_asked", true).apply()
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun currentInstalledVersionCode(): Long {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION") packageManager.getPackageInfo(packageName, 0)
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION") info.versionCode.toLong()
        }
    }

    /** Flavor key for per-app APK URLs in version.json: admin/teacher/student. */
    private fun flavorKey(): String =
        packageName.substringAfterLast('.', "").lowercase().ifBlank { "admin" }

    private fun launchGoogleSignIn(
        callback: (email: String?, name: String?, photoUrl: String?, errorMsg: String?) -> Unit,
    ) {
        val clientId = try {
            // Generated by google-services plugin when the real
            // google-services.json (with web OAuth client) is present;
            // looked up by name so local builds without it still compile.
            val resId = resources.getIdentifier(
                "default_web_client_id", "string", packageName,
            )
            if (resId != 0) getString(resId).trim() else ""
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Missing R.string.default_web_client_id", e)
            ""
        }

        if (clientId.isBlank()) {
            callback(
                null,
                null,
                null,
                "Google Sign-In configuration missing: default_web_client_id not found",
            )
            return
        }

        val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInWithGoogleOption)
            .build()

        lifecycleScope.launch {
            try {
                val result = credentialManager.getCredential(
                    context = this@MainActivity,
                    request = request,
                )
                val credential = result.credential
                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                    val idToken = googleIdTokenCredential.idToken
                    val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)
                    val authResult = Firebase.auth.signInWithCredential(firebaseCredential).await()
                    val user = authResult.user ?: Firebase.auth.currentUser
                    val email = user?.email?.takeIf { it.isNotBlank() }
                        ?: googleIdTokenCredential.id.takeIf { it.contains("@") }
                    if (email.isNullOrBlank()) {
                        callback(null, null, null, "Google account email not returned")
                        return@launch
                    }
                    val name = user?.displayName?.takeIf { it.isNotBlank() }
                        ?: googleIdTokenCredential.displayName?.takeIf { it.isNotBlank() }
                        ?: email.substringBefore("@")
                    val photoUrl = user?.photoUrl?.toString()?.takeIf { it.isNotBlank() }
                        ?: googleIdTokenCredential.profilePictureUri?.toString()?.takeIf { it.isNotBlank() }
                    callback(email, name, photoUrl, null)
                } else {
                    Log.e(AUTH_TAG, "Unexpected credential type: ${credential.type}")
                    callback(null, null, null, "Unexpected credential type: ${credential.type}")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(AUTH_TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                callback(null, null, null, null)
            } catch (e: NoCredentialException) {
                Log.w(AUTH_TAG, "No Google credentials available: ${e.message}", e)
                val detail = e.localizedMessage?.trim()?.takeIf { it.isNotBlank() }
                val msg = if (detail != null) {
                    "Google সাইন-ইন পাওয়া যায়নি ($detail)। ফোনে Google অ্যাকাউন্ট লগইন আছে কিনা এবং Firebase Console-এ APK-এর SHA-1 ও Google Sign-In যুক্ত আছে কিনা যাচাই করুন।"
                } else {
                    "ডিভাইসে সক্রিয় Google অ্যাকাউন্ট পাওয়া যায়নি অথবা Firebase-এ এই APK-এর SHA-1 যুক্ত নেই।"
                }
                callback(null, null, null, msg)
            } catch (e: GoogleIdTokenParsingException) {
                Log.e(AUTH_TAG, "Failed to parse Google ID token", e)
                callback(null, null, null, e.localizedMessage ?: "Invalid Google ID token")
            } catch (e: GetCredentialException) {
                Log.e(AUTH_TAG, "Google Sign-In credential error: ${e.type} - ${e.message}", e)
                val detail = e.localizedMessage?.trim()?.takeIf { it.isNotBlank() } ?: e.type
                callback(
                    null,
                    null,
                    null,
                    "Google Credential ত্রুটি ($detail)। Firebase Project Settings-এ package 'com.klass.mpi'-এর SHA-1 এবং Google provider যাচাই করুন।",
                )
            } catch (e: FirebaseAuthException) {
                Log.e(AUTH_TAG, "FirebaseAuth error [${e.errorCode}]: ${e.message}", e)
                val msg = when (e.errorCode) {
                    "ERROR_OPERATION_NOT_ALLOWED" ->
                        "Firebase Console > Authentication > Sign-in method থেকে Google Sign-In চালু (Enable) করা নেই।"
                    "ERROR_INVALID_CREDENTIAL", "ERROR_INVALID_CUSTOM_TOKEN" ->
                        "Google ID টোকেন বা Web Client ID মিলছে না। Firebase Console থেকে নতুন google-services.json আপডেট করুন।"
                    else -> e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Firebase Auth ত্রুটি (${e.errorCode})"
                }
                callback(null, null, null, msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AUTH_TAG, "Firebase Google Sign-In failed", e)
                callback(
                    null,
                    null,
                    null,
                    e.localizedMessage ?: "Firebase সাইন-ইন ব্যর্থ হয়েছে".localized(AppLanguage.BENGALI),
                )
            }
        }
    }

    private fun signOutGoogle() {
        lifecycleScope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
                } finally {
                    try {
                        Firebase.auth.signOut()
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    private fun applyAppLocale(context: Context, language: AppLanguage) {
        val tag = if (language == AppLanguage.BENGALI) "bn-BD" else "en-US"
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = context.resources.configuration
        config.setLocale(locale)
        @Suppress("DEPRECATION")
        context.resources.updateConfiguration(config, context.resources.displayMetrics)
    }

    private fun parseReleaseJsonPayload(payload: String): RemoteReleaseInfo? {
        val json = org.json.JSONObject(payload)
        val tag = json.optString("tag_name")
            .ifBlank { json.optString("version") }
            .ifBlank { json.optString("versionName") }
            .ifBlank { json.optString("latest_version") }
            .ifBlank { json.optString("tag") }
            .trim()
        val notes = json.optString("notes")
            .ifBlank { json.optString("body") }
            .trim()
        val force = json.optBoolean("force", false) || json.optBoolean("mandatory", false)
        val remoteVersionCode = json.optLong("versionCode", json.optLong("version_code", 0L))
        val minSupported = json.optLong(
            "minSupportedVersionCode", json.optLong("min_supported_version_code", 0L),
        )
        val flavor = flavorKey()
        val flavorObj = json.optJSONObject("apps")?.optJSONObject(flavor)
        val flavorApkUrl = flavorObj?.optString("apkUrl").orEmpty()
            .ifBlank { flavorObj?.optString("apk_url").orEmpty() }
            .ifBlank { json.optString("apkUrl_${flavor}") }
            .ifBlank { json.optString("apk_url_${flavor}") }
            .trim()
        val flavorSha = flavorObj?.optString("sha256").orEmpty().trim().lowercase()
        val directApkUrl = json.optString("apk_url")
            .ifBlank { json.optString("download_url") }
            .ifBlank { json.optString("apkUrl") }
            .ifBlank { json.optString("downloadUrl") }
            .trim()
        val assetApkUrl = json.optJSONArray("assets")?.let { assets ->
            (0 until assets.length())
                .mapNotNull { assets.optJSONObject(it) }
                .firstOrNull { asset ->
                    val name = asset.optString("name")
                    name == "Klass-release.apk" || name.endsWith(".apk", ignoreCase = true)
                }
                ?.optString("browser_download_url")
                ?.trim()
        }.orEmpty()
        val genericUrl = KlassUpdateUtils.normalizeApkDownloadUrl(directApkUrl.ifBlank { assetApkUrl })
        // Generic feed APK is the old single app (com.klass.mpi); flavor apps
        // must not download it. Only a per-flavor URL is direct-installable.
        val finalUrl = KlassUpdateUtils.normalizeApkDownloadUrl(flavorApkUrl)
            .ifBlank { genericUrl }
        val apkSha256 = json.optString("sha256")
            .ifBlank { json.optString("apk_sha256") }
            .ifBlank { json.optString("apkSha256") }
            .trim().lowercase()
        return if (tag.isBlank() || finalUrl.isBlank()) {
            null
        } else {
            RemoteReleaseInfo(
                version = tag,
                apkUrl = finalUrl,
                notes = notes,
                force = force,
                apkSha256 = flavorSha.ifBlank { if (flavorApkUrl.isNotBlank()) apkSha256 else "" },
                versionCode = remoteVersionCode,
                mandatory = KlassUpdateUtils.isMandatoryUpdate(
                    currentInstalledVersionCode(), minSupported, force,
                ),
                directInstall = flavorApkUrl.isNotBlank(),
            )
        }
    }

    private fun fetchReleaseFromHttp(rawFeedUrl: String): RemoteReleaseInfo? {
        val feedUrl = KlassUpdateUtils.normalizeUpdateFeedUrl(rawFeedUrl)
        if (feedUrl.isBlank()) return null
        return try {
            val connection = (URL(feedUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github+json, application/json")
                setRequestProperty("User-Agent", "Klass-Android")
            }
            try {
                if (connection.responseCode !in 200..299) {
                    Log.w(UPDATE_TAG, "Release check HTTP ${connection.responseCode} for $feedUrl")
                    return null
                }
                val payload = connection.inputStream.bufferedReader().use { it.readText() }
                parseReleaseJsonPayload(payload)
            } finally {
                connection.disconnect()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(UPDATE_TAG, "Could not fetch release feed ($feedUrl): ${e.message}")
            null
        }
    }

    private data class FirestoreReleaseFetchResult(
        val release: RemoteReleaseInfo?,
        val explicitlyDisabled: Boolean = false,
    )

    private suspend fun fetchReleaseFromFirestoreConfig(): FirestoreReleaseFetchResult {
        for ((db, label) in FirestoreResolver.getFirestoreInstances()) {
            val result = kotlinx.coroutines.withTimeoutOrNull(4_500L) {
                try {
                    val doc = db.collection("config").document("app_update").get().await()
                    if (!doc.exists()) return@withTimeoutOrNull null
                    val enabled = doc.getBoolean("enabled") ?: true
                    if (!enabled) {
                        FirestoreResolver.markWorkingDatabase(label)
                        return@withTimeoutOrNull FirestoreReleaseFetchResult(null, explicitlyDisabled = true)
                    }
                    val flavorApk = doc.getString("apk_url_${flavorKey()}").orEmpty().trim()
                    val version = (doc.getString("latest_version")
                        ?: doc.getString("version")
                        ?: doc.getString("versionName")
                        ?: doc.getString("tag")
                        ?: doc.getString("tag_name")).orEmpty().trim()
                    val rawApkUrl = (doc.getString("apk_url")
                        ?: doc.getString("download_url")
                        ?: doc.getString("apkUrl")
                        ?: doc.getString("downloadUrl")).orEmpty().trim()
                    val apkUrl = KlassUpdateUtils.normalizeApkDownloadUrl(
                        flavorApk.ifBlank { rawApkUrl },
                    )
                    val notes = doc.getString("notes").orEmpty().trim()
                    val force = doc.getBoolean("force") ?: false
                    val apkSha256 = (doc.getString("sha256")
                        ?: doc.getString("apk_sha256")
                        ?: doc.getString("apkSha256")).orEmpty().trim().lowercase()
                    if (version.isNotBlank() && apkUrl.isNotBlank()) {
                        FirestoreResolver.markWorkingDatabase(label)
                        FirestoreReleaseFetchResult(
                            RemoteReleaseInfo(
                                version = version,
                                apkUrl = apkUrl,
                                notes = notes,
                                force = force,
                                apkSha256 = if (flavorApk.isNotBlank()) apkSha256 else "",
                                versionCode = doc.getLong("version_code")
                                    ?: doc.getLong("versionCode") ?: 0L,
                                mandatory = KlassUpdateUtils.isMandatoryUpdate(
                                    currentInstalledVersionCode(),
                                    doc.getLong("min_supported_version_code")
                                        ?: doc.getLong("minSupportedVersionCode") ?: 0L,
                                    force,
                                ),
                                directInstall = flavorApk.isNotBlank(),
                            ),
                            false,
                        )
                    } else {
                        null
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    null
                }
            }
            if (result != null) return result
        }
        return FirestoreReleaseFetchResult(null, explicitlyDisabled = false)
    }

    private fun currentInstalledVersionName(): String {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(packageName, android.content.pm.PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0)
        }
        return info.versionName.orEmpty()
    }

    private fun clearReleasePromptCooldown() {
        getSharedPreferences("klass_update", Context.MODE_PRIVATE)
            .edit()
            .remove("dismissed_tag")
            .remove("dismissed_at")
            .apply()
    }

    private fun checkForReleaseUpdate(manual: Boolean = false) {
        if (isCheckingUpdate) return
        isCheckingUpdate = true
        lastAutoUpdateCheckAtMillis = System.currentTimeMillis()
        if (manual) {
            showToast("Checking for updates...")
        }
        lifecycleScope.launch {
            try {
                val (firestoreResult, httpRelease) = withContext(Dispatchers.IO) {
                    val fsResult = fetchReleaseFromFirestoreConfig()
                    val customUrl = KlassRuntimeConfig.appUpdateUrl.trim()
                    val feedCandidate = if (customUrl.isNotBlank()) {
                        fetchReleaseFromHttp(customUrl)
                    } else {
                        fetchReleaseFromHttp(LATEST_RELEASE_URL)
                    }
                    fsResult to feedCandidate
                }

                if (!manual && firestoreResult.explicitlyDisabled) return@launch

                val fsRelease = firestoreResult.release
                val release = when {
                    fsRelease != null && httpRelease != null -> {
                        if (KlassUpdateUtils.compareSemanticVersions(fsRelease.version, httpRelease.version) >= 0) {
                            fsRelease
                        } else {
                            httpRelease
                        }
                    }
                    fsRelease != null -> fsRelease
                    else -> httpRelease
                }

                val installedVersion = currentInstalledVersionName()
                if (release == null) {
                    if (manual) {
                        showToast("No release or update feed found.")
                    }
                    return@launch
                }

                if (!KlassUpdateUtils.isUpdateAvailable(
                        currentInstalledVersionCode(), installedVersion,
                        release.versionCode, release.version,
                    )
                ) {
                    if (manual) {
                        showToast("You are already on the latest version (v$installedVersion).")
                    }
                    return@launch
                }

                // Android notification (once per version per day), tap opens app.
                val prefs = getSharedPreferences("klass_update", Context.MODE_PRIVATE)
                val notifiedTag = prefs.getString("notified_tag", "")
                val notifiedAt = prefs.getLong("notified_at", 0L)
                if (notifiedTag != release.version ||
                    System.currentTimeMillis() - notifiedAt > 24L * 60L * 60L * 1000L
                ) {
                    postSystemNotification(
                        context = this@MainActivity,
                        notificationId = 6301,
                        channelId = CHANNEL_ANNOUNCEMENTS,
                        title = "Klass update available",
                        body = "Version ${release.version} is ready. Open the app to update.",
                    )
                    prefs.edit()
                        .putString("notified_tag", release.version)
                        .putLong("notified_at", System.currentTimeMillis())
                        .apply()
                }

                if (!manual && !release.mandatory) {
                    val dismissedTag = prefs.getString("dismissed_tag", "")
                    val dismissedAt = prefs.getLong("dismissed_at", 0L)
                    if (dismissedTag == release.version &&
                        System.currentTimeMillis() - dismissedAt < 24L * 60L * 60L * 1000L
                    ) {
                        return@launch
                    }
                }

                if (manual || updateUiState is InAppUpdateUiState.Hidden) {
                    updateUiState = InAppUpdateUiState.Available(
                        release = release,
                        installedVersion = installedVersion,
                    )
                }
            } finally {
                isCheckingUpdate = false
            }
        }
    }

    private fun beginUpdateInstall(release: RemoteReleaseInfo) {
        if (!release.directInstall) {
            // No per-flavor APK in feed yet: open release page, never
            // download the old single-app APK into a flavor app.
            updateUiState = InAppUpdateUiState.Hidden
            runCatching {
                startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://github.com/rofiqmpi/Klass/releases/latest"),
                    ),
                )
            }
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
            pendingUpdateRelease = release
            updateUiState = InAppUpdateUiState.PermissionRequired(release)
            return
        }
        downloadAndInstallUpdate(release)
    }

    private fun cachedApkFileFor(release: RemoteReleaseInfo): File {
        val directory = File(cacheDir, "updates")
        if (!directory.exists()) directory.mkdirs()
        val safeVersion = release.version.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(directory, "Klass-release-$safeVersion.apk")
    }

    private fun isValidApkFile(file: File): Boolean {
        if (!file.exists() || file.length() < 64_000L) return false
        return try {
            FileInputStream(file).use { fis ->
                val b0 = fis.read()
                val b1 = fis.read()
                b0 == 0x50 && b1 == 0x4B // 'P', 'K' ZIP/APK signature
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    private fun fileSha256Hex(file: File): String? = try {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    } catch (_: Exception) {
        null
    }

    @Suppress("DEPRECATION")
    private fun signingCertDigests(info: PackageInfo?, includeHistory: Boolean): Set<String> {
        if (info == null) return emptySet()
        val certs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo ?: return emptySet()
            val current = signingInfo.apkContentsSigners?.toList().orEmpty()
            val history = if (includeHistory) {
                signingInfo.signingCertificateHistory?.toList().orEmpty()
            } else {
                emptyList()
            }
            current + history
        } else {
            info.signatures?.toList().orEmpty()
        }
        return certs.map { sha256Hex(it.toByteArray()) }.toSet()
    }

    /**
     * Self-update gate (REQUEST_INSTALL_PACKAGES risk): an APK is only
     * handed to the installer when it is this app's package, a newer
     * version than installed, signed with the installed app's signing
     * certificate, and — when the feed/config provides one — matches
     * the published SHA-256 exactly. Anything else is rejected and the
     * file deleted, even if the update feed itself was tampered with.
     */
    private fun verifyApkForInstall(file: File, release: RemoteReleaseInfo): String? {
        if (!isValidApkFile(file)) return "Downloaded file is not a valid APK."

        val expectedSha = release.apkSha256.trim().lowercase()
        if (expectedSha.isNotEmpty()) {
            if (!expectedSha.matches(Regex("[0-9a-f]{64}"))) {
                return "Update feed provided an invalid APK checksum."
            }
            if (fileSha256Hex(file) != expectedSha) {
                return "Update APK checksum mismatch. Install blocked."
            }
        }

        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val archiveInfo = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageArchiveInfo(
                    file.absolutePath,
                    PackageManager.PackageInfoFlags.of(flags.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageArchiveInfo(file.absolutePath, flags)
            }
        } catch (_: Exception) {
            null
        } ?: return "Could not read the update APK package information."

        if (archiveInfo.packageName != packageName) {
            return "Update APK package does not match this app. Install blocked."
        }
        val archiveVersion = archiveInfo.versionName.orEmpty()
        if (archiveVersion.isBlank() ||
            KlassUpdateUtils.compareSemanticVersions(archiveVersion, currentInstalledVersionName()) <= 0
        ) {
            return "Update APK is not a newer version. Install blocked."
        }
        if (KlassUpdateUtils.compareSemanticVersions(archiveVersion, release.version) != 0) {
            return "Update APK version does not match the update feed. Install blocked."
        }

        val installedInfo = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(flags.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, flags)
            }
        } catch (_: Exception) {
            null
        }
        val installedDigests = signingCertDigests(installedInfo, includeHistory = true)
        val archiveDigests = signingCertDigests(archiveInfo, includeHistory = false)
        if (installedDigests.isEmpty() || archiveDigests.isEmpty() ||
            !installedDigests.containsAll(archiveDigests)
        ) {
            return "Update APK signing certificate does not match this app. Install blocked."
        }
        return null
    }

    private fun downloadAndInstallUpdate(release: RemoteReleaseInfo) {
        val cachedApk = cachedApkFileFor(release)
        if (isValidApkFile(cachedApk)) {
            if (verifyApkForInstall(cachedApk, release) == null) {
                updateUiState = InAppUpdateUiState.ReadyToInstall(release)
                launchApkFileInstaller(cachedApk, release)
                return
            }
            // Stale/tampered cache: never install it; download fresh.
            cachedApk.delete()
        }

        updateDownloadJob?.cancel()
        updateUiState = InAppUpdateUiState.Downloading(
            release = release,
            downloadedBytes = 0L,
            totalBytes = -1L,
        )

        updateDownloadJob = lifecycleScope.launch {
            val tmpFile = File(cachedApk.parentFile, "${cachedApk.name}.tmp")
            try {
                val apk = withContext(Dispatchers.IO) {
                    var currentUrl = KlassUpdateUtils.normalizeApkDownloadUrl(release.apkUrl)
                    if (!currentUrl.startsWith("https://", ignoreCase = true)) {
                        error("Update APK URL must use HTTPS. Install blocked.")
                    }
                    var redirects = 0
                    var activeConnection: HttpURLConnection? = null
                    while (redirects < 6) {
                        val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                            connectTimeout = 15_000
                            readTimeout = 45_000
                            instanceFollowRedirects = false
                            requestMethod = "GET"
                            setRequestProperty("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
                            setRequestProperty("User-Agent", "Klass-Android")
                        }
                        val code = conn.responseCode
                        if (code in listOf(301, 302, 303, 307, 308)) {
                            val location = conn.getHeaderField("Location").orEmpty()
                            conn.disconnect()
                            if (location.isBlank()) error("Empty redirect location")
                            currentUrl = URL(URL(currentUrl), location).toString()
                            if (!currentUrl.startsWith("https://", ignoreCase = true)) {
                                error("Update APK redirect must use HTTPS. Install blocked.")
                            }
                            redirects++
                            continue
                        }
                        activeConnection = conn
                        break
                    }

                    val connection = activeConnection ?: error("Too many redirects while downloading update")
                    try {
                        val responseCode = connection.responseCode
                        if (responseCode !in 200..299) {
                            if (responseCode == 401 || responseCode == 403 || responseCode == 404) {
                                error("Update APK unreachable (HTTP $responseCode). Public release URL required.")
                            }
                            error("HTTP $responseCode")
                        }
                        val totalBytes = connection.contentLengthLong
                        val directory = cachedApk.parentFile ?: File(cacheDir, "updates")
                        if (!directory.exists() && !directory.mkdirs()) {
                            error("Could not create update cache directory")
                        }
                        // Remove older cached APKs so cache stays compact
                        directory.listFiles()?.forEach { oldFile ->
                            if (oldFile.name != cachedApk.name && oldFile.name != tmpFile.name) {
                                oldFile.delete()
                            }
                        }

                        if (tmpFile.exists()) tmpFile.delete()
                        connection.inputStream.use { input ->
                            FileOutputStream(tmpFile).use { output ->
                                val buffer = ByteArray(16 * 1024)
                                var downloaded = 0L
                                var lastUiEmitAt = 0L
                                while (true) {
                                    val read = input.read(buffer)
                                    if (read == -1) break
                                    output.write(buffer, 0, read)
                                    downloaded += read
                                    val now = System.currentTimeMillis()
                                    if (now - lastUiEmitAt >= 80L) {
                                        lastUiEmitAt = now
                                        withContext(Dispatchers.Main) {
                                            updateUiState = InAppUpdateUiState.Downloading(
                                                release = release,
                                                downloadedBytes = downloaded,
                                                totalBytes = totalBytes,
                                            )
                                        }
                                    }
                                }
                                output.flush()
                            }
                        }
                        if (!isValidApkFile(tmpFile)) {
                            tmpFile.delete()
                            error("Invalid APK payload (the link did not return a direct APK binary).")
                        }
                        val verifyError = verifyApkForInstall(tmpFile, release)
                        if (verifyError != null) {
                            tmpFile.delete()
                            error(verifyError)
                        }
                        if (cachedApk.exists()) cachedApk.delete()
                        if (!tmpFile.renameTo(cachedApk)) {
                            tmpFile.copyTo(cachedApk, overwrite = true)
                            tmpFile.delete()
                        }
                        cachedApk
                    } finally {
                        connection.disconnect()
                    }
                }
                updateUiState = InAppUpdateUiState.ReadyToInstall(release)
                launchApkFileInstaller(apk, release)
            } catch (e: CancellationException) {
                tmpFile.delete()
                throw e
            } catch (e: Exception) {
                tmpFile.delete()
                Log.e(UPDATE_TAG, "Failed to download or open the update APK", e)
                clearReleasePromptCooldown()
                updateUiState = InAppUpdateUiState.Error(
                    release = release,
                    message = e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Check your internet or download URL and try again.",
                )
            }
        }
    }

    private fun launchCachedApkInstaller(release: RemoteReleaseInfo) {
        val file = cachedApkFileFor(release)
        if (isValidApkFile(file) && verifyApkForInstall(file, release) == null) {
            launchApkFileInstaller(file, release)
        } else {
            if (file.exists()) file.delete()
            downloadAndInstallUpdate(release)
        }
    }

    private fun launchApkFileInstaller(apk: File, release: RemoteReleaseInfo) {
        // Final gate: re-verify immediately before handing to installer.
        val verifyError = verifyApkForInstall(apk, release)
        if (verifyError != null) {
            apk.delete()
            updateUiState = InAppUpdateUiState.Error(release = release, message = verifyError)
            return
        }
        val apkUri = FileProvider.getUriForFile(
            this@MainActivity,
            "$packageName.fileprovider",
            apk,
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(installIntent)
    }
}

private const val APPCHECK_TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val TOKEN_STORE_PREFIX = "com.google.firebase.appcheck.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val LEGACY_POISONED_DEBUG_SECRET = "b81a2f64-9d18-4e5c-a352-78d91f42e316"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        if (BuildConfig.DEBUG) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val prefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE,
            )
            val tokenStorePrefs = context.getSharedPreferences(
                "$TOKEN_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE,
            )
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()
            val existing = prefs.getString(DEBUG_SECRET_KEY, null)
            if (!debugToken.isNullOrEmpty()) {
                if (existing != debugToken) {
                    prefs.edit()
                        .putString(DEBUG_SECRET_KEY, debugToken)
                        .commit()
                    tokenStorePrefs.edit().clear().commit()
                    Log.d(APPCHECK_TAG, "App Check debug secret updated cleanly.")
                } else {
                    Log.d(APPCHECK_TAG, "App Check debug secret already configured.")
                }
            } else {
                if (existing == LEGACY_POISONED_DEBUG_SECRET) {
                    prefs.edit().remove(DEBUG_SECRET_KEY).commit()
                    tokenStorePrefs.edit().clear().commit()
                    Log.w(APPCHECK_TAG, "Cleared legacy hardcoded App Check debug secret.")
                } else {
                    Log.w(APPCHECK_TAG, "No debug token found in Intent extra.")
                }
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance(),
            )
            Log.d(APPCHECK_TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            val projectId = runCatching { FirebaseApp.getInstance().options.projectId?.trim().orEmpty() }.getOrDefault("")
            val secretSiteKey = KlassRuntimeConfig.recaptchaSiteKey.trim()
            val resourceSiteKey = if (projectId.isEmpty() || projectId == AI_STUDIO_FIREBASE_PROJECT_ID) {
                val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
                if (resId != 0) context.getString(resId).trim() else ""
            } else {
                ""
            }
            val siteKey = secretSiteKey.ifBlank { resourceSiteKey }
            if (siteKey.isNotBlank()) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey),
                )
                Log.d(APPCHECK_TAG, "RecaptchaAppCheckProviderFactory installed.")
            } else {
                Log.w(APPCHECK_TAG, "No matching RECAPTCHA_SITE_KEY configured for project '$projectId'; skipping Recaptcha provider.")
            }
        }
    } catch (e: Exception) {
        Log.e(APPCHECK_TAG, "Failed to initialize Firebase App Check", e)
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
