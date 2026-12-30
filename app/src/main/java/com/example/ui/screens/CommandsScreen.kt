package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.ForestCard
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.MintNeon
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianVoid

private data class CommandCategory(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val items: List<CommandExample>
)

private data class CommandExample(
    val phrase: String,
    val description: String
)

private val commandCategories = listOf(
    CommandCategory(
        title = "Voice Screen Control (Accessibility)",
        subtitle = "Tap, scroll, type & navigate any screen",
        icon = Icons.Rounded.AccessibilityNew,
        items = listOf(
            CommandExample("Neeche scroll karo", "Smoothly scrolls screen downward"),
            CommandExample("Upar scroll karo", "Scrolls screen upward"),
            CommandExample("Search par tap karo", "Finds & taps \"Search\" button on screen"),
            CommandExample("Type karo Hello Tofik", "Types text into focused input box"),
            CommandExample("Back jao", "System Back navigation"),
            CommandExample("Home jao", "Returns to phone Home screen")
        )
    ),
    CommandCategory(
        title = "Open Any Installed App",
        subtitle = "Matches installed launcher apps by Hindi/English name",
        icon = Icons.Rounded.Apps,
        items = listOf(
            CommandExample("WhatsApp kholo", "Opens WhatsApp or WhatsApp Business"),
            CommandExample("Instagram kholo", "Opens Instagram if installed"),
            CommandExample("Camera kholo", "Launches your camera app"),
            CommandExample("Calculator kholo", "Opens calculator app")
        )
    ),
    CommandCategory(
        title = "YouTube Music & Media",
        subtitle = "Background music search & transport controls",
        icon = Icons.Rounded.MusicNote,
        items = listOf(
            CommandExample("YouTube Music kholo", "Opens YouTube Music app"),
            CommandExample("YouTube Music par Arijit Singh chalao", "Searches & plays music on YouTube Music"),
            CommandExample("Next song", "Skips to next playing track"),
            CommandExample("Gaana roko", "Pauses current background music")
        )
    ),
    CommandCategory(
        title = "YouTube Video Search",
        subtitle = "Open app or search videos",
        icon = Icons.Rounded.PlayCircle,
        items = listOf(
            CommandExample("Hey Tofik, YouTube kholo", "Opens YouTube app or web"),
            CommandExample("YouTube par cricket highlights", "Searches videos on YouTube")
        )
    ),
    CommandCategory(
        title = "Volume, Torch & Settings",
        subtitle = "Real hardware controls & system settings",
        icon = Icons.AutoMirrored.Rounded.VolumeUp,
        items = listOf(
            CommandExample("Volume badhao", "Increases media volume"),
            CommandExample("Volume 70 percent karo", "Sets media volume to 70%"),
            CommandExample("Mute karo", "Mutes media audio"),
            CommandExample("Torch on karo", "Turns flashlight ON"),
            CommandExample("Torch off karo", "Turns flashlight OFF"),
            CommandExample("Display settings kholo", "Opens display settings")
        )
    ),
    CommandCategory(
        title = "Safe Phone Calling",
        subtitle = "Always asks \"Kya main call kar doon?\" first",
        icon = Icons.Rounded.Call,
        items = listOf(
            CommandExample("Papa ko call lagao", "Looks up Papa in Contacts & asks confirmation"),
            CommandExample("Call 9876543210", "Asks confirmation before calling")
        )
    ),
    CommandCategory(
        title = "Time & Date",
        subtitle = "Instant offline Hindi/English readout",
        icon = Icons.Rounded.Schedule,
        items = listOf(
            CommandExample("Time batao", "Speaks current time"),
            CommandExample("Aaj ki date batao", "Speaks today's day and date")
        )
    ),
    CommandCategory(
        title = "Grok AI & General Q&A",
        subtitle = "Natural Hindi & English internet answers",
        icon = Icons.Rounded.AutoAwesome,
        items = listOf(
            CommandExample("Aaj kuch motivational batao", "Spoken Hindi motivation"),
            CommandExample("5G kya hota hai simple Hindi mein", "Smart bilingual explanation")
        )
    )
)

@Composable
fun CommandsScreen(
    onRunCommand: (String) -> Unit,
    modifier: Modifier = Modifier
) {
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
                        text = "Voice Commands",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Speak naturally in Hindi, Hinglish, or English — or tap any command to run it right now.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(commandCategories, key = { it.title }) { category ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = ForestCard,
                    border = BorderStroke(1.dp, ForestOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = EmeraldContainer,
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(
                                    imageVector = category.icon,
                                    contentDescription = null,
                                    tint = MintNeon,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = category.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = category.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            category.items.forEach { example ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = ObsidianBg.copy(alpha = 0.72f),
                                    border = BorderStroke(1.dp, ForestOutline.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onRunCommand(example.phrase) }
                                        .testTag("cmd_example_${example.phrase.take(12).replace(" ", "_").lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "\"${example.phrase}\"",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MintNeon
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = example.description,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Run command",
                                            tint = EmeraldGlow,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}
