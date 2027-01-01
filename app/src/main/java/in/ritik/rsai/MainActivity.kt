package `in`.ritik.rsai

import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

private val Night = Color(0xFF080D1C)
private val Gold = Color(0xFFFFD477)
private val Cyan = Color(0xFF55DDF5)
private val Muted = Color(0xFF9BA9C5)

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) tts?.language = Locale("hi", "IN")
        }
        setContent { RsAiHome(onSpeak = { speak(it) }) }
    }

    private fun speak(message: String) {
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "rs-ai-response")
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }
}

@Composable
private fun RsAiHome(onSpeak: (String) -> Unit) {
    var assistantOn by remember { mutableStateOf(true) }
    var wakeWordOn by remember { mutableStateOf(false) }
    var recognizedText by remember { mutableStateOf("नमस्ते! मैं RS AI हूँ।") }
    var listening by remember { mutableStateOf(false) }

    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        listening = false
        val spoken = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            recognizedText = spoken
            onSpeak("आपने कहा: $spoken")
        } else {
            recognizedText = "आवाज़ समझ नहीं आई। दोबारा कोशिश करें।"
        }
    }

    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = Night) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF111B36), Night, Color(0xFF130D27))
                        )
                    )
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("RITIK APP STUDIO", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("RS AI", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Gold, modifier = Modifier.size(26.dp))
                }

                Spacer(Modifier.height(34.dp))
                Box(
                    modifier = Modifier
                        .size(190.dp)
                        .background(
                            Brush.radialGradient(listOf(Color(0xFFB9F8FF), Color(0xFF4A8DFF), Color(0xFF7139C9), Color.Transparent)),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(126.dp)
                            .background(
                                Brush.linearGradient(listOf(Color(0xFF8DEBFF), Color(0xFFB18BFF), Color(0xFFFFB6D9))),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = "RS AI microphone", tint = Color.White, modifier = Modifier.size(54.dp))
                    }
                }

                Spacer(Modifier.height(18.dp))
                Text(if (listening) "LISTENING…" else "YOUR SMART VOICE ASSISTANT", color = Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(18.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF18233D))
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Text("RS AI", color = Gold, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text(recognizedText, color = Color.White, fontSize = 16.sp)
                    }
                }

                Spacer(Modifier.height(22.dp))
                Button(
                    onClick = {
                        if (assistantOn) {
                            listening = true
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "RS AI से बोलकर पूछें")
                            }
                            try {
                                speechLauncher.launch(intent)
                            } catch (_: Exception) {
                                listening = false
                                recognizedText = "इस फ़ोन में Speech Recognition उपलब्ध नहीं है।"
                            }
                        }
                    },
                    enabled = assistantOn,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2766C8), disabledContainerColor = Color.DarkGray),
                    modifier = Modifier.fillMaxWidth().height(58.dp)
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null)
                    Text("  TAP TO TALK", fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                }

                Spacer(Modifier.height(22.dp))
                SettingRow("Assistant", "मुख्य असिस्टेंट चालू / बंद", assistantOn) {
                    assistantOn = it
                    if (!it) listening = false
                }
                SettingRow("Hey RS", "Wake word (अभी सेटअप बाकी है)", wakeWordOn) { wakeWordOn = it }

                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.VolumeUp, contentDescription = null, tint = Muted, modifier = Modifier.size(16.dp))
                    Text("  Hindi • English • Hinglish", color = Muted, fontSize = 12.sp)
                }
                Spacer(Modifier.height(8.dp))
                Text("Version 1.0.0 • RITIK APP STUDIO", color = Color(0xFF65718C), fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun SettingRow(title: String, subtitle: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Muted, fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}
