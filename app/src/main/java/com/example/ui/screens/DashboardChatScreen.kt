package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ScreenshotMonitor
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ai.ConnectionHealth
import com.example.data.local.ActionStatus
import com.example.data.local.AiModelOption
import com.example.data.local.JarvisSettings
import com.example.data.local.MessageEntity
import com.example.data.local.MessageRole
import com.example.system.VoiceRuntimeState
import com.example.ui.components.GlassPanel
import com.example.ui.components.JarvisCoreOrb
import com.example.ui.components.MarkdownText
import com.example.ui.components.ScreenAnalysisPromptCard
import com.example.ui.components.SoundWaveform
import com.example.ui.components.WhatsAppConfirmationCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalJarvisColors
import com.example.viewmodel.JarvisCoreState
import com.example.viewmodel.PendingAttachment
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun DashboardChatScreen(
    coreState: JarvisCoreState,
    connectionHealth: ConnectionHealth,
    settings: JarvisSettings,
    voiceState: VoiceRuntimeState,
    messages: List<MessageEntity>,
    streamingText: String?,
    isGenerating: Boolean,
    pendingAttachment: PendingAttachment?,
    installedAppsCount: Int,
    memoriesCount: Int,
    onSendMessage: (String) -> Unit,
    onStopGeneration: () -> Unit,
    onRegenerate: (Long) -> Unit,
    onNewChat: () -> Unit,
    onMicClick: () -> Unit,
    onStopSpeaking: () -> Unit,
    onSpeakMessage: (String) -> Unit,
    onToggleMute: () -> Unit,
    onToggleContinuousVoice: () -> Unit,
    onPickImage: () -> Unit,
    onRequestScreenCapture: () -> Unit,
    onClearAttachment: () -> Unit,
    onRetryConnection: () -> Unit,
    onConfirmWhatsApp: (Long, String, String, String) -> Unit,
    onCancelAction: (Long) -> Unit,
    onDismissScreenPrompt: (Long) -> Unit,
    onRequestContactsPermission: () -> Unit,
    onShowNotice: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalJarvisColors.current
    var inputText by rememberSaveable { mutableStateOf("") }
    var coreExpanded by rememberSaveable { mutableStateOf(true) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, streamingText) {
        val total = messages.size + if (streamingText != null) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 720.dp

        if (isWideScreen) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Left Command Pane on Tablets/Foldables
                GlassPanel(
                    modifier = Modifier
                        .width(320.dp)
                        .fillMaxHeight()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    ) {
                        CommandHudHeader(
                            nowMillis = nowMillis,
                            connectionHealth = connectionHealth,
                            settings = settings,
                            isSpeaking = voiceState.isSpeaking,
                            onRetryConnection = onRetryConnection,
                            onNewChat = onNewChat,
                            onToggleMute = onToggleMute,
                            onStopSpeaking = onStopSpeaking
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        JarvisCoreOrb(
                            coreState = coreState,
                            rmsAmplitude = voiceState.rmsAmplitude,
                            animationIntensity = settings.animationIntensity,
                            batterySaverMode = settings.batterySaverMode,
                            orbSize = 190.dp,
                            onClick = onMicClick
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        if (voiceState.isListening || voiceState.isSpeaking || voiceState.isWakeListening) {
                            SoundWaveform(
                                isActive = true,
                                amplitude = if (voiceState.isListening) voiceState.rmsAmplitude else 0.72f,
                                color = if (voiceState.isSpeaking) colors.accent else colors.accentGlow
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        TelemetryRow(
                            modelName = AiModelOption.fromId(settings.selectedModelId).displayNameTr,
                            appsCount = installedAppsCount,
                            memoriesCount = memoriesCount
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        QuickActionBar(
                            continuousVoiceMode = settings.continuousVoiceMode,
                            onQuickCommand = onSendMessage,
                            onPickImage = onPickImage,
                            onScreenCapture = onRequestScreenCapture,
                            onToggleContinuousVoice = onToggleContinuousVoice
                        )
                    }
                }

                // Right Chat Pane
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    ChatStreamArea(
                        messages = messages,
                        streamingText = streamingText,
                        isGenerating = isGenerating,
                        listState = listState,
                        onSpeakMessage = onSpeakMessage,
                        onRegenerate = onRegenerate,
                        onConfirmWhatsApp = onConfirmWhatsApp,
                        onCancelAction = onCancelAction,
                        onCaptureLiveScreen = onRequestScreenCapture,
                        onPickScreenshot = onPickImage,
                        onDismissScreenPrompt = onDismissScreenPrompt,
                        onRequestContactsPermission = onRequestContactsPermission,
                        onShowNotice = onShowNotice,
                        onQuickPrompt = onSendMessage,
                        modifier = Modifier.weight(1f)
                    )
                    ChatInputDock(
                        inputText = inputText,
                        onInputChange = { inputText = it },
                        isGenerating = isGenerating,
                        voiceState = voiceState,
                        pendingAttachment = pendingAttachment,
                        onClearAttachment = onClearAttachment,
                        onPickImage = onPickImage,
                        onRequestScreenCapture = onRequestScreenCapture,
                        onMicClick = onMicClick,
                        onSend = {
                            val toSend = inputText
                            inputText = ""
                            onSendMessage(toSend)
                        },
                        onStopGeneration = onStopGeneration
                    )
                }
            }
        } else {
            // Compact Portrait Phone Layout
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp)
            ) {
                Spacer(modifier = Modifier.height(6.dp))
                CommandHudHeader(
                    nowMillis = nowMillis,
                    connectionHealth = connectionHealth,
                    settings = settings,
                    isSpeaking = voiceState.isSpeaking,
                    onRetryConnection = onRetryConnection,
                    onNewChat = onNewChat,
                    onToggleMute = onToggleMute,
                    onStopSpeaking = onStopSpeaking
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Core Orb Panel (Collapsible for long chat reading)
                GlassPanel(
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = when {
                                    voiceState.isListening -> "Sizi dinliyorum..."
                                    voiceState.isWakeListening -> "\"JARVIS\" komutu bekleniyor"
                                    voiceState.isSpeaking -> "Sesli yanıt veriliyor..."
                                    isGenerating -> "Nöral işlem sürüyor..."
                                    else -> "Çekirdek Çevrimiçi"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accent
                            )
                            IconButton(
                                onClick = { coreExpanded = !coreExpanded },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("toggle_core_panel_btn")
                            ) {
                                Icon(
                                    imageVector = if (coreExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = if (coreExpanded) "Çekirdeği küçült" else "Çekirdeği büyüt",
                                    tint = colors.textSecondary
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = coreExpanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                JarvisCoreOrb(
                                    coreState = coreState,
                                    rmsAmplitude = voiceState.rmsAmplitude,
                                    animationIntensity = settings.animationIntensity,
                                    batterySaverMode = settings.batterySaverMode,
                                    orbSize = if (messages.isEmpty()) 164.dp else 124.dp,
                                    onClick = onMicClick
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                TelemetryRow(
                                    modelName = AiModelOption.fromId(settings.selectedModelId).displayNameTr,
                                    appsCount = installedAppsCount,
                                    memoriesCount = memoriesCount
                                )
                            }
                        }

                        if (!coreExpanded) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                JarvisCoreOrb(
                                    coreState = coreState,
                                    rmsAmplitude = voiceState.rmsAmplitude,
                                    animationIntensity = settings.animationIntensity,
                                    batterySaverMode = settings.batterySaverMode,
                                    orbSize = 56.dp,
                                    onClick = onMicClick
                                )
                                SoundWaveform(
                                    isActive = voiceState.isListening || voiceState.isSpeaking || isGenerating,
                                    amplitude = if (voiceState.isListening) voiceState.rmsAmplitude else 0.65f,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                QuickActionBar(
                    continuousVoiceMode = settings.continuousVoiceMode,
                    onQuickCommand = onSendMessage,
                    onPickImage = onPickImage,
                    onScreenCapture = onRequestScreenCapture,
                    onToggleContinuousVoice = onToggleContinuousVoice
                )

                Spacer(modifier = Modifier.height(6.dp))

                ChatStreamArea(
                    messages = messages,
                    streamingText = streamingText,
                    isGenerating = isGenerating,
                    listState = listState,
                    onSpeakMessage = onSpeakMessage,
                    onRegenerate = onRegenerate,
                    onConfirmWhatsApp = onConfirmWhatsApp,
                    onCancelAction = onCancelAction,
                    onCaptureLiveScreen = onRequestScreenCapture,
                    onPickScreenshot = onPickImage,
                    onDismissScreenPrompt = onDismissScreenPrompt,
                    onRequestContactsPermission = onRequestContactsPermission,
                    onShowNotice = onShowNotice,
                    onQuickPrompt = onSendMessage,
                    modifier = Modifier.weight(1f)
                )

                ChatInputDock(
                    inputText = inputText,
                    onInputChange = { inputText = it },
                    isGenerating = isGenerating,
                    voiceState = voiceState,
                    pendingAttachment = pendingAttachment,
                    onClearAttachment = onClearAttachment,
                    onPickImage = onPickImage,
                    onRequestScreenCapture = onRequestScreenCapture,
                    onMicClick = onMicClick,
                    onSend = {
                        val toSend = inputText
                        inputText = ""
                        onSendMessage(toSend)
                    },
                    onStopGeneration = onStopGeneration
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun CommandHudHeader(
    nowMillis: Long,
    connectionHealth: ConnectionHealth,
    settings: JarvisSettings,
    isSpeaking: Boolean,
    onRetryConnection: () -> Unit,
    onNewChat: () -> Unit,
    onToggleMute: () -> Unit,
    onStopSpeaking: () -> Unit
) {
    val colors = LocalJarvisColors.current
    val trLocale = remember { Locale.forLanguageTag("tr-TR") }
    val timeStr = remember(nowMillis / 1000L) {
        SimpleDateFormat("HH:mm:ss", trLocale).format(Date(nowMillis))
    }
    val dateStr = remember(nowMillis / 60000L) {
        SimpleDateFormat("d MMMM yyyy, EEEE", trLocale).format(Date(nowMillis))
    }
    val greeting = remember(nowMillis / 60000L) {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when (hour) {
            in 5..11 -> "Günaydın"
            in 12..17 -> "İyi günler"
            in 18..21 -> "İyi akşamlar"
            else -> "İyi geceler"
        }
    }

    val (connLabel, connColor) = when (connectionHealth) {
        is ConnectionHealth.Checking -> "Bağlanıyor..." to colors.warning
        is ConnectionHealth.Connected -> "Gemini Bağlı" to colors.success
        is ConnectionHealth.Offline -> "Çevrimdışı" to colors.danger
        is ConnectionHealth.Error -> "Bağlantı Hatası" to colors.danger
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$greeting, Efendim",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = timeStr,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.accent
                    )
                    Text(
                        text = "•  $dateStr",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isSpeaking) {
                    IconButton(
                        onClick = onStopSpeaking,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("stop_speaking_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.StopCircle,
                            contentDescription = "Konuşmayı durdur",
                            tint = colors.warning
                        )
                    }
                }
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_mute_btn")
                ) {
                    Icon(
                        imageVector = if (settings.isMuted) Icons.AutoMirrored.Outlined.VolumeOff
                        else Icons.AutoMirrored.Outlined.VolumeUp,
                        contentDescription = if (settings.isMuted) "Sesi aç" else "Sessize al",
                        tint = if (settings.isMuted) colors.textMuted else colors.accent
                    )
                }
                IconButton(
                    onClick = onNewChat,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("new_chat_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AddComment,
                        contentDescription = "Yeni sohbet",
                        tint = colors.accent
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = connColor.copy(alpha = 0.14f),
                border = androidx.compose.foundation.BorderStroke(1.dp, connColor.copy(alpha = 0.45f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onRetryConnection)
                    .testTag("connection_status_pill")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(connColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = connLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = connColor
                    )
                }
            }

            if (connectionHealth is ConnectionHealth.Error) {
                Text(
                    text = connectionHealth.messageTr,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.danger,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TelemetryRow(
    modelName: String,
    appsCount: Int,
    memoriesCount: Int
) {
    val colors = LocalJarvisColors.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        TelemetryChip(
            label = "MODEL",
            value = modelName.removePrefix("Gemini "),
            modifier = Modifier.weight(1.2f)
        )
        TelemetryChip(
            label = "UYGULAMA",
            value = "$appsCount",
            modifier = Modifier.weight(0.8f)
        )
        TelemetryChip(
            label = "HAFIZA",
            value = "$memoriesCount",
            modifier = Modifier.weight(0.8f)
        )
    }
}

@Composable
private fun TelemetryChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalJarvisColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.accent.copy(alpha = 0.07f))
            .border(1.dp, colors.subtleBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 6.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickActionBar(
    continuousVoiceMode: Boolean,
    onQuickCommand: (String) -> Unit,
    onPickImage: () -> Unit,
    onScreenCapture: () -> Unit,
    onToggleContinuousVoice: () -> Unit
) {
    val colors = LocalJarvisColors.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        QuickChip(
            icon = Icons.Outlined.ScreenshotMonitor,
            label = "Ekran Analizi",
            onClick = onScreenCapture,
            testTag = "quick_screen_analysis"
        )
        QuickChip(
            icon = Icons.Outlined.ImageSearch,
            label = "Görsel Seç",
            onClick = onPickImage,
            testTag = "quick_pick_image"
        )
        QuickChip(
            icon = Icons.Default.GraphicEq,
            label = if (continuousVoiceMode) "Sürekli Ses: Açık" else "Sürekli Ses",
            highlighted = continuousVoiceMode,
            onClick = onToggleContinuousVoice,
            testTag = "quick_continuous_voice"
        )
        QuickChip(
            icon = Icons.Outlined.PlayCircle,
            label = "YouTube",
            onClick = { onQuickCommand("YouTube'u aç") },
            testTag = "quick_youtube"
        )
        QuickChip(
            icon = Icons.Outlined.MusicNote,
            label = "Spotify",
            onClick = { onQuickCommand("Spotify'ı aç") },
            testTag = "quick_spotify"
        )
        QuickChip(
            icon = Icons.Outlined.CameraAlt,
            label = "Kamera",
            onClick = { onQuickCommand("Kamerayı aç") },
            testTag = "quick_camera"
        )
        QuickChip(
            icon = Icons.Outlined.Settings,
            label = "Ayarlar",
            onClick = { onQuickCommand("Ayarları aç") },
            testTag = "quick_android_settings"
        )
    }
}

@Composable
private fun QuickChip(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = LocalJarvisColors.current
    AssistChip(
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (highlighted) colors.deepBackground else colors.textPrimary
            )
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) colors.deepBackground else colors.accent,
                modifier = Modifier.size(17.dp)
            )
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = if (highlighted) colors.accent else colors.glassSurfaceStrong
        ),
        border = AssistChipDefaults.assistChipBorder(
            enabled = true,
            borderColor = if (highlighted) colors.accent else colors.glassBorder
        ),
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
private fun ChatStreamArea(
    messages: List<MessageEntity>,
    streamingText: String?,
    isGenerating: Boolean,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onSpeakMessage: (String) -> Unit,
    onRegenerate: (Long) -> Unit,
    onConfirmWhatsApp: (Long, String, String, String) -> Unit,
    onCancelAction: (Long) -> Unit,
    onCaptureLiveScreen: () -> Unit,
    onPickScreenshot: () -> Unit,
    onDismissScreenPrompt: (Long) -> Unit,
    onRequestContactsPermission: () -> Unit,
    onShowNotice: (String) -> Unit,
    onQuickPrompt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalJarvisColors.current
    if (messages.isEmpty() && streamingText == null) {
        Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
        ) {
            GlassPanel(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "SİSTEM HAZIR — DOĞAL TÜRKÇE KOMUTLAR",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accent
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Ben JARVIS. Konuşabilir, yazabilir, görsel yükleyebilir veya telefonunuzdaki uygulamaları yönetebilirsiniz.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val suggestions = listOf(
                        "YouTube'da Minecraft videoları ara",
                        "Spotify'da Hayalet Sevgilim şarkısını bul",
                        "Bugün verimli çalışmam için plan yap"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        suggestions.forEach { sample ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.accent.copy(alpha = 0.08f),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    colors.accent.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onQuickPrompt(sample) }
                            ) {
                                Text(
                                    text = "“$sample”",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.accentGlow,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    } else {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = modifier.fillMaxWidth()
        ) {
            items(messages, key = { it.id }) { msg ->
                ChatMessageBubble(
                    message = msg,
                    onSpeak = { onSpeakMessage(msg.content) },
                    onRegenerate = { onRegenerate(msg.id) },
                    onConfirmWhatsApp = { r, p, m -> onConfirmWhatsApp(msg.id, r, p, m) },
                    onCancelAction = { onCancelAction(msg.id) },
                    onCaptureLiveScreen = onCaptureLiveScreen,
                    onPickScreenshot = onPickScreenshot,
                    onDismissScreenPrompt = { onDismissScreenPrompt(msg.id) },
                    onRequestContactsPermission = onRequestContactsPermission,
                    onShowNotice = onShowNotice
                )
            }

            if (streamingText != null) {
                item(key = "streaming_bubble") {
                    StreamingAssistantBubble(
                        partialText = streamingText,
                        isLoading = isGenerating && streamingText.isEmpty()
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: MessageEntity,
    onSpeak: () -> Unit,
    onRegenerate: () -> Unit,
    onConfirmWhatsApp: (String, String, String) -> Unit,
    onCancelAction: () -> Unit,
    onCaptureLiveScreen: () -> Unit,
    onPickScreenshot: () -> Unit,
    onDismissScreenPrompt: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onShowNotice: (String) -> Unit
) {
    val colors = LocalJarvisColors.current
    val isUser = message.role == MessageRole.USER
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val timeStr = remember(message.timestamp) {
        SimpleDateFormat("HH:mm", Locale.forLanguageTag("tr-TR")).format(Date(message.timestamp))
    }

    Column(
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
        modifier = Modifier.fillMaxWidth()
    ) {
        if (isUser) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 4.dp,
                    bottomStart = 18.dp,
                    bottomEnd = 18.dp
                ),
                color = colors.secondaryAccent.copy(alpha = 0.24f),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    colors.accent.copy(alpha = 0.42f)
                ),
                modifier = Modifier.widthIn(max = 340.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    if (!message.imageUriString.isNullOrBlank()) {
                        AsyncImage(
                            model = Uri.parse(message.imageUriString),
                            contentDescription = "Eklenen görsel",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = timeStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }
        } else {
            GlassPanel(
                glowAccent = if (message.isError) colors.danger else colors.accent,
                shape = RoundedCornerShape(
                    topStart = 4.dp,
                    topEnd = 18.dp,
                    bottomStart = 18.dp,
                    bottomEnd = 18.dp
                ),
                modifier = Modifier.widthIn(max = 540.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (message.isError) "JARVIS • UYARI" else "JARVIS",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (message.isError) colors.danger else colors.accent
                        )
                        Text(
                            text = timeStr,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    MarkdownText(
                        markdown = message.content,
                        textColor = if (message.isError) colors.danger.copy(alpha = 0.95f) else colors.textPrimary,
                        onCodeCopied = { onShowNotice("Kod panoya kopyalandı.") }
                    )

                    if (message.actionStatus == ActionStatus.PENDING_CONFIRMATION) {
                        Spacer(modifier = Modifier.height(10.dp))
                        when (message.actionType) {
                            "WHATSAPP_MESSAGE" -> {
                                WhatsAppConfirmationCard(
                                    payloadJson = message.actionPayload.orEmpty(),
                                    onConfirm = onConfirmWhatsApp,
                                    onCancel = onCancelAction,
                                    onRequestContactsPermission = onRequestContactsPermission
                                )
                            }
                            "SCREEN_ANALYSIS_PROMPT" -> {
                                ScreenAnalysisPromptCard(
                                    onCaptureLiveScreen = onCaptureLiveScreen,
                                    onPickScreenshot = onPickScreenshot,
                                    onDismiss = onDismissScreenPrompt
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(message.content))
                                onShowNotice("Yanıt panoya kopyalandı.")
                            },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Yanıtı kopyala",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        IconButton(
                            onClick = onSpeak,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                                contentDescription = "Yanıtı sesli oynat",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onRegenerate,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Yanıtı yeniden oluştur",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingAssistantBubble(
    partialText: String,
    isLoading: Boolean
) {
    val colors = LocalJarvisColors.current
    GlassPanel(
        glowAccent = colors.accentGlow,
        shape = RoundedCornerShape(
            topStart = 4.dp,
            topEnd = 18.dp,
            bottomStart = 18.dp,
            bottomEnd = 18.dp
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "JARVIS • YAZIYOR...",
                style = MaterialTheme.typography.labelSmall,
                color = colors.accentGlow
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (isLoading) {
                SoundWaveform(
                    isActive = true,
                    amplitude = 0.6f,
                    color = colors.accent
                )
            } else {
                MarkdownText(markdown = "$partialText ▊")
            }
        }
    }
}

@Composable
private fun ChatInputDock(
    inputText: String,
    onInputChange: (String) -> Unit,
    isGenerating: Boolean,
    voiceState: VoiceRuntimeState,
    pendingAttachment: PendingAttachment?,
    onClearAttachment: () -> Unit,
    onPickImage: () -> Unit,
    onRequestScreenCapture: () -> Unit,
    onMicClick: () -> Unit,
    onSend: () -> Unit,
    onStopGeneration: () -> Unit
) {
    val colors = LocalJarvisColors.current

    Column(modifier = Modifier.fillMaxWidth()) {
        if (voiceState.isListening) {
            GlassPanel(
                glowAccent = colors.accentGlow,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "MİKROFON AKTİF — DİNLENİYOR",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentGlow
                        )
                        Text(
                            text = "Durdurmak için mikrofona dokunun",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    SoundWaveform(
                        isActive = true,
                        amplitude = voiceState.rmsAmplitude,
                        color = colors.accentGlow
                    )
                    if (voiceState.partialTranscript.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = voiceState.partialTranscript,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        }

        if (pendingAttachment != null) {
            GlassPanel(
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(8.dp)
                ) {
                    Image(
                        bitmap = pendingAttachment.bitmap.asImageBitmap(),
                        contentDescription = pendingAttachment.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pendingAttachment.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Gönderdiğinizde Gemini Vision ile analiz edilecek",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                    IconButton(onClick = onClearAttachment) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Eki kaldır",
                            tint = colors.textSecondary
                        )
                    }
                }
            }
        }

        GlassPanel(
            shape = RoundedCornerShape(22.dp),
            backgroundColor = colors.glassSurfaceStrong,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                IconButton(
                    onClick = onPickImage,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("attach_image_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ImageSearch,
                        contentDescription = "Görsel veya ekran görüntüsü ekle",
                        tint = colors.accent
                    )
                }

                IconButton(
                    onClick = onRequestScreenCapture,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("capture_screen_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ScreenshotMonitor,
                        contentDescription = "Ekranı yakala ve analiz et",
                        tint = colors.accent
                    )
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    placeholder = {
                        Text(
                            text = "JARVIS'e sor veya komut ver...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textMuted
                        )
                    },
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (inputText.isNotBlank() || pendingAttachment != null) {
                                onSend()
                            }
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        cursorColor = colors.accent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .onPreviewKeyEvent { keyEvent ->
                            if (keyEvent.type == KeyEventType.KeyDown &&
                                keyEvent.key == Key.Enter &&
                                !keyEvent.isShiftPressed
                            ) {
                                if (inputText.isNotBlank() || pendingAttachment != null) {
                                    onSend()
                                }
                                true
                            } else {
                                false
                            }
                        }
                        .testTag("chat_input_field")
                )

                // Animated Microphone Button
                Surface(
                    shape = CircleShape,
                    color = if (voiceState.isListening) colors.accentGlow else colors.accent.copy(alpha = 0.16f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (voiceState.isListening) Color.White else colors.accent.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onMicClick)
                        .testTag("mic_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (voiceState.isListening) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = if (voiceState.isListening) "Dinlemeyi durdur" else "Sesli komut başlat",
                            tint = if (voiceState.isListening) colors.deepBackground else colors.accent
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Send or Stop Generation Button
                val canSend = inputText.isNotBlank() || pendingAttachment != null
                Surface(
                    shape = CircleShape,
                    color = when {
                        isGenerating -> colors.danger
                        canSend -> colors.accent
                        else -> colors.accent.copy(alpha = 0.14f)
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = isGenerating || canSend) {
                            if (isGenerating) onStopGeneration() else onSend()
                        }
                        .testTag(if (isGenerating) "stop_generation_btn" else "send_message_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isGenerating) Icons.Default.Stop else Icons.AutoMirrored.Filled.Send,
                            contentDescription = if (isGenerating) "Yanıtı durdur" else "Gönder",
                            tint = if (isGenerating || canSend) colors.deepBackground else colors.textMuted
                        )
                    }
                }
            }
        }
    }
}
