 package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import com.example.data.*
import com.example.ui.*
import com.example.ui.theme.*
import java.util.Locale
import kotlinx.coroutines.launch

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.graphics.vector.path

// Firebase and Google Sign-In Imports
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider

// Custom high-fidelity 4-color Google vector logo built via native vectors
val GoogleIcon: ImageVector
    get() = ImageVector.Builder(
        name = "Google",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Blue section path
        path(fill = SolidColor(Color(0xFF4285F4))) {
            moveTo(23.49f, 12.27f)
            curveTo(23.49f, 11.48f, 23.42f, 10.73f, 23.3f, 10f)
            horizontalLineTo(12f)
            verticalLineTo(14.51f)
            horizontalLineTo(18.47f)
            curveTo(18.18f, 15.99f, 17.34f, 17.24f, 16.08f, 18.09f)
            verticalLineTo(21.09f)
            horizontalLineTo(19.93f)
            curveTo(22.19f, 19.01f, 23.49f, 15.92f, 23.49f, 12.27f)
            close()
        }
        // Green section path
        path(fill = SolidColor(Color(0xFF34A853))) {
            moveTo(12f, 24f)
            curveTo(15.24f, 24f, 17.96f, 22.92f, 19.93f, 21.09f)
            lineTo(16.08f, 18.09f)
            curveTo(15f, 18.82f, 13.62f, 19.25f, 12f, 19.25f)
            curveTo(8.87f, 19.25f, 6.22f, 17.14f, 5.27f, 14.29f)
            horizontalLineTo(1.29f)
            verticalLineTo(17.38f)
            curveTo(3.28f, 21.33f, 7.37f, 24f, 12f, 24f)
            close()
        }
        // Yellow section path
        path(fill = SolidColor(Color(0xFFFBBC05))) {
            moveTo(5.27f, 14.29f)
            curveTo(5.02f, 13.57f, 4.89f, 12.8f, 4.89f, 12f)
            curveTo(4.89f, 11.2f, 5.02f, 10.43f, 5.27f, 9.71f)
            verticalLineTo(6.62f)
            horizontalLineTo(1.29f)
            curveTo(0.46f, 8.24f, 0f, 10.06f, 0f, 12f)
            curveTo(0f, 13.94f, 0.46f, 15.76f, 1.29f, 17.38f)
            lineTo(5.27f, 14.29f)
            close()
        }
        // Red section path
        path(fill = SolidColor(Color(0xFFEA4335))) {
            moveTo(12f, 4.75f)
            curveTo(13.77f, 4.75f, 15.35f, 5.36f, 16.6f, 6.55f)
            lineTo(20.02f, 3.13f)
            curveTo(17.95f, 1.19f, 15.23f, 0f, 12f, 0f)
            curveTo(7.37f, 0f, 3.28f, 2.67f, 1.29f, 6.62f)
            lineTo(5.27f, 9.71f)
            curveTo(6.22f, 6.86f, 8.87f, 4.75f, 12f, 4.75f)
            close()
        }
    }.build()

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        // Schedule Morning, Noon, Evening, and Night reminders
        com.example.ui.NotificationHelper.scheduleAllIntervalAlarms(this)

        setContent {
            LeetCompanionTheme {
                MainContent()
            }
        }
    }
}

@Composable
fun MainContent(viewModel: LeetCompanionViewModel = viewModel()) {
    val currentScreen by viewModel.currentScreen.collectAsState()
    val context = LocalContext.current

    // Handle permission launcher for Android 13+
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            Toast.makeText(context, "Notifications enabled! You will now receive consistency cues.", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Permission denied. Simulation alerts cannot be posted.", Toast.LENGTH_SHORT).show()
        }
    }

    // Checking permission on initial layout
    LaunchedEffect(currentScreen) {
        if (currentScreen == LeetCompanionViewModel.Screen.DASHBOARD) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val hasPermission = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!hasPermission) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }

    var showPrivacyDialog by remember { mutableStateOf(false) }

    if (showPrivacyDialog) {
        PrivacyPolicyDialog(onDismiss = { showPrivacyDialog = false })
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MidnightBlack
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedContent(
                targetState = currentScreen,
                transitionSpec = {
                    fadeIn(animationSpec = tween(500)) togetherWith
                            fadeOut(animationSpec = tween(500))
                },
                label = "ScreenTransition"
            ) { screen ->
                when (screen) {
                    LeetCompanionViewModel.Screen.LOGIN -> LoginScreen(viewModel, onShowPrivacyPolicy = { showPrivacyDialog = true })
                    LeetCompanionViewModel.Screen.DASHBOARD -> DashboardScreen(viewModel, onShowPrivacyPolicy = { showPrivacyDialog = true })
                    LeetCompanionViewModel.Screen.ABOUT_ME -> AboutMeScreen(viewModel)
                }
            }
        }
    }
}

