package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AiEngineMode
import com.example.data.local.LanguageMode
import com.example.ui.TofikUiState
import com.example.ui.theme.AmberListening
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.ForestCard
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.MintNeon
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianVoid
import java.util.Locale

@Composable
fun SettingsScreen(
    uiState: TofikUiState,
    onLanguageChange: (LanguageMode) -> Unit,
    onAiEngineChange: (AiEngineMode) -> Unit,
    onContinuousChange: (Boolean) -> Unit,
    onAutoSpeakChange: (Boolean) -> Unit,
    onWakeWordChange: (Boolean) -> Unit,
    onSelectVoice: (String) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onSpeechPitchChange: (Float) -> Unit,
    onTestVoice: () -> Unit,
    onRequestPermission: (String) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = uiState.settings
    val perms = uiState.permissions

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF06160C), ObsidianBg, ObsidianVoid)
                )
            )
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Grok AI, Accessibility control, wake word & Android 15 permissions",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 1. Grok AI & Built-in Engine Routing
            item {
                SettingsSectionCard(
                    title = "AI Engine (Grok AI & Fallback)",
                    icon = Icons.Rounded.AutoAwesome
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianBg.copy(alpha = 0.72f),
                        border = BorderStroke(
                            1.dp,
                            if (uiState.isGrokKeyConfigured) EmeraldGlow.copy(alpha = 0.5f) else AmberListening.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (uiState.isGrokKeyConfigured) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                                contentDescription = null,
                                tint = if (uiState.isGrokKeyConfigured) MintNeon else AmberListening,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (uiState.isGrokKeyConfigured) {
                                    "xAI Grok API key detected (grok-4.7 active)."
                                } else {
                                    "XAI_API_KEY not configured yet. Add it in AI Studio Secrets panel to enable Grok AI. Built-in AI is currently active in Auto mode."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (uiState.isGrokKeyConfigured) MintNeon else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AiEngineMode.entries.forEach { mode ->
                            val selected = settings.aiEngineMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { onAiEngineChange(mode) },
                                label = { Text(mode.shortTag) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldContainer,
                                    selectedLabelColor = MintNeon,
                                    containerColor = ObsidianBg,
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = ForestOutline,
                                    selectedBorderColor = EmeraldGlow
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ai_mode_${mode.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // 2. Native Android Accessibility Screen Control
            item {
                SettingsSectionCard(
                    title = "Accessibility Screen Control",
                    icon = Icons.Rounded.AccessibilityNew
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (uiState.isAccessibilityEnabled) {
                                    "Service Active"
                                } else {
                                    "Service Disabled"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = if (uiState.isAccessibilityEnabled) MintNeon else AmberListening
                            )
                            Text(
                                text = "Enables voice tap, scroll, type, Back, Home & Recents.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (uiState.isAccessibilityEnabled) EmeraldContainer else AmberListening.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = if (uiState.isAccessibilityEnabled) "ON" else "OFF",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (uiState.isAccessibilityEnabled) MintNeon else AmberListening,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Privacy guarantee: Screen text is inspected only on-device to execute your command and is never stored or uploaded.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = onOpenAccessibilitySettings,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldGlow,
                            contentColor = ObsidianVoid
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_accessibility_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccessibilityNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (uiState.isAccessibilityEnabled) "Manage Accessibility Service" else "Enable Accessibility Service",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // 3. Wake Word & Background Service
            item {
                SettingsSectionCard(
                    title = "Wake Word (\"Hey Tofik\")",
                    icon = Icons.Rounded.Hearing
                ) {
                    SettingsToggleRow(
                        title = "Background \"Hey Tofik\" Listener",
                        subtitle = if (uiState.isWakeWordRunning) {
                            "Foreground microphone service is active"
                        } else {
                            "Uses an Android foreground service notification"
                        },
                        checked = settings.wakeWordEnabled,
                        onCheckedChange = onWakeWordChange,
                        testTag = "wake_word_switch"
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianBg.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, AmberListening.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = AmberListening,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Android 15 & OPPO/ColorOS note: Background microphone listening shows a persistent notification and may pause if battery optimization restricts the app. Choose Unrestricted battery usage for best reliability.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = onOpenBatterySettings,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ForestOutline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("battery_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BatteryChargingFull,
                            contentDescription = null,
                            tint = EmeraldGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open Battery Optimization Settings", color = MintNeon)
                    }
                }
            }

            // 4. Conversation & Language
            item {
                SettingsSectionCard(
                    title = "Conversation & Language",
                    icon = Icons.Rounded.RecordVoiceOver
                ) {
                    Text(
                        text = "Voice Recognition Language",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LanguageMode.entries.forEach { mode ->
                            val selected = settings.languageMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { onLanguageChange(mode) },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldContainer,
                                    selectedLabelColor = MintNeon,
                                    containerColor = ObsidianBg,
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = ForestOutline,
                                    selectedBorderColor = EmeraldGlow
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("lang_chip_${mode.name.lowercase()}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    SettingsToggleRow(
                        title = "Continuous Conversation",
                        subtitle = "Automatically listen again after AI finishes speaking",
                        checked = settings.continuousConversation,
                        onCheckedChange = onContinuousChange,
                        testTag = "continuous_switch"
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    SettingsToggleRow(
                        title = "Speak Replies Aloud",
                        subtitle = "Use natural Hindi female text-to-speech voice",
                        checked = settings.autoSpeakReplies,
                        onCheckedChange = onAutoSpeakChange,
                        testTag = "autospeak_switch"
                    )
                }
            }

            // 5. Hindi Female Voice Studio
            item {
                SettingsSectionCard(
                    title = "Hindi Female Voice Studio",
                    icon = Icons.AutoMirrored.Rounded.VolumeUp
                ) {
                    Text(
                        text = "Active Voice: ${uiState.activeVoiceLabel}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MintNeon
                    )

                    if (uiState.availableVoices.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.availableVoices.take(6).forEach { voice ->
                                val isSelected = settings.selectedVoiceName == voice.name
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) EmeraldContainer else ObsidianBg.copy(alpha = 0.7f),
                                    border = BorderStroke(1.dp, if (isSelected) EmeraldGlow else ForestOutline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectVoice(voice.name) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = voice.displayLabel,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isSelected) MintNeon else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Selected",
                                                tint = EmeraldGlow,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Using system default Hindi/Indian English TTS voice. Install Google Speech Services Hindi voice pack for additional female voices.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Speech Rate: ${String.format(Locale.US, "%.2fx", settings.speechRate)}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = settings.speechRate,
                        onValueChange = onSpeechRateChange,
                        valueRange = 0.65f..1.45f,
                        colors = SliderDefaults.colors(
                            thumbColor = MintNeon,
                            activeTrackColor = EmeraldGlow,
                            inactiveTrackColor = ForestOutline
                        )
                    )

                    Text(
                        text = "Voice Pitch: ${String.format(Locale.US, "%.2fx", settings.speechPitch)}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = settings.speechPitch,
                        onValueChange = onSpeechPitchChange,
                        valueRange = 0.75f..1.35f,
                        colors = SliderDefaults.colors(
                            thumbColor = MintNeon,
                            activeTrackColor = EmeraldGlow,
                            inactiveTrackColor = ForestOutline
                        )
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Button(
                        onClick = onTestVoice,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldGlow,
                            contentColor = ObsidianVoid
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("test_voice_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Test Hindi Female Voice", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // 6. Permissions Health Card
            item {
                SettingsSectionCard(
                    title = "Android Permissions",
                    icon = Icons.Rounded.Shield
                ) {
                    PermissionRow(
                        icon = Icons.Rounded.Mic,
                        title = "Microphone",
                        subtitle = "Voice commands & Hey Tofik",
                        granted = perms.microphone,
                        onRequest = { onRequestPermission(Manifest.permission.RECORD_AUDIO) }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PermissionRow(
                        icon = Icons.Rounded.Contacts,
                        title = "Contacts",
                        subtitle = "Find Papa, Mummy & saved names",
                        granted = perms.contacts,
                        onRequest = { onRequestPermission(Manifest.permission.READ_CONTACTS) }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PermissionRow(
                        icon = Icons.Rounded.Call,
                        title = "Phone Call",
                        subtitle = "Optional direct call after confirmation",
                        granted = perms.callPhone,
                        onRequest = { onRequestPermission(Manifest.permission.CALL_PHONE) }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PermissionRow(
                        icon = Icons.Rounded.FlashlightOn,
                        title = "Camera (Torch)",
                        subtitle = "Flashlight control when needed",
                        granted = perms.camera,
                        onRequest = { onRequestPermission(Manifest.permission.CAMERA) }
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Spacer(modifier = Modifier.height(8.dp))
                        PermissionRow(
                            icon = Icons.Rounded.Notifications,
                            title = "Notifications",
                            subtitle = "Required for Hey Tofik background indicator",
                            granted = perms.notifications,
                            onRequest = { onRequestPermission(Manifest.permission.POST_NOTIFICATIONS) }
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = onOpenAppSettings,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ForestOutline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            tint = EmeraldGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open App Permissions in Settings", color = MintNeon)
                    }
                }
            }

            // 7. Safety & Privacy
            item {
                SettingsSectionCard(
                    title = "Safety & Privacy",
                    icon = Icons.Rounded.Lock
                ) {
                    Text(
                        text = "• Safe Calling & Screen Guard: Always confirms phone calls and sensitive taps (Send, Pay, Delete) before executing.\n• On-Device Storage: Conversation history stays private in Room on your phone.\n• Transparent Secrets: Grok API key is injected securely at build time via AI Studio Secrets.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onClearHistory,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CoralAlert.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralAlert),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Clear Local Conversation History")
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(10.dp)) }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ForestCard,
        border = BorderStroke(1.dp, ForestOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EmeraldContainer,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MintNeon,
                        modifier = Modifier.padding(8.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianVoid,
                checkedTrackColor = EmeraldGlow,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedTrackColor = ObsidianBg,
                uncheckedBorderColor = ForestOutline
            )
        )
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onRequest: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianBg.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, if (granted) EmeraldGlow.copy(alpha = 0.35f) else ForestOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) MintNeon else AmberListening,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (granted) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EmeraldContainer
                ) {
                    Text(
                        text = "GRANTED",
                        style = MaterialTheme.typography.labelSmall,
                        color = MintNeon,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            } else {
                Button(
                    onClick = onRequest,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldGlow,
                        contentColor = ObsidianVoid
                    ),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Grant", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
