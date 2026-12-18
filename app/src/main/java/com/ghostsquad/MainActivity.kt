package com.ghostsquad

import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.app.Activity
import android.os.Build
import android.provider.Settings
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

private val Background = Color(0xFF080D14)
private val Panel = Color(0xFF121C28)
private val Cyan = Color(0xFF55D6E8)
private val Muted = Color(0xFF9BAFBE)

private enum class MarkType(val label: String, val color: Color) {
    ENEMY("Enemy", Color(0xFFFF5964)),
    COVER("Cover", Color(0xFF55D68B)),
    DANGER("Unsafe", Color(0xFFFFC857))
}
private data class TacticalMark(val x: Float, val y: Float, val type: MarkType)

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) tts?.language = Locale.getDefault()
        }
        setContent { GhostSquadApp(onSpeak = ::speak) }
    }

    private fun speak(message: String) {
        if (ttsReady) {
            val locale = if (message.any { it.code in 0x0C00..0x0C7F }) Locale("te", "IN") else Locale.US
            val result = tts?.setLanguage(locale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(Locale.getDefault())
            }
            tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "ghost-squad-voice")
        } else {
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }
}

@Composable
private fun GhostSquadApp(onSpeak: (String) -> Unit) {
    val captureContext = LocalContext.current
    var captureRunning by remember { mutableStateOf(false) }
    // Declare these before the permission launcher: its callback reads their current values.
    var voiceEnabled by remember { mutableStateOf(true) }
    var language by remember { mutableStateOf("English") }
    val projectionManager = remember {
        captureContext.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    }
    val capturePermission = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val serviceIntent = Intent(captureContext, ScreenCaptureService::class.java).apply {
                action = ScreenCaptureService.ACTION_START
                putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, result.data)
                putExtra(ScreenCaptureService.EXTRA_LANGUAGE, language)
                putExtra(ScreenCaptureService.EXTRA_VOICE_ENABLED, voiceEnabled)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) captureContext.startForegroundService(serviceIntent)
            else captureContext.startService(serviceIntent)
            captureRunning = true
        }
    }
    var selectedMode by remember { mutableStateOf(MarkType.ENEMY) }
    var screenshot by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    val marks = remember { mutableStateListOf<TacticalMark>() }

    val context = LocalContext.current
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            try {
                val stream = context.contentResolver.openInputStream(uri)
                screenshot = stream?.use { BitmapFactory.decodeStream(it) }
                marks.clear()
            } catch (_: Exception) {
                screenshot = null
            }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Cyan, secondary = Cyan, background = Background,
        surface = Panel, onBackground = Color.White, onSurface = Color.White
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
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                androidx.compose.material3.Icon(Icons.Default.SportsEsports, null, tint = Cyan)
                                Text("  TACTICAL SCREEN BOARD", color = Muted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            Text("Import a BGMI screenshot", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            Text("Tap the screenshot to place your own Enemy, Cover and Unsafe markers. This is a manual tactical annotation tool, not automatic enemy detection.", color = Muted, fontSize = 12.sp)
                            Button(onClick = { imagePicker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
                                Text("Choose screenshot")
                            }
                            if (screenshot != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MarkType.values().forEach { type ->
                                        if (selectedMode == type) Button(onClick = { selectedMode = type }) { Text(type.label) }
                                        else OutlinedButton(onClick = { selectedMode = type }) { Text(type.label) }
                                    }
                                }
                                Box(
                                    modifier = Modifier.fillMaxWidth().aspectRatio(
                                        screenshot!!.width.toFloat() / screenshot!!.height.toFloat()
                                    )
                                ) {
                                    Image(
                                        bitmap = screenshot!!.asImageBitmap(),
                                        contentDescription = "Selected gameplay screenshot",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.FillBounds
                                    )
                                    Canvas(
                                        modifier = Modifier.fillMaxSize().pointerInput(selectedMode, screenshot) {
                                            detectTapGestures { point ->
                                                marks.add(TacticalMark(
                                                    x = (point.x / size.width).coerceIn(0f, 1f),
                                                    y = (point.y / size.height).coerceIn(0f, 1f),
                                                    type = selectedMode
                                                ))
                                            }
                                        }
                                    ) {
                                        marks.forEach { mark ->
                                            val center = Offset(mark.x * size.width, mark.y * size.height)
                                            drawCircle(mark.type.color, radius = 13.dp.toPx(), center = center)
                                            drawCircle(Color.White, radius = 13.dp.toPx(), center = center, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
                                        }
                                    }
                                }
                                Text("Markers placed: ${marks.size}", color = Muted, fontSize = 12.sp)
                                marks.forEachIndexed { index, mark ->
                                    Text("${index + 1}. ${mark.type.label} — ${markerDirection(mark.x, mark.y)}", color = mark.type.color, fontSize = 12.sp)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { if (marks.isNotEmpty()) marks.removeAt(marks.lastIndex) }) { Text("Undo") }
                                    OutlinedButton(onClick = { marks.clear() }) { Text("Clear") }
                                }
                                Button(
                                    onClick = {
                                        val enemies = marks.count { it.type == MarkType.ENEMY }
                                        val covers = marks.count { it.type == MarkType.COVER }
                                        val danger = marks.count { it.type == MarkType.DANGER }
                                        val enemyDirections = marks.filter { it.type == MarkType.ENEMY }.map { markerDirection(it.x, it.y) }
                                        val coverDirections = marks.filter { it.type == MarkType.COVER }.map { markerDirection(it.x, it.y) }
                                        val enemyCallout = if (enemyDirections.isEmpty()) "No enemy markers" else "Enemy marked: ${enemyDirections.joinToString()}"
                                        val coverCallout = if (coverDirections.isEmpty()) "No cover markers" else "Cover marked: ${coverDirections.joinToString()}"
                                        onSpeak("Tactical board. $enemyCallout. $coverCallout. $danger unsafe markers. Use the markers as your visual reference and confirm what you see in game.")
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Read tactical summary") }
                            }
                        }
                    }
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("LIVE SCREEN CAPTURE", color = Cyan, fontWeight = FontWeight.Bold)
                            Text(
                                if (captureRunning) "Live local analysis is active: generic person boxes and possible vehicle/bench cover boxes. BGMI-specific accuracy is not validated."
                                else "Start Android's official screen-capture permission flow. Frames stay on this device.",
                                color = Muted, fontSize = 12.sp
                            )
                            OutlinedButton(
                                onClick = {
                                    if (!Settings.canDrawOverlays(captureContext)) {
                                        val settingsIntent = Intent(
                                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                            Uri.parse("package:" + captureContext.packageName)
                                        )
                                        captureContext.startActivity(settingsIntent)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Grant marker overlay permission") }
                            Button(onClick = {
                                if (!captureRunning) capturePermission.launch(projectionManager.createScreenCaptureIntent())
                                else {
                                    captureContext.stopService(Intent(captureContext, ScreenCaptureService::class.java))
                                    captureRunning = false
                                }
                            }, modifier = Modifier.fillMaxWidth()) {
                                Text(if (captureRunning) "Stop screen capture" else "Start live screen capture")
                            }
                        }
                    }
                }
                item { SectionTitle("COMBAT COACH") }
                item {
                    FeatureCard(
                        title = "Position & cover",
                        description = "Use solid cover, avoid exposed angles and plan a safer route. Mark cover locations on your screenshot above.",
                        action = { onSpeak("Check your exposure. Prefer solid cover and avoid crossing open ground.") },
                        actionLabel = "Hear advice"
                    )
                }
                item {
                    FeatureCard(
                        title = "Recoil practice",
                        description = "Practice controlled bursts, compare sensitivity settings and review spray consistency in training ground.",
                        action = { onSpeak("Practice short controlled bursts. Test your sensitivity in training ground and change one setting at a time.") },
                        actionLabel = "Hear coaching"
                    )
                }
                item {
                    FeatureCard(
                        title = "Squad awareness",
                        description = "Coordinate spacing, communicate enemy callouts and support teammates before taking isolated fights.",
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
                            Button(onClick = {
                                if (voiceEnabled) onSpeak(if (language == "తెలుగు") "ఘోస్ట్ స్క్వాడ్ సిద్ధంగా ఉంది. కవర్‌లో ఉండండి, మీ టీమ్‌తో కలిసి కదలండి." else "Ghost Squad is ready. Use cover and stay coordinated with your team.")
                            }, modifier = Modifier.fillMaxWidth()) { Text("Test voice") }
                        }
                    }
                }
                item {
                    Text(
                        "Privacy & fair play: no login, no BGMI credentials, no game memory access and no automated aiming, firing or movement. Screenshot annotation is manual and local. Live frames are analyzed on-device with a generic COCO model. Red boxes mean possible person detections, not confirmed BGMI enemies; green boxes mean possible cover objects, not guaranteed safe cover.",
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
private fun FeatureCard(title: String, description: String, action: () -> Unit, actionLabel: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            Text(description, color = Muted, fontSize = 13.sp)
            OutlinedButton(onClick = action) { Text(actionLabel) }
        }
    }
}

private fun markerDirection(x: Float, y: Float): String {
    val vertical = when {
        y < 0.33f -> "upper"
        y > 0.67f -> "lower"
        else -> "middle"
    }
    val horizontal = when {
        x < 0.33f -> "left"
        x > 0.67f -> "right"
        else -> "center"
    }
    return if (horizontal == "center") vertical else "$vertical $horizontal"
}
