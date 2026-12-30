package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.LanguageMode
import com.example.ui.OrbMode
import com.example.ui.TofikUiState
import com.example.ui.components.GlowingMicOrb
import com.example.ui.components.LiveControlStrip
import com.example.ui.components.SafetyConfirmationCard
import com.example.ui.theme.AmberListening
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanSpeaking
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.ForestCard
import com.example.ui.theme.ForestCardElevated
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.MintNeon
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianVoid

private data class QuickChipItem(
    val id: String,
    val label: String,
    val command: String,
    val icon: ImageVector
)

@Composable
fun VoiceHomeScreen(
    uiState: TofikUiState,
    onMicClick: () -> Unit,
    onSubmitText: (String) -> Unit,
    onCycleLanguage: () -> Unit,
    onReplayReply: () -> Unit,
    onStopAudio: () -> Unit,
    onConfirmAction: () -> Unit,
    onCancelAction: () -> Unit,
    onToggleTorch: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onVolumeDown: () -> Unit,
    onToggleMute: () -> Unit,
    onVolumeUp: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var typedInput by rememberSaveable { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()

    val quickChips = listOf(
        QuickChipItem("ytmusic", "YT Music", "YouTube Music kholo", Icons.Rounded.MusicNote),
        QuickChipItem("yt", "YouTube", "YouTube kholo", Icons.Rounded.PlayCircle),
        QuickChipItem("wa", "WhatsApp", "WhatsApp kholo", Icons.Rounded.Chat),
        QuickChipItem("cam", "Camera", "Camera kholo", Icons.Rounded.Apps),
        QuickChipItem("time", "Time", "Time batao", Icons.Rounded.Schedule),
        QuickChipItem("date", "Date", "Aaj ki date batao", Icons.Rounded.CalendarToday),
        QuickChipItem("settings", "Settings", "Mobile settings kholo", Icons.Rounded.Settings)
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF061A0D),
                        ObsidianBg,
                        ObsidianVoid
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
        ) {
            TofikTopBar(
                orbMode = uiState.orbMode,
                isWakeWordRunning = uiState.isWakeWordRunning,
                activeAiBadge = uiState.activeAiBadge,
                languageMode = uiState.settings.languageMode,
                onCycleLanguage = onCycleLanguage
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(4.dp))

                // Unified safety confirmation card (Calls & Sensitive Screen Taps)
                AnimatedVisibility(
                    visible = uiState.pendingSafetyAction != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    uiState.pendingSafetyAction?.let { action ->
                        Column {
                            SafetyConfirmationCard(
                                action = action,
                                hasCallPermission = uiState.permissions.callPhone,
                                onConfirm = onConfirmAction,
                                onCancel = onCancelAction
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }
                }

                // Inline Accessibility Enable prompt when user invoked a screen command without it
                AnimatedVisibility(
                    visible = uiState.needsAccessibilityPrompt && !uiState.isAccessibilityEnabled,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = ForestCardElevated,
                            border = BorderStroke(1.dp, AmberListening.copy(alpha = 0.65f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccessibilityNew,
                                        contentDescription = null,
                                        tint = AmberListening,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Enable Accessibility Screen Control",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = AmberListening
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Turn on TOFIK AI in Android Accessibility Settings to unlock voice tap, scroll, type, and navigation.",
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
                                ) {
                                    Text("Open Accessibility Settings", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }

                // Centerpiece Glowing Microphone Orb
                GlowingMicOrb(
                    mode = uiState.orbMode,
                    rmsLevel = uiState.rmsLevel,
                    onClick = onMicClick
                )

                Text(
                    text = uiState.statusHeadline,
                    style = MaterialTheme.typography.headlineMedium,
                    color = when (uiState.orbMode) {
                        OrbMode.LISTENING -> MintNeon
                        OrbMode.THINKING -> CyanSpeaking
                        OrbMode.AWAITING_CONFIRM -> AmberListening
                        OrbMode.ERROR -> CoralAlert
                        else -> MaterialTheme.colorScheme.onBackground
                    },
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = uiState.statusSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Live transcript pill
                AnimatedVisibility(
                    visible = uiState.liveTranscript.isNotBlank(),
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = EmeraldContainer.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, EmeraldGlow.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = MintNeon,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = uiState.liveTranscript,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Assistant reply or quick suggestions
                if (uiState.latestAssistantText.isNotBlank()) {
                    AssistantResponseCard(
                        text = uiState.latestAssistantText,
                        tag = uiState.latestAssistantTag,
                        isSpeaking = uiState.orbMode == OrbMode.SPEAKING,
                        isError = uiState.errorMessage != null && uiState.latestAssistantTag == "ERROR",
                        onReplay = onReplayReply,
                        onStop = onStopAudio
                    )
                } else {
                    WelcomeHintCard(onTryPrompt = onSubmitText)
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Compact live control strip: Torch, Media Transport, Volume & A11y status
                LiveControlStrip(
                    isTorchOn = uiState.isTorchOn,
                    volumePercent = uiState.volumePercent,
                    isMuted = uiState.isMuted,
                    isAccessibilityEnabled = uiState.isAccessibilityEnabled,
                    onToggleTorch = onToggleTorch,
                    onMediaPrev = onMediaPrev,
                    onMediaPlayPause = onMediaPlayPause,
                    onMediaNext = onMediaNext,
                    onVolumeDown = onVolumeDown,
                    onToggleMute = onToggleMute,
                    onVolumeUp = onVolumeUp,
                    onAccessibilityClick = onOpenAccessibilitySettings
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "QUICK LAUNCH",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (uiState.isWakeWordRunning) "Hey Tofik ON" else "Tap chip to run",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.isWakeWordRunning) MintNeon else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(quickChips, key = { it.id }) { chip ->
                        Surface(
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("quick_chip_${chip.id}"),
                            onClick = { onSubmitText(chip.command) },
                            shape = RoundedCornerShape(14.dp),
                            color = ForestCard,
                            border = BorderStroke(1.dp, ForestOutline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = chip.icon,
                                    contentDescription = chip.label,
                                    tint = EmeraldGlow,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = chip.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
            }

            // Bottom command / Grok AI ask bar
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape = RoundedCornerShape(24.dp),
                color = ForestCard,
                border = BorderStroke(1.dp, ForestOutline)
            ) {
                Row(
                    modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = typedInput,
                        onValueChange = { typedInput = it },
                        placeholder = {
                            Text(
                                text = "Ask ${uiState.activeAiBadge} or speak command...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("command_text_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            cursorColor = EmeraldGlow
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (typedInput.isNotBlank()) {
                                    onSubmitText(typedInput.trim())
                                    typedInput = ""
                                    focusManager.clearFocus()
                                }
                            }
                        )
                    )

                    IconButton(
                        onClick = {
                            if (typedInput.isNotBlank()) {
                                onSubmitText(typedInput.trim())
                                typedInput = ""
                                focusManager.clearFocus()
                            } else {
                                onMicClick()
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(EmeraldGlow.copy(alpha = if (typedInput.isNotBlank()) 1f else 0.16f))
                            .testTag("send_command_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send command",
                            tint = if (typedInput.isNotBlank()) ObsidianVoid else EmeraldGlow,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TofikTopBar(
    orbMode: OrbMode,
    isWakeWordRunning: Boolean,
    activeAiBadge: String,
    languageMode: LanguageMode,
    onCycleLanguage: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_tofik_logo_1798615004218),
                contentDescription = "TOFIK AI Logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.2.dp, EmeraldGlow.copy(alpha = 0.75f), RoundedCornerShape(12.dp))
            )
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "TOFIK AI",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = EmeraldContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MintNeon,
                                modifier = Modifier.size(10.dp)
                            )
                            Text(
                                text = activeAiBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MintNeon
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val dotColor = when {
                        orbMode == OrbMode.ERROR -> CoralAlert
                        orbMode == OrbMode.AWAITING_CONFIRM -> AmberListening
                        orbMode == OrbMode.THINKING -> CyanSpeaking
                        orbMode == OrbMode.LISTENING || isWakeWordRunning -> MintNeon
                        else -> EmeraldGlow
                    }
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = when {
                            isWakeWordRunning && orbMode == OrbMode.IDLE -> "HEY TOFIK ACTIVE"
                            orbMode == OrbMode.LISTENING -> "LISTENING"
                            orbMode == OrbMode.THINKING -> "THINKING"
                            orbMode == OrbMode.SPEAKING -> "SPEAKING"
                            orbMode == OrbMode.AWAITING_CONFIRM -> "CONFIRM ACTION"
                            orbMode == OrbMode.ERROR -> "CHECK ISSUE"
                            else -> "READY"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = dotColor
                    )
                }
            }
        }

        Surface(
            onClick = onCycleLanguage,
            shape = RoundedCornerShape(14.dp),
            color = ForestCard,
            border = BorderStroke(1.dp, ForestOutline),
            modifier = Modifier
                .height(48.dp)
                .testTag("language_toggle_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Translate,
                    contentDescription = "Change voice language",
                    tint = EmeraldGlow,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = languageMode.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun AssistantResponseCard(
    text: String,
    tag: String,
    isSpeaking: Boolean,
    isError: Boolean,
    onReplay: () -> Unit,
    onStop: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("assistant_response_card"),
        shape = RoundedCornerShape(20.dp),
        color = ForestCardElevated,
        border = BorderStroke(
            1.dp,
            if (isError) CoralAlert.copy(alpha = 0.6f) else EmeraldGlow.copy(alpha = 0.35f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isError) CoralAlert.copy(alpha = 0.16f) else EmeraldContainer
                ) {
                    Text(
                        text = "TOFIK AI • $tag",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isError) CoralAlert else MintNeon,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isSpeaking) {
                        IconButton(
                            onClick = onStop,
                            modifier = Modifier.testTag("stop_tts_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.StopCircle,
                                contentDescription = "Stop speaking",
                                tint = CoralAlert,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    } else if (!isError) {
                        IconButton(
                            onClick = onReplay,
                            modifier = Modifier.testTag("replay_tts_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Speak reply again",
                                tint = EmeraldGlow,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isError) CoralAlert else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun WelcomeHintCard(
    onTryPrompt: (String) -> Unit
) {
    val suggestions = listOf(
        "\"YouTube Music par Arijit Singh chalao\"",
        "\"Neeche scroll karo\"",
        "\"Volume 70 percent karo\"",
        "\"Bharat ki rajdhani kya hai?\""
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = ForestCard.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, ForestOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Try saying in Hindi or English",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                suggestions.forEach { sample ->
                    val raw = sample.removeSurrounding("\"")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(EmeraldContainer.copy(alpha = 0.35f))
                            .clickable { onTryPrompt(raw) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = sample,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MintNeon,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "TRY",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldGlow
                        )
                    }
                }
            }
        }
    }
}
