package com.together.newverse.android

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.together.newverse.util.initializeImageLoader
import com.together.newverse.domain.repository.AuthRepository
import com.together.newverse.ui.navigation.AppScaffold
import com.together.newverse.ui.navigation.NavRoutes
import com.together.newverse.ui.navigation.PlatformAction
import com.together.newverse.ui.state.BuyAppViewModel
import com.together.newverse.ui.state.SnackbarType
import com.together.newverse.ui.state.BuyMessagingAction
import com.together.newverse.ui.state.BuyNavigationAction
import com.together.newverse.ui.state.BuySellerAction
import com.together.newverse.ui.state.BuyUiAction
import com.together.newverse.ui.theme.NewverseTheme
import com.together.newverse.util.GoogleSignInHelper
import com.together.newverse.util.ImagePicker
import com.together.newverse.util.LocalImagePicker
import com.together.newverse.util.NetworkConnectivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.google.firebase.auth.FirebaseAuth
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import org.koin.android.ext.android.inject
import org.koin.compose.viewmodel.koinViewModel
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import android.Manifest
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.net.toUri

/**
 * Buy flavor MainActivity
 *
 * Entry point for the buyer/customer app flavor.
 * Uses BuyAppViewModel for state management.
 */
class BuyMainActivity : ComponentActivity() {

    private val authRepository: AuthRepository by inject()

    // Generated per build type by the google-services plugin from the variant's
    // google-services.json, so it follows the Firebase project this build talks to.
    // Hardcoding it pinned release builds to the development OAuth client, and
    // Google Sign-In then failed with "Failed to record the consent".
    private val webClientId by lazy { getString(R.string.default_web_client_id) }

    // ImagePicker must be initialized before activity is started
    private lateinit var imagePicker: ImagePicker

