package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Man
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Woman
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.data.local.UserGender
import com.example.system.ScreenProjectionService
import com.example.ui.components.GlassPanel
import com.example.ui.components.HolographicBackground
import com.example.ui.screens.DashboardChatScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.JarvisTheme
import com.example.ui.theme.LocalJarvisColors
import com.example.viewmodel.JarvisViewModel

const val ROUTE_COMMAND_CENTER = "command_center"
const val ROUTE_HISTORY = "history"
const val ROUTE_MEMORY = "memory"
const val ROUTE_SETTINGS = "settings"

private data class JarvisNavItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_ITEMS = listOf(
    JarvisNavItem(
        route = ROUTE_COMMAND_CENTER,
        labelRes = R.string.nav_command_center,
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_command_center"
    ),
    JarvisNavItem(
        route = ROUTE_HISTORY,
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_history"
    ),
    JarvisNavItem(
        route = ROUTE_MEMORY,
        labelRes = R.string.nav_memory,
        selectedIcon = Icons.Filled.Memory,
        unselectedIcon = Icons.Outlined.Memory,
        testTag = "nav_memory"
    ),
    JarvisNavItem(
        route = ROUTE_SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mandatory: Configure Firebase App Check before UI, ViewModels, or any Firebase call
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            JarvisAppRoot()
        }
    }
}