@Composable
fun PrivacyPolicyDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = "Privacy Policy Icon",
                    tint = LeetGoldPrimary,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = "Here's how we use your data",
                    color = TextWhite,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "We use your email and username solely for viewing and providing the app's features.",
                    color = TextWhite,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                
                Text(
                    text = "Your information will not be shared with any third-party applications.",
                    color = TextWhite,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                
                Text(
                    text = "Your data will be kept secure and confidential between you and us.",
                    color = TextWhite,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = LeetGoldPrimary)
            ) {
                Text("I Understand", color = MidnightBlack, fontWeight = FontWeight.Bold)
            }
        },
        containerColor = DeepSlate,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.border(1.dp, BorderGrey, RoundedCornerShape(16.dp))
    )
}

// ==========================================
// 1. LOGIN SCREEN IMPLEMENTATION
// ==========================================

@Composable
fun LoginScreen(viewModel: LeetCompanionViewModel, onShowPrivacyPolicy: () -> Unit) {
    val context = LocalContext.current
    val username by viewModel.loginUsername.collectAsState()
    val password by viewModel.loginPassword.collectAsState()
    val isSyncing by viewModel.isSyncingStats.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()

    var activeSocialProvider by remember { mutableStateOf<String?>(null) }
    var socialEmail by remember { mutableStateOf("") }
    var socialLeetcodeUser by remember { mutableStateOf("") }

    val coroutineScope = rememberCoroutineScope()

    val handleGoogleEmailResult: (String) -> Unit = { email ->
        coroutineScope.launch {
            val (savedEmail, savedUsername) = viewModel.getSavedGoogleCredentials()
            val session = viewModel.getUserByEmail(email)
            if (session != null) {
                // User exists! Save locally and automate login
                viewModel.saveGoogleCredentials(email, session.username)
                viewModel.onSocialLoginClicked("Google", session.username) {
                    Toast.makeText(context, "Authenticated via Google as ${session.username}!", Toast.LENGTH_SHORT).show()
                }
            } else if (savedEmail == email && !savedUsername.isNullOrEmpty()) {
                // If database check is not returning user but we have local saved credentials for this email,
                // do not ask for username again. Authenticate with saved username.
                viewModel.onSocialLoginClicked("Google", savedUsername) {
                    Toast.makeText(context, "Authenticated via Google as $savedUsername!", Toast.LENGTH_SHORT).show()
                }
            } else {
                // User does not exist! Show username dialog/prompt for the very first time
                socialEmail = email
                socialLeetcodeUser = ""
                activeSocialProvider = "Google"
            }
        }
    }

    // Google Sign-In and Firebase Auth launcher
    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (data != null) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(data)
            try {
                val account = task.getResult(com.google.android.gms.common.api.ApiException::class.java)
                val idToken = account?.idToken
                val email = account?.email ?: ""
                
                if (email.isNotEmpty()) {
                    handleGoogleEmailResult(email)
                } else {
                    Toast.makeText(context, "No email found in Google account!", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    "Google Sign-In failed. Please try again or log in with your username.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val googleSignInClient = remember {
        val clientIdResId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        val clientId = if (clientIdResId != 0) context.getString(clientIdResId) else "dummy_web_client_id"
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(clientId)
            .requestEmail()
            .build()
        GoogleSignIn.getClient(context, gso)
    }

    if (activeSocialProvider != null) {
        AlertDialog(
            onDismissRequest = { activeSocialProvider = null },
            title = {
                Text(
                    text = "Connect with ${activeSocialProvider}",
                    color = TextWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Text(
                        text = "Securely connect your LeetCompanion profile with $activeSocialProvider to fetch and synchronize your real LeetCode stats.",
                        color = TextMuted,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )

                    OutlinedTextField(
                        value = socialEmail,
                        onValueChange = { if (socialEmail.isEmpty()) socialEmail = it },
                        readOnly = socialEmail.isNotEmpty(),
                        label = { Text("Email Address") },
                        placeholder = { Text("enter your email address") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        trailingIcon = if (socialEmail.isNotEmpty()) {
                            {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Verified by Google",
                                    tint = Color(0xFF34A853)
                                )
                            }
                        } else null,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LeetGoldPrimary,
                            unfocusedBorderColor = BorderGrey,
                            focusedLabelColor = LeetGoldPrimary,
                            unfocusedLabelColor = TextMuted,
                            focusedTextColor = TextWhite,
                            unfocusedTextColor = TextWhite
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = socialLeetcodeUser,
                        onValueChange = { socialLeetcodeUser = it },
                        label = { Text("LeetCode Username") },
                        placeholder = { Text("enter your username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LeetGoldPrimary,
                            unfocusedBorderColor = BorderGrey,
                            focusedLabelColor = LeetGoldPrimary,
                            unfocusedLabelColor = TextMuted,
                            focusedTextColor = TextWhite,
                            unfocusedTextColor = TextWhite
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val provider = activeSocialProvider ?: ""
                        val finalUser = socialLeetcodeUser.trim()
                        val finalEmail = socialEmail.trim()
                        if (finalEmail.isEmpty()) {
                            Toast.makeText(context, "Please enter your email!", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (finalUser.isEmpty()) {
                            Toast.makeText(context, "LeetCode Username is required to synchronize stats!", Toast.LENGTH_SHORT).show()
                            return@Button
                        }

                        // Validate email format
                        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(finalEmail).matches()) {
                            Toast.makeText(context, "Please enter a valid email address!", Toast.LENGTH_SHORT).show()
                            return@Button
                        }

                        // Save Google credentials if provider is Google
                        if (provider == "Google") {
                            viewModel.saveGoogleCredentials(finalEmail, finalUser)
                        }

                        viewModel.onSocialLoginClicked(provider, finalUser) {
                            Toast.makeText(context, "Authenticated via $provider as $finalUser!", Toast.LENGTH_SHORT).show()
                        }
                        activeSocialProvider = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LeetGoldPrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Connect Account", color = MidnightBlack, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { activeSocialProvider = null }) {
                    Text("Cancel", color = TextMuted)
                }
            },
            containerColor = DeepSlate,
            shape = RoundedCornerShape(24.dp)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(MidnightBlack, DeepSlate)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState())
                .padding(top = 12.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Elegant Bracket Branded Header Logo
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                // 1. Brand Logo icon on top (Using the beautifully updated Adaptive Launcher Icon, made compact)
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MidnightBlack)
                        .border(1.dp, LeetGoldPrimary.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_background),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize()
                    )
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_foreground),
                        contentDescription = "LeetCompanion Logo",
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(4.dp)) // Brought title closer to logo

                // 2. Brand Title Text directly below the logo
                Text(
                    text = "LeetCompanion",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = TextWhite,
                    letterSpacing = (-0.5).sp
                )

                Spacer(modifier = Modifier.height(2.dp)) // Subtitle brought even closer

                // 3. Animating subtitle directly below the title
                AnimatedSubtitleText()

                Spacer(modifier = Modifier.height(6.dp))
                ConnectivityIndicator(isOnline = isOnline)
            }

            // Main Login Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, BorderGrey, RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = DeepSlate),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Sign In",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        color = TextWhite
                    )

                    Text(
                        text = "I'm here to Nudge You , Enter your username or Log In with Google",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        textAlign = TextAlign.Center
                    )

                    // Username Input
                    OutlinedTextField(
                        value = username,
                        onValueChange = { viewModel.loginUsername.value = it },
                        label = { Text("LeetCode Username") },
                        placeholder = { Text("enter your username") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = "User Icon", tint = LeetGoldPrimary) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("username_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LeetGoldPrimary,
                            unfocusedBorderColor = BorderGrey,
                            focusedLabelColor = LeetGoldPrimary,
                            unfocusedLabelColor = TextMuted,
                            focusedTextColor = TextWhite,
                            unfocusedTextColor = TextWhite
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    // Active Sign In Button
                    Button(
                        onClick = {
                            viewModel.onSignInClicked(
                                onSuccess = {
                                    Toast.makeText(context, "Welcome back, verified developer!", Toast.LENGTH_SHORT).show()
                                },
                                onError = { error ->
                                    Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                                }
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = LeetGoldPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("login_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MidnightBlack, strokeWidth = 2.dp)
                        } else {
                            Text(
                                "Log In",
                                color = MidnightBlack,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }

            // Continue with divider (changed text to 'or' per user request)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = BorderGrey)
                Text(
                    text = "or",
                    modifier = Modifier.padding(horizontal = 12.dp),
                    color = TextMuted,
                    fontSize = 13.sp,
                    fontFamily = FontFamily.SansSerif
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = BorderGrey)
            }

            // Branded Social OAuth Button & Privacy Policy notice grouped closely together
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SocialOAuthButton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("google_oauth_button"),
                    label = "Google",
                    brandColor = BlueGoogle,
                    icon = GoogleIcon,
                    onClick = {
                        if (!isOnline) {
                            Toast.makeText(context, "Turn on Network", Toast.LENGTH_SHORT).show()
                        } else {
                            val (savedEmail, savedUsername) = viewModel.getSavedGoogleCredentials()
                            if (!savedEmail.isNullOrEmpty() && !savedUsername.isNullOrEmpty()) {
                                handleGoogleEmailResult(savedEmail)
                            } else {
                                try {
                                    val signInIntent = googleSignInClient.signInIntent
                                    googleSignInLauncher.launch(signInIntent)
                                } catch (e: Exception) {
                                    Toast.makeText(
                                        context,
                                        "Google Sign-In is unavailable on this device. Please log in with your username.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        }
                    }
                )

                Row(
                    modifier = Modifier
                        .clickable { onShowPrivacyPolicy() }
                        .padding(vertical = 4.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Privacy Icon",
                        tint = TextMuted,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "By signing in, you agree to our Privacy & Data Usage Policy",
                        color = TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
fun SocialOAuthButton(
    modifier: Modifier = Modifier,
    label: String,
    brandColor: Color,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, BorderGrey),
        color = CardGrey,
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "$label Icon",
                tint = Color.Unspecified, // Respect custom vector colors for Google G logo!
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Continue with $label",
                color = TextWhite,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp
            )
        }
    }
}

// ==========================================
// 2. DASHBOARD SCREEN IMPLEMENTATION
// ==========================================

@Composable
fun DashboardScreen(viewModel: LeetCompanionViewModel, onShowPrivacyPolicy: () -> Unit) {
    val context = LocalContext.current
    val session by viewModel.userSession.collectAsState()
    val dccState by viewModel.dccState.collectAsState()
    val aiTip by viewModel.aiTipState.collectAsState()
    val isGenerating by viewModel.isGeneratingTip.collectAsState()
    val isSyncing by viewModel.isSyncingStats.collectAsState()
    val logs by viewModel.challengeLogs.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()
    val readinessPitch by viewModel.readinessPitchState.collectAsState()

    val googleSignInClient = remember {
        val clientIdResId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        val clientId = if (clientIdResId != 0) context.getString(clientIdResId) else "dummy_web_client_id"
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(clientId)
            .requestEmail()
            .build()
        GoogleSignIn.getClient(context, gso)
    }

    // Preferences configuration states
    var showConfigDialog by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshWholePage()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBlack)
    ) {
        // Core Immersive UI Header Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MidnightBlack)
                .statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(LeetGoldPrimary.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = (session?.username?.firstOrNull() ?: 'D').toString().uppercase(),
                            color = LeetGoldPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        text = "Hi, ${session?.username ?: "Alex"}",
                        fontWeight = FontWeight.SemiBold,
                        color = TextWhite,
                        fontSize = 22.sp,
                        letterSpacing = (-0.5).sp
                    )
                }

                // Unified Actions Dropdown Menu inside a three-dot button
                var showMenu by remember { mutableStateOf(false) }

                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(DeepSlate)
                            .border(BorderStroke(1.dp, Color(0x1AFFFFFF)), CircleShape)
                            .testTag("three_dot_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "More Actions",
                            tint = LeetGoldPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        modifier = Modifier
                            .background(DeepSlate)
                            .border(1.dp, BorderGrey, RoundedCornerShape(12.dp))
                    ) {
                        DropdownMenuItem(
                            text = { Text("Sync with LeetCode", color = TextWhite, fontWeight = FontWeight.Medium) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Sync",
                                    tint = LeetGoldPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                showMenu = false
                                viewModel.refreshWholePage()
                                Toast.makeText(context, "Synchronizing with LeetCode...", Toast.LENGTH_SHORT).show()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.about_me_title), color = TextWhite, fontWeight = FontWeight.Medium) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = stringResource(R.string.about_me_title),
                                    tint = LeetGoldPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                showMenu = false
                                viewModel.navigateTo(LeetCompanionViewModel.Screen.ABOUT_ME)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Privacy Policy", color = TextWhite, fontWeight = FontWeight.Medium) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = "Privacy Policy",
                                    tint = LeetGoldPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                showMenu = false
                                onShowPrivacyPolicy()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Reset Username", color = TextWhite, fontWeight = FontWeight.Medium) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Reset Username",
                                    tint = LeetGoldPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                showMenu = false
                                viewModel.clearGoogleCredentials()
                                viewModel.logout()
                                try {
                                    FirebaseAuth.getInstance().signOut()
                                    googleSignInClient.signOut()
                                } catch (e: Exception) {
                                    // Ignore or handle gracefully
                                }
                                Toast.makeText(context, "Username reset! Logged out. Next sign-in will prompt for username.", Toast.LENGTH_LONG).show()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Log Out", color = ColorHard, fontWeight = FontWeight.Medium) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.ExitToApp,
                                    contentDescription = "Log Out",
                                    tint = ColorHard,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                showMenu = false
                                viewModel.logout()
                                try {
                                    FirebaseAuth.getInstance().signOut()
                                    googleSignInClient.signOut()
                                } catch (e: Exception) {
                                    // Ignore or handle gracefully
                                }
                                Toast.makeText(context, "Logged out successfully", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }
            ConnectivityIndicator(
                isOnline = isOnline,
                modifier = Modifier.padding(top = 10.dp)
            )
        }

        // Main Scrollable Area
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Stats Row containing metric cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Global Rank Card
                    StatMetricCard(
                        modifier = Modifier.weight(1f),
                        title = "Ranking",
                        value = if (session?.globalRanking ?: 0 > 0) {
                            "#" + String.format(java.util.Locale.US, "%,d", session?.globalRanking)
                        } else {
                            "Unranked"
                        },
                        isSyncing = isSyncing,
                        onRefresh = { viewModel.refreshStats() }
                    )

                    // Problems Solved Card
                    StatMetricCard(
                        modifier = Modifier.weight(1f),
                        title = "Solved",
                        value = "${session?.totalSolved ?: 0}",
                        isSyncing = isSyncing,
                        onRefresh = { viewModel.refreshStats() }
                    )
                }
            }

            // Core Daily Challenge DCC Card
            item {
                when (val state = dccState) {
                    is DccUiState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = LeetGoldPrimary)
                        }
                    }

                    is DccUiState.Error -> {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = CardGrey),
                            border = BorderStroke(1.dp, ColorHard)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Failed to fetch today's challenge.", color = ColorHard, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(onClick = { viewModel.loadDailyChallengeAndPreferences() }) {
                                    Text("Retry")
                                }
                            }
                        }
                    }

                    is DccUiState.Success -> {
                        val dcc = state.activeDcc
                        val diffColor = when (dcc.question.difficulty.uppercase(Locale.ROOT)) {
                            "EASY" -> ColorEasy
                            "HARD" -> ColorHard
                            else -> ColorMedium
                        }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dcc_card"),
                            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                            shape = RoundedCornerShape(32.dp),
                            border = BorderStroke(1.5.dp, LeetGoldTertiary.copy(alpha = 0.5f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(DeepSlate, CardGrey)
                                        )
                                    )
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    // Mini Header
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(if (state.isSolved) ColorEasy else LeetGoldPrimary)
                                            )
                                            Text(
                                                text = "DAILY CHALLENGE",
                                                color = TextMuted,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                letterSpacing = 1.sp
                                            )
                                        }

                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(diffColor.copy(alpha = 0.15f))
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = dcc.question.difficulty,
                                                color = if (dcc.question.difficulty.uppercase() == "HARD") AccentPink else diffColor,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }

                                    // Problem Title
                                    Text(
                                        text = dcc.question.title,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = TextWhite,
                                        letterSpacing = (-0.5).sp
                                    )

                                    // AI Message generated specifically via Gemini
                                    val pitch = readinessPitch ?: viewModel.getReadinessPitch(dcc.question.topicTags)
                                    val pitchColor = Color(android.graphics.Color.parseColor(pitch.colorHex))

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(IntrinsicSize.Min)
                                            .clip(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 16.dp, bottomEnd = 16.dp))
                                            .background(Color.White.copy(alpha = 0.05f))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .fillMaxHeight()
                                                .background(if (state.isSolved) ColorEasy else pitchColor)
                                        )

                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(16.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Icon(
                                                        imageVector = if (state.isSolved) Icons.Default.CheckCircle else {
                                                            when (pitch.verdict) {
                                                                "ready" -> Icons.Default.CheckCircle
                                                                "borderline" -> Icons.Default.Warning
                                                                else -> Icons.Default.Star
                                                            }
                                                        },
                                                        contentDescription = "AI Tip Spark",
                                                        tint = if (state.isSolved) ColorEasy else pitchColor,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = if (state.isSolved) "COMPLETED" else pitch.title.uppercase(Locale.getDefault()),
                                                        color = if (state.isSolved) ColorEasy else pitchColor,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 11.sp,
                                                        letterSpacing = 0.5.sp
                                                    )
                                                }

                                                if (!state.isSolved) {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .background(pitchColor.copy(alpha = 0.15f))
                                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                                    ) {
                                                        Text(
                                                            text = pitch.badgeText.uppercase(Locale.getDefault()),
                                                            color = pitchColor,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(8.dp))

                                            if (isGenerating) {
                                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    LinearProgressIndicator(
                                                        modifier = Modifier.fillMaxWidth().height(2.dp).clip(RoundedCornerShape(1.dp)),
                                                        color = LeetGoldPrimary,
                                                        trackColor = BorderGrey
                                                    )
                                                    Text(
                                                        text = "Gemini is analyzing today's metrics and crafting advice...",
                                                        color = TextMuted,
                                                        fontSize = 12.sp,
                                                        style = MaterialTheme.typography.bodyMedium
                                                    )
                                                }
                                            } else {
                                                Column {
                                                    Text(
                                                        text = if (state.isSolved) {
                                                            "You have conquered today's challenge! Maintain your consistency."
                                                        } else {
                                                            pitch.message
                                                        },
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = TextWhite,
                                                        lineHeight = 18.sp
                                                    )

                                                    if (!state.isSolved) {
                                                        Text(
                                                            text = pitch.subtext,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = TextMuted,
                                                            modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
                                                            lineHeight = 14.sp
                                                        )

                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(1.dp)
                                                                .background(BorderGrey)
                                                        )

                                                        Spacer(modifier = Modifier.height(10.dp))

                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Star,
                                                                contentDescription = "Socratic Tips",
                                                                tint = LeetGoldPrimary,
                                                                modifier = Modifier.size(12.dp)
                                                            )
                                                            Text(
                                                                text = "SOCRATIC INSIGHTS",
                                                                color = LeetGoldPrimary,
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                letterSpacing = 0.5.sp
                                                            )
                                                        }

                                                        Spacer(modifier = Modifier.height(4.dp))

                                                        Text(
                                                            text = aiTip,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = TextWhite,
                                                            lineHeight = 18.sp
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                                                  // Interactive Button State logic
                                Spacer(modifier = Modifier.height(4.dp))
                                Button(
                                    onClick = {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://leetcode.com${dcc.link}"))
                                        context.startActivity(intent)
                                        Toast.makeText(context, "Opening LeetCode Challenge...", Toast.LENGTH_SHORT).show()
                                        // Auto-mark solved inside the app helper so user gets immediate visual feedback and celebrates success!
                                        /* Verified on resume */
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (state.isSolved) Color(0xFFFF9900) else MidnightBlack
                                    ),
                                    border = BorderStroke(1.dp, if (state.isSolved) Color.Transparent else BorderGrey),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("solve_now_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (state.isSolved) {
                                            Icon(Icons.Default.Check, contentDescription = "Checked", tint = MidnightBlack, modifier = Modifier.size(20.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Solved",
                                                color = MidnightBlack,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp
                                            )
                                        } else {
                                            Text(
                                                "Solve Now",
                                                color = TextWhite,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }


        }

    // Interactive Preferences settings Dialog
    if (showConfigDialog) {
        var selectedTier by remember { mutableStateOf(session?.capabilityTier ?: "INTERMEDIATE") }
        var selectedWindow by remember { mutableStateOf(session?.notificationWindow ?: "EVENING") }
        var selectedTimezone by remember { mutableStateOf(session?.timezone ?: "Asia/Kolkata") }

        AlertDialog(
            onDismissRequest = { showConfigDialog = false },
            title = {
                Text(
                    "Psychology-Cues Setup",
                    color = TextWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Customize how the AI consistency model triggers notifications for maximum psychological focus.",
                        color = TextMuted,
                        fontSize = 13.sp
                    )

                    // Capability selector input
                    Column {
                        Text("Goal Capability Tier", color = LeetGoldPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("BEGINNER", "INTERMEDIATE", "ADVANCED").forEach { tier ->
                                val active = selectedTier == tier
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) LeetGoldPrimary else CardGrey)
                                        .border(BorderStroke(1.dp, if (active) Color.Transparent else BorderGrey), RoundedCornerShape(8.dp))
                                        .clickable { selectedTier = tier }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = tier,
                                        color = if (active) MidnightBlack else TextWhite,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }

                    // Notification Windows Reminders timing config
                    Column {
                        Text("Daily Notification Window", color = LeetGoldPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("MORNING", "NOON", "EVENING", "NIGHT").forEach { window ->
                                val active = selectedWindow == window
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) LeetGoldPrimary else CardGrey)
                                        .border(BorderStroke(1.dp, if (active) Color.Transparent else BorderGrey), RoundedCornerShape(8.dp))
                                        .clickable { selectedWindow = window }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = window,
                                        color = if (active) MidnightBlack else TextWhite,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }

                    // Timezone select info text fields
                    Column {
                        Text("Active Timezone", color = LeetGoldPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = selectedTimezone,
                            onValueChange = { selectedTimezone = it },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = LeetGoldPrimary,
                                unfocusedBorderColor = BorderGrey,
                                focusedTextColor = TextWhite,
                                unfocusedTextColor = TextWhite
                            ),
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Button(
                        onClick = {
                            viewModel.triggerDemoNotificationAlert()
                            Toast.makeText(context, "Socratic cue sent! Check notification drawer.", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CardGrey),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = "Test Notification",
                                tint = LeetGoldPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                "Test Cues Notification",
                                color = TextWhite,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateUserPreferences(selectedTier, selectedWindow, selectedTimezone)
                        showConfigDialog = false
                        Toast.makeText(context, "AI habits synchronized!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LeetGoldPrimary)
                ) {
                    Text("Apply Habits", color = MidnightBlack, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfigDialog = false }) {
                    Text("Cancel", color = TextMuted)
                }
            },
            containerColor = DeepSlate
        )
    }


    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutMeScreen(
    viewModel: LeetCompanionViewModel
) {
    val easyCount = remember { viewModel.getEasySolvedCount() }
    val mediumCount = remember { viewModel.getMediumSolvedCount() }
    val hardCount = remember { viewModel.getHardSolvedCount() }

    var easyCoachDesc by remember { mutableStateOf("") }
    var mediumCoachDesc by remember { mutableStateOf("") }
    var hardCoachDesc by remember { mutableStateOf("") }

    var isLoadingFeedback by remember { mutableStateOf(true) }

    val easyTopics = remember { viewModel.getTagsForTier("fundamental") }
    val mediumTopics = remember { viewModel.getTagsForTier("intermediate") }
    val hardTopics = remember { viewModel.getTagsForTier("advanced") }

    val topicFeedbacks = remember { mutableStateMapOf<String, String>() }
    var isLoadingTopicsFeedback by remember { mutableStateOf(true) }

    val defaultLoadingText = stringResource(R.string.coaching_insights_loading)
    LaunchedEffect(Unit) {
        easyCoachDesc = defaultLoadingText
        mediumCoachDesc = defaultLoadingText
        hardCoachDesc = defaultLoadingText
        isLoadingFeedback = true

        // Load difficulties in parallel
        val diffJob1 = launch { easyCoachDesc = viewModel.getCoachFeedbackForDifficulty("Easy", easyCount) }
        val diffJob2 = launch { mediumCoachDesc = viewModel.getCoachFeedbackForDifficulty("Medium", mediumCount) }
        val diffJob3 = launch { hardCoachDesc = viewModel.getCoachFeedbackForDifficulty("Hard", hardCount) }

        // Set initial loading text for topics
        (easyTopics + mediumTopics + hardTopics).forEach { topic ->
            topicFeedbacks[topic.tagSlug] = defaultLoadingText
        }
        isLoadingTopicsFeedback = true

        // Load topic insights in parallel
        val topicJobs = (easyTopics + mediumTopics + hardTopics).map { topic ->
            launch {
                val fb = viewModel.getCoachFeedbackForTopic(topic.tagName, topic.problemsSolved, topic.tagSlug)
                topicFeedbacks[topic.tagSlug] = fb
            }
        }

        diffJob1.join()
        diffJob2.join()
        diffJob3.join()
        isLoadingFeedback = false

        topicJobs.forEach { it.join() }
        isLoadingTopicsFeedback = false
    }

    val username = viewModel.userSession.collectAsState().value?.username ?: "Explorer"

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            stringResource(R.string.about_me_title),
                            color = TextWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                        Text(
                            stringResource(R.string.ai_coaching_insights),
                            color = LeetGoldSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { viewModel.navigateTo(LeetCompanionViewModel.Screen.DASHBOARD) }) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = stringResource(R.string.back_button_desc),
                            tint = LeetGoldPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DeepSlate,
                    titleContentColor = TextWhite
                )
            )
        },
        containerColor = MidnightBlack
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MidnightBlack)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = CardGrey),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, BorderGrey, RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(70.dp)
                    ) {
                        AnimatedRoboLogo(modifier = Modifier.fillMaxSize())
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "LeetCoach Robo-3000",
                            color = LeetGoldPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.hero_card_intro, username),
                            color = TextWhite,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.portfolio_desc),
                color = TextMuted,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )

            Divider(color = BorderGrey, thickness = 1.dp)

            DifficultyCoachCard(
                title = stringResource(R.string.easy_challenges),
                count = easyCount,
                coachFeedback = easyCoachDesc,
                themeColor = Color(0xFF22C55E),
                isLoading = isLoadingFeedback,
                topics = easyTopics,
                topicFeedbacks = topicFeedbacks,
                isLoadingTopics = isLoadingTopicsFeedback
            )

            DifficultyCoachCard(
                title = stringResource(R.string.medium_challenges),
                count = mediumCount,
                coachFeedback = mediumCoachDesc,
                themeColor = Color(0xFFFFA116),
                isLoading = isLoadingFeedback,
                topics = mediumTopics,
                topicFeedbacks = topicFeedbacks,
                isLoadingTopics = isLoadingTopicsFeedback
            )

            DifficultyCoachCard(
                title = stringResource(R.string.hard_challenges),
                count = hardCount,
                coachFeedback = hardCoachDesc,
                themeColor = Color(0xFFEF4444),
                isLoading = isLoadingFeedback,
                topics = hardTopics,
                topicFeedbacks = topicFeedbacks,
                isLoadingTopics = isLoadingTopicsFeedback
            )
        }
    }
}