    /**
     * POST_NOTIFICATIONS, needed from Android 13 on before the order reminder can be
     * shown. A denial is not an error here: the reminder settings already tell the buyer
     * that notifications are off for the app.
     */
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            Log.d("BuyMainActivity", "POST_NOTIFICATIONS granted=$granted")
        }

    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Before anything resolves a repository (debug builds only).
        selectBackendFromLaunch()
        startBrandSync()

        // Milestone 1: phones stay portrait-only; tablets (sw600dp+) may rotate freely
        if (resources.configuration.smallestScreenWidthDp < 600) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }

        // Diagnostic: check native Firebase Auth state BEFORE anything else
        val nativeAuth = FirebaseAuth.getInstance()
        val nativeUser = nativeAuth.currentUser
        Log.d("BuyMainActivity", "[NV_DIAG] Native FirebaseAuth.currentUser = ${nativeUser?.uid ?: "null"} (isAnonymous=${nativeUser?.isAnonymous})")
        Log.d("BuyMainActivity", "[NV_DIAG] Native FirebaseAuth instance = $nativeAuth")

        // Add persistent native auth listener to track ALL auth state changes
        nativeAuth.addAuthStateListener { auth ->
            val user = auth.currentUser
            Log.d("BuyMainActivity", "[NV_DIAG_LISTENER] Native AuthStateListener fired: uid=${user?.uid ?: "null"} isAnonymous=${user?.isAnonymous} providers=${user?.providerData?.map { it.providerId }}")
        }

        setTheme(R.style.AppTheme)

        // Configure Coil ImageLoader with caching
        setupImageLoader()

        // Create ImagePicker BEFORE setContent (required by Activity Result API)
        imagePicker = ImagePicker(this)

        // Transparent, not coloured: Window.setNavigationBarColor is a no-op for
        // apps targeting SDK 35+, so the only portable way to own those strips
        // is to let the app's own bars paint behind them.
        //
        // The light/dark icon choice here is only the opening value for the
        // first frame. What is behind each bar differs per screen — brown on a
        // tab screen, the page itself on a detail or login screen — so the
        // scaffold corrects it through SystemBarIcons as each screen composes.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        // Otherwise the system lays a translucent scrim over the transparent
        // navigation bar, which is what put a near-white strip under the bottom
        // bar in the light theme.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            NewverseTheme {
                // Provide ImagePicker to entire app via CompositionLocal
                CompositionLocalProvider(LocalImagePicker provides imagePicker) {
                    // Kit test tags (`Component/id/part`) as resource ids, so Maestro and
                    // UI Automator find them on Android by the same names as on iOS.
                    Box(Modifier.semantics { testTagsAsResourceId = true }) {
                        AppScaffoldWithGoogleSignIn()
                    }
                }
            }
        }

        // Handle deep link if app was launched via one
        handleDeepLink(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme != "newverse") return

        val viewModel: BuyAppViewModel by inject()

        when (uri.host) {
            "connect" -> {
                // New format: newverse://connect?seller={sellerId}&token={buyerToken}
                val sellerParam = uri.getQueryParameter("seller")
                val tokenParam = uri.getQueryParameter("token")
                // Legacy format: newverse://connect?sellerId={sellerId}&inviteId=...
                val sellerIdParam = uri.getQueryParameter("sellerId")
                val inviteId = uri.getQueryParameter("inviteId")
                val expiresStr = uri.getQueryParameter("expires")

                when {
                    !sellerParam.isNullOrBlank() && !tokenParam.isNullOrBlank() -> {
                        Log.d("BuyMainActivity", "Deep link received: token connect seller=$sellerParam token=$tokenParam")
                        viewModel.dispatch(BuySellerAction.ConnectWithToken(sellerParam, tokenParam))
                    }
                    !sellerIdParam.isNullOrBlank() && !inviteId.isNullOrBlank() && !expiresStr.isNullOrBlank() -> {
                        val expiresAt = expiresStr.toLongOrNull() ?: 0L
                        Log.d("BuyMainActivity", "Deep link received: invitation $inviteId for seller $sellerIdParam (expires: $expiresAt)")
                        viewModel.dispatch(BuySellerAction.ConnectWithInvitation(sellerIdParam, inviteId, expiresAt))
                    }
                    !sellerIdParam.isNullOrBlank() -> {
                        Log.d("BuyMainActivity", "Deep link with bare seller ID ignored: $sellerIdParam")
                    }
                    !sellerParam.isNullOrBlank() -> {
                        Log.d("BuyMainActivity", "Deep link with bare seller ID ignored: $sellerParam")
                    }
                }
            }
            "contact" -> {
                val buyerId = uri.getQueryParameter("buyerId")
                val name = uri.getQueryParameter("name") ?: ""
                if (!buyerId.isNullOrBlank()) {
                    Log.d("BuyMainActivity", "Deep link received: add buyer contact $buyerId ($name)")
                    viewModel.dispatch(BuyMessagingAction.AddBuyerContact(buyerId, name))
                }
            }
        }
    }

    private fun launchQrScanner(viewModel: BuyAppViewModel) {
        val scanner = GmsBarcodeScanning.getClient(this)
        scanner.startScan()
            .addOnSuccessListener { barcode ->
                val rawValue = barcode.rawValue ?: return@addOnSuccessListener
                Log.d("BuyMainActivity", "QR scanned: $rawValue")

                // Try to parse as deep link
                val uri = rawValue.toUri()
                if (uri.scheme == "newverse" && uri.host == "connect") {
                    val sellerParam = uri.getQueryParameter("seller")
                    val tokenParam = uri.getQueryParameter("token")
                    val sellerIdParam = uri.getQueryParameter("sellerId")
                    val inviteId = uri.getQueryParameter("inviteId")
                    val expiresStr = uri.getQueryParameter("expires")

                    when {
                        !sellerParam.isNullOrBlank() && !tokenParam.isNullOrBlank() -> {
                            Log.d("BuyMainActivity", "QR: token connect seller=$sellerParam token=$tokenParam")
                            viewModel.dispatch(BuySellerAction.ConnectWithToken(sellerParam, tokenParam))
                        }
                        !sellerIdParam.isNullOrBlank() && !inviteId.isNullOrBlank() && !expiresStr.isNullOrBlank() -> {
                            val expiresAt = expiresStr.toLongOrNull() ?: 0L
                            Log.d("BuyMainActivity", "QR: invitation $inviteId for seller $sellerIdParam")
                            viewModel.dispatch(BuySellerAction.ConnectWithInvitation(sellerIdParam, inviteId, expiresAt))
                        }
                        !sellerIdParam.isNullOrBlank() -> Log.d("BuyMainActivity", "QR with bare seller ID ignored: $sellerIdParam")
                        !sellerParam.isNullOrBlank() -> Log.d("BuyMainActivity", "QR with bare seller ID ignored: $sellerParam")
                    }
                } else if ((uri.scheme == "https" || uri.scheme == "http") && uri.host == "cutthecrap.link" && uri.path == "/connect") {
                    val sellerParam = uri.getQueryParameter("seller")
                    val tokenParam = uri.getQueryParameter("token")
                    if (!sellerParam.isNullOrBlank() && !tokenParam.isNullOrBlank()) {
                        Log.d("BuyMainActivity", "QR: HTTPS buyer link seller=$sellerParam token=$tokenParam")
                        viewModel.dispatch(BuySellerAction.ConnectWithToken(sellerParam, tokenParam))
                    } else {
                        Log.d("BuyMainActivity", "QR: HTTPS link missing seller/token: $rawValue")
                    }
                } else if (uri.scheme == "newverse" && uri.host == "contact") {
                    val buyerId = uri.getQueryParameter("buyerId")
                    val name = uri.getQueryParameter("name") ?: ""
                    if (!buyerId.isNullOrBlank()) {
                        Log.d("BuyMainActivity", "QR: add buyer contact $buyerId ($name)")
                        viewModel.dispatch(BuyMessagingAction.AddBuyerContact(buyerId, name))
                    }
                } else {
                    // Unknown QR format — ignore
                    Log.d("BuyMainActivity", "QR with unrecognized format ignored: $rawValue")
                }
            }
            .addOnFailureListener { e ->
                Log.e("BuyMainActivity", "QR scan failed: ${e.message}", e)
                viewModel.dispatch(BuyUiAction.ShowSnackbar(
                    message = "QR scan failed: ${e.message}",
                    type = SnackbarType.ERROR
                ))
            }
    }

    /**
     * Configure Coil ImageLoader with disk and memory caching
     * Uses shared multiplatform configuration
     */
    private fun setupImageLoader() {
        initializeImageLoader(this)
    }

    @Composable
    private fun AppScaffoldWithGoogleSignIn() {
        val context = LocalContext.current
        // Keep GoogleSignInHelper stable across recompositions using remember
        val googleSignInHelper = remember {
            Log.d("BuyMainActivity", "📱 Creating GoogleSignInHelper instance")
            GoogleSignInHelper(context, webClientId)
        }
        val viewModel = koinViewModel<BuyAppViewModel>()

        // Register for Google Sign-In activity result
        val googleSignInLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode == RESULT_OK) {
                Log.d("BuyMainActivity", "Google Sign-In result received")

                // Handle the sign-in result
                googleSignInHelper.handleSignInResult(result.data)
                    .onSuccess { idToken ->
                        Log.d("BuyMainActivity", "Got ID token, signing in to Firebase...")

                        // Sign in to Firebase with the ID token
                        CoroutineScope(Dispatchers.Main).launch {
                            authRepository.signInWithGoogle(idToken)
                                .onSuccess { userId ->
                                    Log.d("BuyMainActivity", "Successfully signed in with Google: $userId")

                                    // Diagnostic: check if native Firebase also has the user now
                                    val nativeUserAfterSignIn = FirebaseAuth.getInstance().currentUser
                                    Log.d("BuyMainActivity", "[NV_DIAG] After Google sign-in: native currentUser = ${nativeUserAfterSignIn?.uid ?: "null"} (provider: ${nativeUserAfterSignIn?.providerData?.map { it.providerId }})")

                                    // Show success message
                                    viewModel.dispatch(BuyUiAction.ShowSnackbar(
                                        message = "Signed in successfully",
                                        type = SnackbarType.SUCCESS
                                    ))

                                    // Navigate to home after short delay
                                    delay(500)
                                    viewModel.dispatch(BuyNavigationAction.NavigateTo(NavRoutes.Home))
                                }
                                .onFailure { error ->
                                    Log.e("BuyMainActivity", "❌ Failed to sign in with Google: ${error.message}")

                                    // Strategy 2: Clear the cached account on failure
                                    // This ensures that on retry, the account picker appears fresh
                                    try {
                                        Log.d("BuyMainActivity", "🗑️ Clearing cached Google account after sign-in failure")
                                        googleSignInHelper.clearCachedAccount()
                                        Log.d("BuyMainActivity", "✅ Google account cache cleared")
                                    } catch (e: Exception) {
                                        Log.e("BuyMainActivity", "Failed to clear Google account: ${e.message}", e)
                                    }

                                    // Parse error message for user-friendly display
                                    val errorMessage = when {
                                        error.message?.contains("Network", true) == true ||
                                        error.message?.contains("Unable to resolve host", true) == true ||
                                        error.message?.contains("No address associated", true) == true ||
                                        error.message?.contains("failed to connect", true) == true ||
                                        error.message?.contains("timeout", true) == true ||
                                        error.message?.contains("UnknownHostException", true) == true ||
                                        error.message?.contains("NETWORK", true) == true ->
                                            "Keine Internetverbindung. Bitte prüfe deine Netzwerkverbindung."
                                        else -> "Sign in failed: ${error.message}"
                                    }

                                    // Set auth error state to show in LoginScreen error card
                                    viewModel.dispatch(BuyUiAction.SetAuthError(errorMessage))

                                    // Also show snackbar for redundancy
                                    viewModel.dispatch(BuyUiAction.ShowSnackbar(
                                        message = errorMessage,
                                        type = SnackbarType.ERROR
                                    ))
                                }
                        }
                    }
                    .onFailure { error ->
                        Log.e("BuyMainActivity", "Failed to get ID token: ${error.message}")

                        // Show error message
                        viewModel.dispatch(BuyUiAction.ShowSnackbar(
                            message = "Failed to get ID token: ${error.message}",
                            type = SnackbarType.ERROR
                        ))
                    }
            } else {
                Log.d("BuyMainActivity", "Google Sign-In cancelled or failed: ${result.resultCode}")
            }
        }

        // Pass the platform action handler to AppScaffold
        AppScaffold(
            onPlatformAction = { action ->
                when (action) {
                    is PlatformAction.GoogleSignIn -> {
                        Log.d("BuyMainActivity", "Handling GoogleSignIn action")

                        // Strategy 1: Check internet before showing account picker
                        val isConnected = NetworkConnectivity.isConnected(context)
                        Log.d("BuyMainActivity", "🌐 NetworkConnectivity.isConnected() = $isConnected")

                        if (!isConnected) {
                            Log.d("BuyMainActivity", "❌ No internet connection - failing early")
                            val errorMessage = "Keine Internetverbindung. Bitte prüfe deine Netzwerkverbindung."
                            viewModel.dispatch(BuyUiAction.SetAuthError(errorMessage))
                            viewModel.dispatch(BuyUiAction.ShowSnackbar(
                                message = errorMessage,
                                type = SnackbarType.ERROR
                            ))
                        } else {
                            try {
                                Log.d("BuyMainActivity", "✅ Internet connected - launching Google Sign-In")
                                val signInIntent = googleSignInHelper.getSignInIntent()
                                googleSignInLauncher.launch(signInIntent)
                            } catch (e: Exception) {
                                Log.e("BuyMainActivity", "Exception launching Google Sign-In: ${e.message}", e)
                            }
                        }
                    }
                    is PlatformAction.GoogleSignOut -> {
                        try {
                            Log.d("BuyMainActivity", "Handling GoogleSignOut action")
                            googleSignInHelper.signOut()
                            Log.d("BuyMainActivity", "Google Sign-Out completed")
                        } catch (e: Exception) {
                            Log.e("BuyMainActivity", "Exception during Google Sign-Out: ${e.message}", e)
                        }
                    }
                    is PlatformAction.TwitterSignIn -> {
                        Log.d("BuyMainActivity", "Handling TwitterSignIn action")
                        // TODO: Implement Twitter sign-in
                    }
                    is PlatformAction.AppleSignIn -> {
                        Log.d("BuyMainActivity", "AppleSignIn action ignored on Android")
                        // Apple Sign-In is only available on iOS
                    }
                    is PlatformAction.ScanQrCode -> {
                        Log.d("BuyMainActivity", "Handling ScanQrCode action")
                        launchQrScanner(viewModel)
                    }
                    is PlatformAction.RequestNotificationPermission -> {
                        Log.d("BuyMainActivity", "Handling RequestNotificationPermission action")
                        requestNotificationPermission()
                    }
                    is PlatformAction.ShareText -> {
                        Log.d("BuyMainActivity", "Handling ShareText action")
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, action.text)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, null))
                    }
                }
            }
        )
    }

    /**
     * Ask for notification permission, but only when it is actually needed and could
     * succeed. Below Android 13 the permission is granted at install time, and once the
     * buyer has denied it the system stops showing the prompt — pointing them at the app
     * settings is then the only honest option, which the profile screen already does.
     */
    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) return
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

}