@Composable
fun JarvisAppRoot(
    viewModel: JarvisViewModel = viewModel()
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val coreState by viewModel.coreState.collectAsStateWithLifecycle()
    val connectionHealth by viewModel.connectionHealth.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val streamingText by viewModel.streamingText.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val pendingAttachment by viewModel.pendingAttachment.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val uiNotice by viewModel.uiNotice.collectAsStateWithLifecycle()
    val showScreenConsent by viewModel.requestScreenCaptureConsent.collectAsStateWithLifecycle()
    val showGenderPrompt by viewModel.showGenderPrompt.collectAsStateWithLifecycle()

    var permissionRefreshTrigger by remember { mutableIntStateOf(0) }
    val hasMicPermission = remember(permissionRefreshTrigger) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }
    val hasContactsPermission = remember(permissionRefreshTrigger) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    var showMicRationale by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionRefreshTrigger++
        if (granted) {
            viewModel.toggleListening()
        } else {
            showMicRationale = true
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionRefreshTrigger++
        if (!granted) {
            viewModel.voiceManager.clearError()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.attachImageFromUri(it) }
    }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            ScreenProjectionService.startOneShotCapture(
                context = context,
                resultCode = result.resultCode,
                data = result.data!!
            )
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiNotice) {
        val msg = uiNotice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearNotice()
    }

    LaunchedEffect(voiceState.lastVoiceError) {
        val err = voiceState.lastVoiceError ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(err)
        viewModel.voiceManager.clearError()
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_COMMAND_CENTER

    val handleMicAction = {
        if (hasMicPermission) {
            viewModel.toggleListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    JarvisTheme(accentPreset = settings.themeAccent) {
        val colors = LocalJarvisColors.current

        HolographicBackground(
            animationIntensity = settings.animationIntensity,
            batterySaverMode = settings.batterySaverMode
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWide = maxWidth >= 720.dp

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (!isWide) {
                            NavigationBar(
                                containerColor = colors.glassSurfaceStrong,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                NAV_ITEMS.forEach { item ->
                                    val selected = currentRoute == item.route
                                    val label = stringResource(id = item.labelRes)
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            navController.navigate(item.route) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = label
                                            )
                                        },
                                        label = { Text(label) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = colors.deepBackground,
                                            selectedTextColor = colors.accentGlow,
                                            indicatorColor = colors.accent,
                                            unselectedIconColor = colors.textSecondary,
                                            unselectedTextColor = colors.textSecondary
                                        ),
                                        modifier = Modifier.testTag(item.testTag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .windowInsetsPadding(WindowInsets.statusBars)
                    ) {
                        if (isWide) {
                            NavigationRail(
                                containerColor = colors.glassSurfaceStrong,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                NAV_ITEMS.forEach { item ->
                                    val selected = currentRoute == item.route
                                    val label = stringResource(id = item.labelRes)
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            navController.navigate(item.route) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = label
                                            )
                                        },
                                        label = { Text(label) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = colors.deepBackground,
                                            selectedTextColor = colors.accentGlow,
                                            indicatorColor = colors.accent,
                                            unselectedIconColor = colors.textSecondary,
                                            unselectedTextColor = colors.textSecondary
                                        ),
                                        modifier = Modifier.testTag(item.testTag)
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            NavHost(
                                navController = navController,
                                startDestination = ROUTE_COMMAND_CENTER
                            ) {
                                composable(ROUTE_COMMAND_CENTER) {
                                    DashboardChatScreen(
                                        coreState = coreState,
                                        connectionHealth = connectionHealth,
                                        settings = settings,
                                        voiceState = voiceState,
                                        messages = messages,
                                        streamingText = streamingText,
                                        isGenerating = isGenerating,
                                        pendingAttachment = pendingAttachment,
                                        installedAppsCount = installedApps.size,
                                        memoriesCount = memories.size,
                                        onSendMessage = { viewModel.sendMessage(it) },
                                        onStopGeneration = { viewModel.stopGeneration() },
                                        onRegenerate = { viewModel.regenerateResponse(it) },
                                        onNewChat = { viewModel.startNewConversation() },
                                        onMicClick = handleMicAction,
                                        onStopSpeaking = { viewModel.stopSpeaking() },
                                        onSpeakMessage = { viewModel.speakMessage(it) },
                                        onToggleMute = {
                                            viewModel.updateSettings { it.copy(isMuted = !it.isMuted) }
                                        },
                                        onToggleContinuousVoice = {
                                            viewModel.updateSettings {
                                                it.copy(continuousVoiceMode = !it.continuousVoiceMode)
                                            }
                                        },
                                        onPickImage = {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(
                                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                                )
                                            )
                                        },
                                        onRequestScreenCapture = {
                                            viewModel.requestScreenCaptureConsent(true)
                                        },
                                        onClearAttachment = { viewModel.clearPendingAttachment() },
                                        onRetryConnection = { viewModel.checkGeminiConnection() },
                                        onConfirmWhatsApp = { msgId, rec, phone, text ->
                                            viewModel.confirmWhatsAppAction(msgId, rec, phone, text)
                                        },
                                        onCancelAction = { msgId ->
                                            viewModel.cancelPendingAction(msgId)
                                        },
                                        onDismissScreenPrompt = { msgId ->
                                            viewModel.dismissScreenAnalysisPrompt(msgId)
                                        },
                                        onRequestContactsPermission = {
                                            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                        },
                                        onShowNotice = { notice ->
                                            viewModel.showNotice(notice)
                                        }
                                    )
                                }

                                composable(ROUTE_HISTORY) {
                                    HistoryScreen(
                                        conversations = conversations,
                                        activeConversationId = activeConversationId,
                                        searchQuery = searchQuery,
                                        onSearchChange = { viewModel.updateSearchQuery(it) },
                                        onSelectConversation = { id ->
                                            viewModel.selectConversation(id)
                                            navController.navigate(ROUTE_COMMAND_CENTER) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        onNewConversation = {
                                            viewModel.startNewConversation()
                                            navController.navigate(ROUTE_COMMAND_CENTER) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        onDeleteConversation = { id ->
                                            viewModel.deleteConversation(id)
                                        }
                                    )
                                }

                                composable(ROUTE_MEMORY) {
                                    MemoryScreen(
                                        memories = memories,
                                        memoryEnabled = settings.memoryEnabled,
                                        onToggleMemoryEnabled = { enabled ->
                                            viewModel.updateSettings { it.copy(memoryEnabled = enabled) }
                                        },
                                        onAddMemory = { content, category ->
                                            viewModel.addManualMemory(content, category)
                                        },
                                        onDeleteMemory = { id -> viewModel.deleteMemory(id) },
                                        onDeleteAllMemories = { viewModel.deleteAllMemories() }
                                    )
                                }

                                composable(ROUTE_SETTINGS) {
                                    SettingsScreen(
                                        settings = settings,
                                        connectionHealth = connectionHealth,
                                        voiceState = voiceState,
                                        hasMicPermission = hasMicPermission,
                                        hasContactsPermission = hasContactsPermission,
                                        installedAppsCount = installedApps.size,
                                        onUpdateSettings = { viewModel.updateSettings(it) },
                                        onCheckConnection = { viewModel.checkGeminiConnection() },
                                        onTestVoice = {
                                            viewModel.speakMessage(
                                                "Merhaba, ben JARVIS. Tüm sistemler çevrimiçi ve emrinize hazır."
                                            )
                                        },
                                        onRequestMicPermission = {
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        },
                                        onRequestContactsPermission = {
                                            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                        },
                                        onOpenAppSystemSettings = {
                                            val intent = Intent(
                                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                Uri.fromParts("package", context.packageName, null)
                                            ).apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            context.startActivity(intent)
                                        },
                                        onClearHistory = { viewModel.deleteAllConversations() },
                                        onClearMemories = { viewModel.deleteAllMemories() },
                                        onReopenGenderPrompt = { viewModel.reopenGenderPrompt() },
                                        onResetApp = { viewModel.resetApplication() }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Microphone permission rationale dialog
        if (showMicRationale) {
            AlertDialog(
                onDismissRequest = { showMicRationale = false },
                title = { Text("Mikrofon İzni Gerekli") },
                text = { Text(stringResource(id = R.string.permission_mic_rationale)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showMicRationale = false
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null)
                            ).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        }
                    ) {
                        Text("Ayarları Aç")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showMicRationale = false }) {
                        Text("Kapat")
                    }
                }
            )
        }

        // Explicit Screen Capture Consent Dialog (never secretly captures)
        if (showScreenConsent) {
            AlertDialog(
                onDismissRequest = { viewModel.requestScreenCaptureConsent(false) },
                title = { Text("Ekran Analizi İzni") },
                text = {
                    Text(
                        "JARVIS yalnızca sizin açık onayınızla tek bir ekran karesi yakalar ve Gemini Vision ile analiz eder. Arka planda sürekli veya gizli ekran kaydı kesinlikle yapılmaz.\n\nDevam etmek veya galeriden hazır bir ekran görüntüsü seçmek ister misiniz?"
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.requestScreenCaptureConsent(false)
                            val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                            screenCaptureLauncher.launch(mpm.createScreenCaptureIntent())
                        }
                    ) {
                        Text("Ekranı Yakala")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            viewModel.requestScreenCaptureConsent(false)
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) {
                        Text("Görsel Seç")
                    }
                }
            )
        }

        // Entry question: "Erkek misin? Kız mı?"
        if (showGenderPrompt) {
            Dialog(onDismissRequest = {}) {
                GlassPanel(
                    glowAccent = colors.accentGlow,
                    backgroundColor = colors.glassSurfaceStrong,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(22.dp)
                    ) {
                        Text(
                            text = "J.A.R.V.I.S • SES PROFİLİ",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accent
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Erkek misin? Kız mı?",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Seçiminize göre JARVIS ses profili ayarlanacaktır.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { viewModel.selectUserGender(UserGender.MALE) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.accent,
                                    contentColor = colors.deepBackground
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("gender_male_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Man,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Erkek", style = MaterialTheme.typography.titleMedium)
                            }
                            Button(
                                onClick = { viewModel.selectUserGender(UserGender.FEMALE) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.secondaryAccent,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("gender_female_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Woman,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Kız", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}
