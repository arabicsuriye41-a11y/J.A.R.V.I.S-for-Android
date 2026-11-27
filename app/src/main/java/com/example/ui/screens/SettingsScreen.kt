package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SettingsApplications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.ConnectionHealth
import com.example.data.local.AiModelOption
import com.example.data.local.AnimationIntensity
import com.example.data.local.JarvisSettings
import com.example.system.VoiceRuntimeState
import com.example.ui.components.GlassPanel
import com.example.ui.theme.LocalJarvisColors
import com.example.ui.theme.ThemeAccentPreset
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: JarvisSettings,
    connectionHealth: ConnectionHealth,
    voiceState: VoiceRuntimeState,
    hasMicPermission: Boolean,
    hasContactsPermission: Boolean,
    installedAppsCount: Int,
    onUpdateSettings: ((JarvisSettings) -> JarvisSettings) -> Unit,
    onCheckConnection: () -> Unit,
    onTestVoice: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onOpenAppSystemSettings: () -> Unit,
    onClearHistory: () -> Unit,
    onClearMemories: () -> Unit,
    onReopenGenderPrompt: () -> Unit,
    onResetApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalJarvisColors.current
    var showResetDialog by remember { mutableStateOf(false) }
    var showVoiceDropdown by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = "SİSTEM AYARLARI",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )
            Text(
                text = "JARVIS çekirdeği, ses, model ve performans yapılandırması",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }

        // 1. AI Connection & Model
        item {
            SettingsSectionCard(
                title = "YAPAY ZEKA BAĞLANTISI VE MODEL",
                icon = Icons.Outlined.AutoAwesome
            ) {
                val (statusText, statusColor) = when (connectionHealth) {
                    is ConnectionHealth.Checking -> "Gemini bağlantısı doğrulanıyor..." to colors.warning
                    is ConnectionHealth.Connected -> "Bağlı (${connectionHealth.modelId})" to colors.success
                    is ConnectionHealth.Offline -> "İnternet bağlantısı yok" to colors.danger
                    is ConnectionHealth.Error -> connectionHealth.messageTr to colors.danger
                }
                Text(
                    text = "Durum: $statusText",
                    style = MaterialTheme.typography.bodyMedium,
                    color = statusColor
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onCheckConnection,
                    modifier = Modifier.testTag("settings_test_connection_btn")
                ) {
                    Text("Bağlantıyı Yeniden Doğrula")
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Aktif Gemini Modeli",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                AiModelOption.entries.forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onUpdateSettings { it.copy(selectedModelId = option.modelId) }
                            }
                            .padding(vertical = 4.dp)
                    ) {
                        RadioButton(
                            selected = settings.selectedModelId == option.modelId,
                            onClick = { onUpdateSettings { it.copy(selectedModelId = option.modelId) } }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.displayNameTr,
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = option.descriptionTr,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }
        }

        // 2. Voice & Speech Output
        item {
            SettingsSectionCard(
                title = "SESLİ YANIT VE KONUŞMA",
                icon = Icons.Outlined.RecordVoiceOver
            ) {
                SettingsSwitchRow(
                    title = "Yanıtları Otomatik Seslendir",
                    subtitle = "JARVIS yanıtlarını Türkçe sesli olarak okur",
                    checked = settings.autoSpeakResponses,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(autoSpeakResponses = checked) }
                    }
                )
                SettingsSwitchRow(
                    title = "Sessiz Mod (Sustur)",
                    subtitle = "Tüm sesli çıkışları geçici olarak kapatır",
                    checked = settings.isMuted,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(isMuted = checked) }
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Türkçe Ses Seçimi",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                val currentVoiceLabel = voiceState.availableTurkishVoices
                    .firstOrNull { it.name == settings.selectedVoiceName }?.labelTr
                    ?: if (voiceState.availableTurkishVoices.isEmpty()) "Sistem Varsayılan Türkçe Ses"
                    else "Varsayılan (${voiceState.availableTurkishVoices.first().labelTr})"

                OutlinedButton(
                    onClick = { showVoiceDropdown = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(currentVoiceLabel)
                }
                DropdownMenu(
                    expanded = showVoiceDropdown,
                    onDismissRequest = { showVoiceDropdown = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Sistem Varsayılanı") },
                        onClick = {
                            onUpdateSettings { it.copy(selectedVoiceName = "") }
                            showVoiceDropdown = false
                        }
                    )
                    voiceState.availableTurkishVoices.forEach { voice ->
                        DropdownMenuItem(
                            text = { Text(voice.labelTr) },
                            onClick = {
                                onUpdateSettings { it.copy(selectedVoiceName = voice.name) }
                                showVoiceDropdown = false
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Konuşma Hızı: ${(settings.speechRate * 100).roundToInt()}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Slider(
                    value = settings.speechRate,
                    onValueChange = { rate -> onUpdateSettings { it.copy(speechRate = rate) } },
                    valueRange = 0.6f..1.8f
                )

                Text(
                    text = "Ses Seviyesi: ${(settings.speechVolume * 100).roundToInt()}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Slider(
                    value = settings.speechVolume,
                    onValueChange = { vol -> onUpdateSettings { it.copy(speechVolume = vol) } },
                    valueRange = 0.0f..1.0f
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onTestVoice,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Sesi Test Et")
                    }
                    OutlinedButton(
                        onClick = onReopenGenderPrompt,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_reopen_gender_btn")
                    ) {
                        Text("Profil: ${settings.userGender.labelTr}")
                    }
                }
            }
        }

        // 3. Microphone & Voice Modes
        item {
            SettingsSectionCard(
                title = "MİKROFON VE SESLİ ETKİLEŞİM",
                icon = Icons.Outlined.Mic
            ) {
                SettingsSwitchRow(
                    title = "Sürekli Sesli Sohbet Modu",
                    subtitle = "JARVIS konuşmasını bitirdikten sonra mikrofonu otomatik yeniden açar",
                    checked = settings.continuousVoiceMode,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(continuousVoiceMode = checked) }
                    }
                )
                SettingsSwitchRow(
                    title = "\"JARVIS\" Uyandırma Kelimesi (Ön Plan)",
                    subtitle = "Uygulama açıkken \"JARVIS\" dediğinizde dinlemeyi başlatır (pil dostu ön plan modu)",
                    checked = settings.wakeWordEnabled,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(wakeWordEnabled = checked) }
                    }
                )
                Text(
                    text = if (voiceState.speechRecognitionAvailable)
                        "Konuşma Tanıma Servisi: Hazır (tr-TR)"
                    else
                        "Konuşma Tanıma Servisi: Bu cihazda bulunamadı",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (voiceState.speechRecognitionAvailable) colors.success else colors.warning
                )
            }
        }

        // 4. Memory & Privacy
        item {
            SettingsSectionCard(
                title = "HAFIZA VE GİZLİLİK",
                icon = Icons.Outlined.Security
            ) {
                SettingsSwitchRow(
                    title = "Kalıcı Hafıza Sistemi",
                    subtitle = "Tercihlerinizi yerel Room veritabanında hatırlar",
                    checked = settings.memoryEnabled,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(memoryEnabled = checked) }
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onClearHistory,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Sohbetleri Sil")
                    }
                    OutlinedButton(
                        onClick = onClearMemories,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Hafızayı Sil")
                    }
                }
            }
        }

        // 5. Visuals, Theme & Performance
        item {
            SettingsSectionCard(
                title = "GÖRÜNÜM VE PERFORMANS",
                icon = Icons.Outlined.Palette
            ) {
                SettingsSwitchRow(
                    title = "Pil Tasarrufu ve Performans Modu",
                    subtitle = "Arka plan parçacık animasyonlarını azaltır ve ısınmayı önler",
                    checked = settings.batterySaverMode,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(batterySaverMode = checked) }
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Animasyon Yoğunluğu",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                AnimationIntensity.entries.forEach { level ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onUpdateSettings { it.copy(animationIntensity = level) }
                            }
                    ) {
                        RadioButton(
                            selected = settings.animationIntensity == level,
                            onClick = { onUpdateSettings { it.copy(animationIntensity = level) } }
                        )
                        Text(level.labelTr, color = colors.textPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Holografik Tema Vurgusu",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                ThemeAccentPreset.entries.forEach { preset ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onUpdateSettings { it.copy(themeAccent = preset) }
                            }
                    ) {
                        RadioButton(
                            selected = settings.themeAccent == preset,
                            onClick = { onUpdateSettings { it.copy(themeAccent = preset) } }
                        )
                        Text(preset.displayNameTr, color = preset.primary)
                    }
                }
            }
        }

        // 6. Permissions & Device Control
        item {
            SettingsSectionCard(
                title = "İZİNLER VE TELEFON KONTROLÜ",
                icon = Icons.Outlined.SettingsApplications
            ) {
                PermissionStatusRow(
                    label = "Mikrofon İzni",
                    granted = hasMicPermission,
                    onGrant = onRequestMicPermission
                )
                Spacer(modifier = Modifier.height(6.dp))
                PermissionStatusRow(
                    label = "Rehber İzni (WhatsApp Kişi Eşleştirme)",
                    granted = hasContactsPermission,
                    onGrant = onRequestContactsPermission
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Tespit edilen başlatılabilir uygulama sayısı: $installedAppsCount",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(onClick = onOpenAppSystemSettings) {
                    Text("Android Uygulama İzin Ayarlarını Aç")
                }
            }
        }

        // 7. About & Factory Reset
        item {
            SettingsSectionCard(
                title = "JARVIS HAKKINDA VE SIFIRLAMA",
                icon = Icons.Outlined.Info
            ) {
                Text(
                    text = "JARVIS Kişisel Yapay Zeka İşletim Sistemi v1.0",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Gemini çok modlu yapay zeka altyapısı (Firebase AI Logic & App Check), yerel Room hafıza motoru ve Türkçe sesli etkileşim ile güçlendirilmiştir.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { showResetDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.danger,
                        contentColor = colors.deepBackground
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reset_application_btn")
                ) {
                    Icon(Icons.Outlined.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Uygulamayı Sıfırla")
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Uygulamayı Sıfırla") },
            text = {
                Text("Tüm sohbet geçmişi, hafıza kayıtları ve tercihler sıfırlanacaktır. Bu işlem geri alınamaz. Devam edilsin mi?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onResetApp()
                        showResetDialog = false
                    }
                ) {
                    Text("Sıfırla", color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Vazgeç")
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    val colors = LocalJarvisColors.current
    GlassPanel(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accent
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalJarvisColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PermissionStatusRow(
    label: String,
    granted: Boolean,
    onGrant: () -> Unit
) {
    val colors = LocalJarvisColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
            Text(
                text = if (granted) "İzin Verildi" else "İzin Bekleniyor",
                style = MaterialTheme.typography.labelSmall,
                color = if (granted) colors.success else colors.warning
            )
        }
        if (!granted) {
            OutlinedButton(onClick = onGrant) {
                Text("İzin Ver")
            }
        }
    }
}
