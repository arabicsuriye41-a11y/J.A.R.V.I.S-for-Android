package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.ScreenshotMonitor
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalJarvisColors
import org.json.JSONObject

@Composable
fun WhatsAppConfirmationCard(
    payloadJson: String,
    onConfirm: (recipient: String, phone: String, message: String) -> Unit,
    onCancel: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalJarvisColors.current
    val parsed = remember(payloadJson) {
        try {
            JSONObject(payloadJson)
        } catch (_: Exception) {
            JSONObject()
        }
    }
    var recipient by remember(payloadJson) {
        mutableStateOf(parsed.optString("recipient", "Alıcı"))
    }
    val phone = remember(payloadJson) { parsed.optString("phone", "") }
    val hasContactsPerm = remember(payloadJson) { parsed.optBoolean("hasContactsPerm", true) }
    var message by remember(payloadJson) {
        mutableStateOf(parsed.optString("message", ""))
    }

    GlassPanel(
        glowAccent = colors.warning,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "WHATSAPP GÖNDERİM ONAYI",
                style = MaterialTheme.typography.labelSmall,
                color = colors.warning
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (phone.isNotBlank()) "Alıcı: $recipient ($phone)" else "Alıcı: $recipient",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
            if (!hasContactsPerm && phone.isBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onRequestContactsPermission,
                    modifier = Modifier.testTag("grant_contacts_button")
                ) {
                    Text("Kişi Eşleştirme İçin Rehber İzni Ver")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                label = { Text("Gönderilecek Mesaj") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.subtleBorder,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("whatsapp_confirm_message_input")
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("whatsapp_cancel_button")
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("İptal Et")
                }
                Button(
                    onClick = { onConfirm(recipient, phone, message) },
                    enabled = message.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.success,
                        contentColor = colors.deepBackground
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("whatsapp_confirm_send_button")
                ) {
                    Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Onayla ve Aç")
                }
            }
        }
    }
}

@Composable
fun ScreenAnalysisPromptCard(
    onCaptureLiveScreen: () -> Unit,
    onPickScreenshot: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalJarvisColors.current
    GlassPanel(
        glowAccent = colors.accent,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "AÇIK İZİNLİ EKRAN ANALİZİ",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accent
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "JARVIS asla gizli ekran görüntüsü almaz. Analiz yöntemini seçin:",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onCaptureLiveScreen,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("capture_live_screen_btn")
                ) {
                    Icon(Icons.Outlined.ScreenshotMonitor, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ekranı Yakala")
                }
                OutlinedButton(
                    onClick = onPickScreenshot,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pick_screenshot_btn")
                ) {
                    Icon(Icons.Outlined.ImageSearch, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Görsel Seç")
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Kapat")
            }
        }
    }
}
