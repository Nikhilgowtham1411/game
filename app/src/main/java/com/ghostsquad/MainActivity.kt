package com.ghostsquad

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

private val Background = Color(0xFF080D14)
private val Panel = Color(0xFF121C28)
private val Cyan = Color(0xFF55D6E8)
private val Muted = Color(0xFF9BAFBE)

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        tts = TextToSpeech(this) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) tts?.language = Locale.getDefault()
        }

        setContent {
            GhostSquadApp(
                onSpeak = ::speak,
                onRequestCapture = ::requestCapturePermission
            )
        }
    }

    private fun speak(message: String) {
        if (ttsReady) {
            tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "ghost-squad-alert")
        } else {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestCapturePermission() {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        captureLauncher.launch(manager.createScreenCaptureIntent())
    }

    private val captureLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val message = if (result.resultCode == Activity.RESULT_OK) {
                "Screen sharing permission granted. Live analysis module is not enabled in this build yet."
            } else {
                "Screen sharing was not enabled."
            }
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }
}

@Composable
private fun GhostSquadApp(
    onSpeak: (String) -> Unit,
    onRequestCapture: () -> Unit
) {
    var voiceEnabled by remember { mutableStateOf(true) }
    var language by remember { mutableStateOf("English") }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Cyan,
        secondary = Cyan,
        background = Background,
        surface = Panel,
        onBackground = Color.White,
        onSurface = Color.White
    )) {
        Surface(modifier = Modifier.fillMaxSize(), color = Background) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Spacer(Modifier.height(22.dp))
                    Text("GHOST SQUAD", color = Cyan, fontSize = 27.sp, fontWeight = FontWeight.Black)
                    Text("PERSONAL COMBAT COMPANION", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Your match. Your decisions. Smarter support.", color = Color.White, fontSize = 17.sp)
                }
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Panel),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                androidx.compose.material3.Icon(Icons.Default.SportsEsports, null, tint = Cyan)
                                Text("  ASSISTANT STATUS", color = Muted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            Text("Ready when you are", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "This build provides voice coaching and a safe setup screen. Live game recognition is a future module.",
                                color = Muted, fontSize = 13.sp
                            )
                            Button(onClick = onRequestCapture, modifier = Modifier.fillMaxWidth()) {
                                Text("Enable screen analysis permission")
                            }
                        }
                    }
                }
                item {
                    SectionTitle("COMBAT COACH")
                }
                item {
                    FeatureCard(
                        title = "Position & cover",
                        description = "Get practical reminders to avoid exposed angles and use nearby cover.",
                        icon = { androidx.compose.material3.Icon(Icons.Default.Shield, null, tint = Cyan) },
                        action = { onSpeak("Check your exposure. Prefer solid cover and avoid crossing open ground.") },
                        actionLabel = "Hear advice"
                    )
                }
                item {
                    FeatureCard(
                        title = "Recoil practice",
                        description = "Training guidance for controlled bursts, sensitivity testing and spray consistency.",
                        icon = { androidx.compose.material3.Icon(Icons.Default.MyLocation, null, tint = Cyan) },
                        action = { onSpeak("Practice short controlled bursts. Review your sensitivity in training ground before changing it.") },
                        actionLabel = "Hear coaching"
                    )
                }
                item {
                    FeatureCard(
                        title = "Squad awareness",
                        description = "Reminder prompts for communication, spacing and supporting teammates.",
                        icon = { androidx.compose.material3.Icon(Icons.Default.Security, null, tint = Cyan) },
                        action = { onSpeak("Stay close enough to support your squad. Share enemy callouts clearly and avoid splitting without a plan.") },
                        actionLabel = "Hear reminder"
                    )
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                androidx.compose.material3.Icon(Icons.Default.GraphicEq, null, tint = Cyan)
                                Text("  VOICE ASSISTANT", fontWeight = FontWeight.Bold)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Voice alerts")
                                Switch(checked = voiceEnabled, onCheckedChange = { voiceEnabled = it })
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { language = "English" }) { Text("English") }
                                OutlinedButton(onClick = { language = "తెలుగు" }) { Text("తెలుగు") }
                            }
                            Text("Selected: $language", color = Muted, fontSize = 12.sp)
                            Button(
                                onClick = {
                                    if (voiceEnabled) onSpeak(if (language == "తెలుగు") "ఘోస్ట్ స్క్వాడ్ సిద్ధంగా ఉంది. కవర్‌లో ఉండండి, మీ టీమ్‌తో కలిసి కదలండి." else "Ghost Squad is ready. Use cover and stay coordinated with your team.")
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Test voice") }
                        }
                    }
                }
                item {
                    Text(
                        "Privacy & fair play: no BGMI login, no game memory access, no automated aiming, firing or movement. Screen capture is user-initiated. No zero-ban-risk guarantee is possible for third-party overlays or capture tools.",
                        color = Muted, fontSize = 11.sp, lineHeight = 16.sp,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, color = Cyan, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
}

@Composable
private fun FeatureCard(
    title: String,
    description: String,
    icon: @Composable () -> Unit,
    action: () -> Unit,
    actionLabel: String
) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                icon()
                Text("  $title", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            Text(description, color = Muted, fontSize = 13.sp)
            OutlinedButton(onClick = action) { Text(actionLabel) }
        }
    }
}