@Composable
fun DifficultyCoachCard(
    title: String,
    count: Int,
    coachFeedback: String,
    themeColor: Color,
    isLoading: Boolean,
    topics: List<com.example.data.TagCount>,
    topicFeedbacks: Map<String, String>,
    isLoadingTopics: Boolean
) {
    val easyLabel = stringResource(R.string.easy_challenges)
    val mediumLabel = stringResource(R.string.medium_challenges)
    val defaultLoadingText = stringResource(R.string.coaching_insights_loading)

    Card(
        colors = CardDefaults.cardColors(containerColor = CardGrey),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(themeColor)
                    )
                    Text(
                        text = title,
                        color = TextWhite,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
                Text(
                    text = stringResource(R.string.solved_suffix, count),
                    color = themeColor,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )
            }

            val maxProblems = when (title) {
                easyLabel -> 800
                mediumLabel -> 1600
                else -> 800
            }
            val fraction = (count.toFloat() / maxProblems).coerceIn(0.01f, 1f)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(Color(0x1AFFFFFF))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(themeColor)
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x0DFFFFFF))
                    .border(1.dp, Color(0x1AFFFFFF), RoundedCornerShape(8.dp))
                    .padding(8.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Face,
                        contentDescription = stringResource(R.string.coach_avatar_desc),
                        tint = themeColor,
                        modifier = Modifier
                            .size(16.dp)
                            .padding(top = 1.dp)
                    )
                    if (isLoading && coachFeedback == defaultLoadingText) {
                        CircularProgressIndicator(
                            color = themeColor,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp)
                        )
                    } else {
                        Text(
                            text = coachFeedback,
                            color = TextMuted,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.Normal
                        )
                    }
                }
            }

            if (topics.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Divider(color = BorderGrey, thickness = 1.dp)
                Spacer(modifier = Modifier.height(4.dp))
                
                Text(
                    text = stringResource(R.string.topic_analysis_header),
                    color = LeetGoldSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 4.dp)
                )

                var expanded by remember { mutableStateOf(false) }
                var selectedTopic by remember { mutableStateOf<com.example.data.TagCount?>(null) }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentSize(Alignment.TopStart)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MidnightBlack)
                            .border(1.dp, Color(0x20FFFFFF), RoundedCornerShape(8.dp))
                            .clickable { expanded = !expanded }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedTopic?.let { "${it.tagName} (${it.problemsSolved} solved)" } ?: "Select a topic...",
                            color = if (selectedTopic != null) TextWhite else TextMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Toggle Dropdown",
                            tint = themeColor,
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer(rotationZ = if (expanded) 180f else 0f)
                        )
                    }

                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .background(CardGrey)
                            .border(1.dp, BorderGrey, RoundedCornerShape(8.dp))
                    ) {
                        topics.forEach { topic ->
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = topic.tagName,
                                            color = TextWhite,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = stringResource(R.string.solved_suffix, topic.problemsSolved),
                                            color = themeColor,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                },
                                onClick = {
                                    selectedTopic = topic
                                    expanded = false
                                }
                            )
                        }
                    }
                }

                selectedTopic?.let { topic ->
                    val feedback = topicFeedbacks[topic.tagSlug] ?: defaultLoadingText
                    val isTopicLoading = feedback == defaultLoadingText

                    Spacer(modifier = Modifier.height(8.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MidnightBlack)
                            .border(1.dp, Color(0x10FFFFFF), RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = topic.tagName,
                                    color = TextWhite,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = stringResource(R.string.solved_suffix, topic.problemsSolved),
                                    color = themeColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                            
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Face,
                                    contentDescription = stringResource(R.string.coach_avatar_desc),
                                    tint = themeColor,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .padding(top = 1.dp)
                                )
                                if (isTopicLoading) {
                                    CircularProgressIndicator(
                                        color = themeColor,
                                        strokeWidth = 1.5.dp,
                                        modifier = Modifier.size(12.dp)
                                    )
                                } else {
                                    Text(
                                        text = feedback,
                                        color = TextMuted,
                                        fontSize = 10.5.sp,
                                        lineHeight = 14.sp,
                                        fontWeight = FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatMetricCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    subValue: String = "",
    subValueColor: Color = Color.Transparent,
    icon: ImageVector? = null,
    themeColor: Color = LeetGoldPrimary,
    isSyncing: Boolean,
    onRefresh: () -> Unit
) {
    Card(
        modifier = modifier.clickable { onRefresh() },
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, BorderGrey)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(DeepSlate, CardGrey)
                    )
                )
                .padding(16.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = title.uppercase(java.util.Locale.ROOT),
                        color = TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = themeColor,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                if (isSyncing) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = themeColor, strokeWidth = 2.dp)
                    }
                } else {
                    Text(
                        text = value,
                        color = TextWhite,
                        fontWeight = FontWeight.Black,
                        fontSize = 24.sp,
                        letterSpacing = (-0.5).sp
                    )
                }

                if (subValue.isNotEmpty()) {
                    Text(
                        text = subValue,
                        color = subValueColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun AnimatedSubtitleText() {
    val phrase = "MEET YOUR AI COACH"
    var displayedText by remember { mutableStateOf("") }
    
    LaunchedEffect(Unit) {
        while (true) {
            // Smooth Typewriter In
            for (i in 1..phrase.length) {
                displayedText = phrase.substring(0, i)
                kotlinx.coroutines.delay(75)
            }
            // Elegantly long pause at full text to read comfortable
            kotlinx.coroutines.delay(2500)
            // Balanced Erase
            for (i in phrase.length downTo 0) {
                displayedText = phrase.substring(0, i)
                kotlinx.coroutines.delay(35)
            }
            // Elegant pause before restarting loop
            kotlinx.coroutines.delay(500)
        }
    }

    // Classic Smooth Cursor Blink Animation
    val infiniteTransitionCursor = rememberInfiniteTransition(label = "cursorBlink")
    val cursorAlpha by infiniteTransitionCursor.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(450, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursorAlpha"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = displayedText,
            style = MaterialTheme.typography.bodySmall,
            color = LeetGoldPrimary,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
        Text(
            text = "|",
            style = MaterialTheme.typography.bodySmall,
            color = LeetGoldPrimary.copy(alpha = cursorAlpha),
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
    }
}

@Composable
fun ConnectivityIndicator(isOnline: Boolean, modifier: Modifier = Modifier) {
    var isVisible by remember { mutableStateOf(true) }

    LaunchedEffect(isOnline) {
        if (isOnline) {
            isVisible = true
            kotlinx.coroutines.delay(4000) // Disappear after 4 seconds
            isVisible = false
        } else {
            isVisible = true // Keep it showing if offline until the network is turned on
        }
    }

    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .wrapContentWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isOnline) Color(0x1A22C55E) else Color(0x1AEF4444))
                    .border(1.dp, if (isOnline) Color(0xFF22C55E).copy(alpha = 0.3f) else Color(0xFFEF4444).copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isOnline) "You're in Online" else "You're in Offline\nTurn on Network to get Accurate Results",
                    color = if (isOnline) Color(0xFF22C55E) else Color(0xFFEF4444),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.3.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

