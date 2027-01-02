package `in`.ritik.rsai

import android.content.Intent
import android.os.Bundle
import android.Manifest
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import java.security.KeyStore
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.delay
import androidx.compose.foundation.background
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

private val Night = Color(0xFF080D1C)
private val Gold = Color(0xFFFFD477)
private val Cyan = Color(0xFF55DDF5)
private val Muted = Color(0xFF9BA9C5)
private val Panel = Color(0xFF18233D)

private data class VoiceOption(val name: String, val label: String, val locale: String)

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null
    private lateinit var photoSharePicker: ActivityResultLauncher<String>
    private lateinit var photoDeletePicker: ActivityResultLauncher<String>
    private lateinit var smsContactPicker: ActivityResultLauncher<Void?>
    private var speechRate = 1.0f
    private var speechPitch = 1.0f
    private var availableVoices by mutableStateOf<List<VoiceOption>>(emptyList())
    private var selectedVoiceName by mutableStateOf("")
    private val securePrefs by lazy { getSharedPreferences("rs_ai_voice_security", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        photoSharePicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "image/*"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                try { startActivity(Intent.createChooser(share, "फोटो किस ऐप या व्यक्ति को भेजनी है?")) }
                catch (_: Exception) { speak("फोटो शेयर स्क्रीन नहीं खुल पाई।") }
            }
        }
        photoDeletePicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                try {
                    startActivity(Intent(Intent.ACTION_DELETE, uri).apply { type = "image/*" })
                    speak("Android की पुष्टि स्क्रीन खुलेगी। डिलीट करने से पहले फोटो जाँच लें।")
                } catch (_: Exception) { speak("इस फोटो के लिए Android डिलीट स्क्रीन नहीं खुल पाई।") }
            }
        }
        smsContactPicker = registerForActivityResult(ActivityResultContracts.PickContact()) { uri ->
            if (uri != null) {
                try {
                    val numberUri = android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI
                    val cursor = contentResolver.query(numberUri, arrayOf(android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER),
                        android.provider.ContactsContract.CommonDataKinds.Phone.CONTACT_ID + "=?", arrayOf(uri.lastPathSegment), null)
                    val number = cursor?.use { if (it.moveToFirst()) it.getString(0) else null }
                    if (number.isNullOrBlank()) {
                        speak("इस संपर्क का फोन नंबर नहीं मिला।")
                    } else {
                        val body = getSharedPreferences("rs_ai_sms_draft", Context.MODE_PRIVATE).getString("message", "").orEmpty()
                        val sms = Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("smsto:" + android.net.Uri.encode(number))).putExtra("sms_body", body)
                        startActivity(sms)
                        speak("SMS तैयार है। नंबर और मैसेज जाँचकर Send दबाएँ।")
                    }
                } catch (_: Exception) { speak("SMS लिखने की स्क्रीन नहीं खुल पाई।") }
            } else {
                speak("संपर्क नहीं चुना गया।")
            }
        }
        val savedAudioPrefs = getSharedPreferences("rs_ai_app_settings", Context.MODE_PRIVATE)
        speechRate = savedAudioPrefs.getFloat("speech_rate", 1.0f)
        speechPitch = savedAudioPrefs.getFloat("speech_pitch", 1.0f)
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("hi", "IN")
                tts?.setSpeechRate(speechRate)
                tts?.setPitch(speechPitch)
                val voices = tts?.voices.orEmpty()
                    .filter { it.locale.language in setOf("hi", "en") }
                    .sortedWith(compareBy({ it.locale.language }, { it.name }))
                availableVoices = voices.map { voice ->
                    VoiceOption(voice.name, "${voice.locale.displayName} • ${voice.name}", voice.locale.toLanguageTag())
                }
                val savedVoice = securePrefs.getString("selected_tts_voice", null)
                val chosen = voices.firstOrNull { it.name == savedVoice } ?: voices.firstOrNull { it.locale.language == "hi" }
                if (chosen != null) {
                    tts?.voice = chosen
                    selectedVoiceName = chosen.name
                }
            }
        }
        setContent {
            var showStartupSplash by remember { mutableStateOf(true) }
            LaunchedEffect(Unit) {
                delay(2200)
                showStartupSplash = false
            }
            Box(Modifier.fillMaxSize()) {
                RsAiApp(
                onProcessCommand = { processOfflineCommand(it) },
                onAskAi = { endpoint, prompt, callback -> askGenerativeAi(endpoint, prompt) { result -> runOnUiThread { callback(result) } } },
                onCheckAi = { endpoint, callback -> checkAiServer(endpoint) { result -> runOnUiThread { callback(result) } } },
                onSpeak = { speak(it) },
                onSpeechRateChange = { rate -> speechRate = rate; tts?.setSpeechRate(rate) },
                onSpeechPitchChange = { pitch -> speechPitch = pitch; tts?.setPitch(pitch) },
                onStopSpeaking = { tts?.stop() },
                autoListenOnStart = intent.getBooleanExtra("rs_wake_word_triggered", false),
                voiceOptions = { availableVoices },
                selectedVoiceName = { selectedVoiceName },
                onSelectVoice = { name ->
                    val voice = tts?.voices?.firstOrNull { it.name == name }
                    if (voice != null) {
                        tts?.voice = voice
                        selectedVoiceName = name
                        securePrefs.edit().putString("selected_tts_voice", name).apply()
                    }
                },
                credentialsConfigured = securePrefs.contains("pin_hmac") && securePrefs.contains("password_hmac"),
                onSaveCredentials = { oldPin, oldPassword, newPin, newPassword ->
                    val configured = securePrefs.contains("pin_hmac") && securePrefs.contains("password_hmac")
                    if (configured && (!verifyCredential("pin_hmac", oldPin) || !verifyCredential("password_hmac", oldPassword))) false
                    else { saveCredential("pin_hmac", newPin); saveCredential("password_hmac", newPassword); true }
                }
                )
                if (showStartupSplash) {
                    Image(
                        painter = painterResource(id = R.drawable.splash_screen),
                        contentDescription = "RS AI Splash Screen",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.FillBounds
                    )
                }
            }
        }
    }

    private fun credentialMac(value: String): String {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val alias = "RS_AI_VOICE_SECURITY_KEY"
        var key = store.getKey(alias, null) as? javax.crypto.SecretKey
        if (key == null) {
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore")
            generator.init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY).setDigests(KeyProperties.DIGEST_SHA256).build())
            key = generator.generateKey()
        }
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(key)
        return mac.doFinal(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    private fun saveCredential(name: String, value: String) {
        securePrefs.edit().putString(name, credentialMac(value)).apply()
    }

    private fun verifyCredential(name: String, value: String): Boolean {
        return try {
            val saved = securePrefs.getString(name, null) ?: return false
            java.security.MessageDigest.isEqual(saved.toByteArray(), credentialMac(value).toByteArray())
        } catch (_: Exception) {
            false
        }
    }

    private fun processOfflineCommand(input: String): String {
        val q = input.lowercase(Locale.ROOT).trim()
        val now = java.util.Calendar.getInstance()
        val featurePrefs = getSharedPreferences("rs_ai_voice_features", Context.MODE_PRIVATE)
        // Open MY DISCIPLINE on an explicit voice request. This launches its normal locked entry screen; it does not bypass its password gate.
        if (q.startsWith("डिसिप्लिन में टास्क जोड़ो ") || q.startsWith("my discipline add task ")) {
            val task = if (q.startsWith("डिसिप्लिन में टास्क जोड़ो ")) input.substringAfter("टास्क जोड़ो").trim() else input.substringAfter("add task").trim()
            return sendDisciplineCommand("add_task", task)
        }
        if (q.startsWith("डिसिप्लिन टास्क पूरा करो ") || q.startsWith("my discipline complete task ")) {
            val number = Regex("(\\d+)").find(q)?.value?.toIntOrNull() ?: 0
            return sendDisciplineCommand("complete_task", index = number)
        }
        if (q.startsWith("डिसिप्लिन टास्क हटाओ ") || q.startsWith("my discipline delete task ")) {
            val number = Regex("(\\d+)").find(q)?.value?.toIntOrNull() ?: 0
            return sendDisciplineCommand("delete_task", index = number)
        }
        if (q.startsWith("डिसिप्लिन टास्क अलार्म चालू करो ") || q.startsWith("discipline task alarm on ")) {
            val number = Regex("(\\d+)").find(q)?.value?.toIntOrNull() ?: 0
            return sendDisciplineCommand("task_alarm_on", index = number)
        }
        if (q.startsWith("डिसिप्लिन टास्क अलार्म बंद करो ") || q.startsWith("discipline task alarm off ")) {
            val number = Regex("(\\d+)").find(q)?.value?.toIntOrNull() ?: 0
            return sendDisciplineCommand("task_alarm_off", index = number)
        }
        if (q.contains("डिसिप्लिन के सभी अलार्म चालू करो") || q.contains("discipline alarms on")) return sendDisciplineCommand("alarms_on")
        if (q.contains("डिसिप्लिन के सभी अलार्म बंद करो") || q.contains("discipline alarms off")) return sendDisciplineCommand("alarms_off")
        if (listOf("my discipline खोलो", "my discipline open", "discipline app खोलो", "डिसिप्लिन ऐप खोलो").any { q.contains(it) }) {
            return openExternal(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage("com.ritik.mydiscipline"), "MY DISCIPLINE")
        }
        // Persistent voice task manager: tasks are stored locally on this device.
        val taskList = featurePrefs.getString("voice_tasks", "").orEmpty()
            .split("\u001E").filter { it.isNotBlank() }.toMutableList()
        if (q.startsWith("टास्क जोड़ो ") || q.startsWith("add task ")) {
            val task = (if (q.startsWith("टास्क जोड़ो ")) input.removePrefix("टास्क जोड़ो") else input.removePrefix("add task"))
                .trim().replace("\u001E", " ").replace("\u001F", " ")
            if (task.isBlank()) return "टास्क का नाम भी बोलें। उदाहरण: टास्क जोड़ो Maths revision"
            taskList.add(task)
            featurePrefs.edit().putString("voice_tasks", taskList.takeLast(100).joinToString("\u001E")).apply()
            return "टास्क सेव हो गया। कुल ${taskList.size.coerceAtMost(100)} टास्क सूची में हैं।"
        }
        if (q.contains("मेरे टास्क दिखाओ") || q.contains("टास्क लिस्ट") || q.contains("list tasks") || q.contains("show my tasks")) {
            return if (taskList.isEmpty()) "अभी कोई टास्क सेव नहीं है। नया टास्क जोड़ने के लिए बोलें: टास्क जोड़ो, फिर उसका नाम।"
            else "आपके टास्क: " + taskList.mapIndexed { i, item -> "${i + 1}. $item" }.joinToString("। ")
        }
        if (q.startsWith("टास्क पूरा करो ") || q.startsWith("complete task ")) {
            val number = Regex("(\\d+)").find(q)?.value?.toIntOrNull()
            if (number == null || number !in 1..taskList.size) return "सही टास्क नंबर बोलें। पहले मेरे टास्क दिखाओ कहें।"
            val completed = taskList.removeAt(number - 1)
            featurePrefs.edit().putString("voice_tasks", taskList.joinToString("\u001E"))
                .putString("completed_tasks", (featurePrefs.getString("completed_tasks", "").orEmpty() + "\u001E" + completed).takeLast(6000)).apply()
            return "टास्क पूरा मार्क कर दिया: $completed"
        }
        if (q.startsWith("टास्क हटाओ ") || q.startsWith("delete task ")) {
            val number = Regex("(\\d+)").find(q)?.value?.toIntOrNull()
            if (number == null || number !in 1..taskList.size) return "हटाने के लिए सही टास्क नंबर बोलें।"
            val removed = taskList.removeAt(number - 1)
            featurePrefs.edit().putString("voice_tasks", taskList.joinToString("\u001E")).apply()
            return "टास्क हटा दिया: $removed"
        }
        if (q.contains("सभी टास्क हटाओ") || q.contains("clear all tasks")) {
            featurePrefs.edit().remove("voice_tasks").apply()
            return "सभी pending टास्क हटा दिए गए।"
        }
        val completedTaskList = featurePrefs.getString("completed_tasks", "").orEmpty()
            .split("\u001E").filter { it.isNotBlank() }.toMutableList()
        if (q.contains("बाकी टास्क कितने") || q.contains("pending task count") || q.contains("count pending tasks")) {
            return "आपके ${taskList.size} pending टास्क हैं।"
        }
        if (q.contains("पूरे हुए टास्क दिखाओ") || q.contains("completed tasks दिखाओ") || q.contains("show completed tasks")) {
            return if (completedTaskList.isEmpty()) "अभी कोई टास्क पूरा मार्क नहीं किया गया है।"
            else "पूरे हुए टास्क: " + completedTaskList.takeLast(20).mapIndexed { i, item -> "${i + 1}. $item" }.joinToString("। ")
        }
        if (q.contains("आखिरी टास्क वापस लाओ") || q.contains("undo last completed task")) {
            val last = completedTaskList.lastOrNull()
                ?: return "वापस लाने के लिए कोई पूरा हुआ टास्क नहीं है।"
            completedTaskList.removeAt(completedTaskList.lastIndex)
            taskList.add(last)
            featurePrefs.edit()
                .putString("voice_tasks", taskList.takeLast(100).joinToString("\u001E"))
                .putString("completed_tasks", completedTaskList.joinToString("\u001E")).apply()
            return "आखिरी पूरा हुआ टास्क pending सूची में वापस आ गया: $last"
        }
        if (q.contains("पूरे हुए टास्क साफ करो") || q.contains("clear completed tasks")) {
            featurePrefs.edit().remove("completed_tasks").apply()
            return "पूरे हुए टास्क की सूची साफ कर दी गई।"
        }
        // Extended task metadata is stored separately to preserve legacy task data.
        val taskMeta = try { JSONObject(featurePrefs.getString("task_metadata", "{}").orEmpty()) } catch (_: Exception) { JSONObject() }
        fun saveTaskMeta() { featurePrefs.edit().putString("task_metadata", taskMeta.toString()).apply() }
        if (q.startsWith("टास्क priority ") || q.startsWith("task priority ")) {
            val parts = input.trim().split(Regex("\\s+"), limit = 4)
            val n = parts.getOrNull(2)?.toIntOrNull()
            val priority = parts.getOrNull(3)?.lowercase(Locale.ROOT)
            if (n == null || n !in 1..taskList.size || priority !in listOf("high", "medium", "low", "उच्च", "मध्यम", "कम")) return "कमांड: टास्क priority 1 high"
            val key = taskList[n - 1]
            val item = taskMeta.optJSONObject(key) ?: JSONObject()
            item.put("priority", when (priority) { "high", "उच्च" -> "High"; "medium", "मध्यम" -> "Medium"; else -> "Low" })
            taskMeta.put(key, item); saveTaskMeta()
            return "टास्क $n की priority ${item.getString("priority")} कर दी गई।"
        }
        if (q.startsWith("टास्क category ") || q.startsWith("task category ")) {
            val parts = input.trim().split(Regex("\\s+"), limit = 4)
            val n = parts.getOrNull(2)?.toIntOrNull()
            val category = parts.getOrNull(3)?.trim().orEmpty()
            if (n == null || n !in 1..taskList.size || category.isBlank()) return "कमांड: टास्क category 1 Study"
            val item = taskMeta.optJSONObject(taskList[n - 1]) ?: JSONObject()
            item.put("category", category.take(40)); taskMeta.put(taskList[n - 1], item); saveTaskMeta()
            return "टास्क $n की category सेव हो गई: ${category.take(40)}"
        }
        if (q.startsWith("टास्क deadline ") || q.startsWith("task deadline ")) {
            val parts = input.trim().split(Regex("\\s+"), limit = 4)
            val n = parts.getOrNull(2)?.toIntOrNull()
            val due = parts.getOrNull(3)?.trim().orEmpty()
            if (n == null || n !in 1..taskList.size || !due.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) return "कमांड: टास्क deadline 1 2027-01-05 (YYYY-MM-DD)"
            val item = taskMeta.optJSONObject(taskList[n - 1]) ?: JSONObject()
            item.put("deadline", due); taskMeta.put(taskList[n - 1], item); saveTaskMeta()
            return "टास्क $n की तारीख सेव हो गई: $due"
        }
        if (q.contains("टास्क की जानकारी दिखाओ") || q.contains("show task details")) {
            return if (taskList.isEmpty()) "अभी कोई pending task नहीं है।" else taskList.mapIndexed { i, task ->
                val m = taskMeta.optJSONObject(task) ?: JSONObject()
                "${i + 1}. $task; priority ${m.optString("priority", "Not set")}; category ${m.optString("category", "General")}; deadline ${m.optString("deadline", "Not set")}"
            }.joinToString("। ")
        }
        if (q.startsWith("category के टास्क ") || q.startsWith("show category ")) {
            val category = input.substringAfter(" ").substringAfter(" ").trim()
            if (category.isBlank()) return "कमांड: show category Study"
            val matches = taskList.mapIndexedNotNull { i, task ->
                if (taskMeta.optJSONObject(task)?.optString("category", "").equals(category, true)) "${i + 1}. $task" else null
            }
            return if (matches.isEmpty()) "$category category में कोई task नहीं मिला।" else matches.joinToString("। ")
        }
        // Task maintenance: rename and search without changing task numbering.
        if (q.startsWith("टास्क का नाम बदलो ") || q.startsWith("rename task ")) {
            val prefix = if (q.startsWith("टास्क का नाम बदलो ")) "टास्क का नाम बदलो " else "rename task "
            val rest = input.substring(prefix.length).trim()
            val number = rest.substringBefore(" ").toIntOrNull()
            val replacement = rest.substringAfter(" ", "").trim().replace("\u001E", " ").replace("\u001F", " ")
            if (number == null || number !in 1..taskList.size || replacement.isBlank()) return "कमांड: rename task 1 नया task नाम"
            val old = taskList[number - 1]
            taskList[number - 1] = replacement.take(160)
            featurePrefs.edit().putString("voice_tasks", taskList.joinToString("\u001E")).apply()
            return "टास्क $number का नाम '$old' से बदलकर '${taskList[number - 1]}' कर दिया।"
        }
        if (q.startsWith("टास्क खोजो ") || q.startsWith("search task ")) {
            val term = input.substringAfter(" ").substringAfter(" ").trim()
            if (term.isBlank()) return "कमांड: search task assignment"
            val matches = taskList.mapIndexedNotNull { i, task ->
                if (task.contains(term, true)) "${i + 1}. $task" else null
            }
            return if (matches.isEmpty()) "इस शब्द से मिलता कोई pending task नहीं मिला।" else "मिले हुए टास्क: " + matches.joinToString("। ")
        }
        // Named-note maintenance.
        if (q.contains("मेरे नाम वाले नोट दिखाओ") || q.contains("list named notes")) {
            val named = try { JSONObject(featurePrefs.getString("named_notes", "{}").orEmpty()) } catch (_: Exception) { JSONObject() }
            if (named.length() == 0) return "अभी कोई नाम वाला नोट सेव नहीं है।"
            val names = named.keys().asSequence().toList().sorted()
            return "आपके नाम वाले नोट: " + names.joinToString("। ")
        }
        if (q.startsWith("नाम वाला नोट हटाओ ") || q.startsWith("delete named note ")) {
            val prefix = if (q.startsWith("नाम वाला नोट हटाओ ")) "नाम वाला नोट हटाओ " else "delete named note "
            val name = input.substring(prefix.length).trim()
            if (name.isBlank()) return "कमांड: delete named note College"
            val named = try { JSONObject(featurePrefs.getString("named_notes", "{}").orEmpty()) } catch (_: Exception) { JSONObject() }
            if (!named.has(name)) return "इस नाम का नोट नहीं मिला।"
            named.remove(name)
            featurePrefs.edit().putString("named_notes", named.toString()).apply()
            return "'$name' नाम वाला नोट हटा दिया गया।"
        }
        if (q.startsWith("नाम वाले नोट में जोड़ो ") || q.startsWith("append named note ")) {
            val prefix = if (q.startsWith("नाम वाले नोट में जोड़ो ")) "नाम वाले नोट में जोड़ो " else "append named note "
            val rest = input.substring(prefix.length).trim()
            val splitAt = rest.indexOf(" : ")
            if (splitAt <= 0 || splitAt >= rest.length - 3) return "कमांड: append named note College : नया text"
            val name = rest.substring(0, splitAt).trim().take(50)
            val addition = rest.substring(splitAt + 3).trim().take(1000)
            val named = try { JSONObject(featurePrefs.getString("named_notes", "{}").orEmpty()) } catch (_: Exception) { JSONObject() }
            if (!named.has(name)) return "इस नाम का नोट नहीं मिला। पहले इसे सेव करें।"
            named.put(name, (named.optString(name) + "\n" + addition).take(2000))
            featurePrefs.edit().putString("named_notes", named.toString()).apply()
            return "'$name' नोट में नया text जोड़ दिया गया।"
        }
        if (q.startsWith("नोट नाम से सेव करो ") || q.startsWith("save named note ")) {
            val prefix = if (q.startsWith("नोट नाम से सेव करो ")) "नोट नाम से सेव करो " else "save named note "
            val rest = input.substring(prefix.length).trim()
            val splitAt = rest.indexOf(" : ")
            if (splitAt <= 0 || splitAt >= rest.length - 3) return "कमांड: save named note College : कल assignment जमा करना है"
            val name = rest.substring(0, splitAt).trim().take(50)
            val body = rest.substring(splitAt + 3).trim().take(1000)
            val named = try { JSONObject(featurePrefs.getString("named_notes", "{}").orEmpty()) } catch (_: Exception) { JSONObject() }
            named.put(name, body); featurePrefs.edit().putString("named_notes", named.toString()).apply()
            return "नोट '$name' नाम से सेव हो गया।"
        }
        if (q.startsWith("नाम वाला नोट पढ़ो ") || q.startsWith("read named note ")) {
            val prefix = if (q.startsWith("नाम वाला नोट पढ़ो ")) "नाम वाला नोट पढ़ो " else "read named note "
            val name = input.substring(prefix.length).trim()
            val named = try { JSONObject(featurePrefs.getString("named_notes", "{}").orEmpty()) } catch (_: Exception) { JSONObject() }
            return if (named.has(name)) "$name: ${named.optString(name)}" else "इस नाम का नोट नहीं मिला।"
        }
        if (q.startsWith("नोट edit ") || q.startsWith("edit note ")) {
            val prefix = if (q.startsWith("नोट edit ")) "नोट edit " else "edit note "
            val rest = input.substring(prefix.length).trim()
            val n = rest.substringBefore(" ").toIntOrNull()
            val replacement = rest.substringAfter(" ", "").trim()
            val notes = featurePrefs.getString("voice_notes", "").orEmpty().split("\u001E").filter { it.isNotBlank() }.toMutableList()
            if (n == null || n !in 1..notes.size || replacement.isBlank()) return "कमांड: edit note 1 नया नोट text"
            notes[n - 1] = replacement.take(1000)
            featurePrefs.edit().putString("voice_notes", notes.joinToString("\u001E")).apply()
            return "नोट $n अपडेट हो गया।"
        }
        if (q.startsWith("history search ") || q.startsWith("हिस्ट्री खोजो ")) {
            val term = input.substringAfter(" ").substringAfter(" ").trim()
            if (term.isBlank()) return "कमांड: history search Maths"
            val entries = getSharedPreferences("rs_ai_voice_history", Context.MODE_PRIVATE).getString("items", "").orEmpty()
                .split("\u001F").filter { it.contains(term, true) }.take(8)
            return if (entries.isEmpty()) "इस शब्द से जुड़ी voice history नहीं मिली।" else entries.joinToString("। ")
        }
        if (q.contains("आज का usage summary") || q.contains("daily usage summary")) {
            val entries = getSharedPreferences("rs_ai_voice_history", Context.MODE_PRIVATE).getString("items", "").orEmpty()
                .split("\u001F").filter { it.isNotBlank() }
            return "Voice history में कुल ${entries.size} हाल की entries सेव हैं। यह कुल history count है, आज के usage का अलग timestamp-based रिकॉर्ड नहीं।"
        }
        if (q.contains("हिंदी voice चुनो") || q.contains("switch voice to hindi")) {
            getSharedPreferences("rs_ai_app_settings", Context.MODE_PRIVATE).edit().putString("speech_language", "hi-IN").apply()
            return "Speech recognition language Hindi पर सेट कर दी।"
        }
        if (q.contains("english voice चुनो") || q.contains("switch voice to english")) {
            getSharedPreferences("rs_ai_app_settings", Context.MODE_PRIVATE).edit().putString("speech_language", "en-IN").apply()
            return "Speech recognition language English पर सेट कर दी।"
        }
        if (q.contains("कमांड मदद") || q.contains("voice help") || q.contains("क्या कर सकते हो")) {
            return "मैं ये काम कर सकता हूँ: टास्क जोड़ो, मेरे टास्क दिखाओ, टास्क पूरा करो 1, pending टास्क गिनो, पूरे हुए टास्क दिखाओ, आखिरी टास्क वापस लाओ, पूरे हुए टास्क साफ करो, नोट लिखो, नोट पढ़ो 2, नोट हटाओ 2, नोट खोजो, voice history साफ करो, गणना करो, टाइमर और अलार्म लगाओ, समय और बैटरी बताओ, MY DISCIPLINE के टास्क और अलार्म नियंत्रित करो।"
        }
        val savedCommands = featurePrefs.getString("custom_commands", "").orEmpty()
            .split("\u001E").filter { it.contains("\u001F") }
        if (q.contains("मेरी कमांड दिखाओ") || q.contains("list my commands")) {
            return if (savedCommands.isEmpty()) "अभी कोई custom command सेव नहीं है।" else
                "आपकी custom commands: " + savedCommands.mapIndexed { i, item -> "${i + 1}. " + item.substringBefore("\u001F") }.joinToString("। ")
        }
        if (q.contains("सभी कमांड हटाओ") || q.contains("clear custom commands")) {
            featurePrefs.edit().remove("custom_commands").remove("custom_command").apply()
            return "सभी custom commands हटा दी गईं।"
        }
        if (q.startsWith("कमांड हटाओ ") || q.startsWith("delete command ")) {
            val phrase = input.substringAfter(" ").trim().lowercase(Locale.ROOT)
            val kept = savedCommands.filterNot { it.substringBefore("\u001F").equals(phrase, true) }
            featurePrefs.edit().putString("custom_commands", kept.joinToString("\u001E")).apply()
            return if (kept.size == savedCommands.size) "इस नाम की command नहीं मिली।" else "Custom command हटा दी गई।"
        }
        if (q.startsWith("जब मैं कहूं ") && q.contains(" जवाब ")) {
            val parts = input.substringAfter("जब मैं कहूं ").split(" जवाब ", limit = 2)
            if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                val phrase = parts[0].trim()
                val updated = savedCommands.filterNot { it.substringBefore("\u001F").equals(phrase, true) } +
                    (phrase + "\u001F" + parts[1].trim())
                featurePrefs.edit().putString("custom_commands", updated.takeLast(20).joinToString("\u001E"))
                    .remove("custom_command").apply()
                return "Custom command सेव हो गई। अब अधिकतम 20 commands रख सकते हैं।"
            }
        }
        savedCommands.asReversed().firstOrNull { item ->
            val phrase = item.substringBefore("\u001F").trim()
            phrase.isNotEmpty() && q.contains(phrase.lowercase(Locale.ROOT))
        }?.let { return it.substringAfter("\u001F", "") }
        val legacyCustom = featurePrefs.getString("custom_command", "").orEmpty().split("\u001F", limit = 2)
        if (legacyCustom.size == 2 && legacyCustom[0].isNotBlank() && q.contains(legacyCustom[0].lowercase(Locale.ROOT))) return legacyCustom[1]
        if (q.contains("सभी नोट हटाओ") || q.contains("clear all notes")) {
            featurePrefs.edit().remove("voice_notes").apply()
            return "सभी voice notes हटा दिए गए।"
        }
        if (q.contains("आखिरी नोट पढ़ो") || q.contains("read last note")) {
            val last = featurePrefs.getString("voice_notes", "").orEmpty().split("\u001E").filter { it.isNotBlank() }.lastOrNull()
            return last?.let { "आपका आखिरी नोट: $it" } ?: "अभी कोई voice note सेव नहीं है।"
        }
        if (q.contains("नोट्स की संख्या") || q.contains("count notes")) {
            val count = featurePrefs.getString("voice_notes", "").orEmpty().split("\u001E").count { it.isNotBlank() }
            return "आपके पास $count voice notes सेव हैं।"
        }
        if (q.startsWith("नोट खोजो ") || q.startsWith("search notes ")) {
            val term = input.substringAfter(" ").trim()
            val matches = featurePrefs.getString("voice_notes", "").orEmpty().split("\u001E")
                .filter { it.contains(term, true) }.takeLast(5)
            return if (matches.isEmpty()) "इस शब्द से मिलता कोई नोट नहीं मिला।" else "मिले हुए नोट: " + matches.joinToString("। ")
        }
        if (q.startsWith("नोट पढ़ो ") || q.startsWith("read note ")) {
            val number = Regex("[0-9]+").find(q)?.value?.toIntOrNull()
            val notes = featurePrefs.getString("voice_notes", "").orEmpty().split("\u001E").filter { it.isNotBlank() }
            if (number == null || number !in 1..notes.size) return "सही नोट नंबर बोलें। पहले मेरे नोट पढ़ो कहें।"
            return "नोट नंबर $number: ${notes[number - 1]}"
        }
        if (q.startsWith("नोट हटाओ ") || q.startsWith("delete note ")) {
            val number = Regex("[0-9]+").find(q)?.value?.toIntOrNull()
            val notes = featurePrefs.getString("voice_notes", "").orEmpty().split("\u001E").filter { it.isNotBlank() }.toMutableList()
            if (number == null || number !in 1..notes.size) return "हटाने के लिए सही नोट नंबर बोलें।"
            val removed = notes.removeAt(number - 1)
            featurePrefs.edit().putString("voice_notes", notes.joinToString("\u001E")).apply()
            return "नोट हटा दिया: $removed"
        }
        if (q.contains("voice history साफ करो") || q.contains("clear voice history") || q.contains("आवाज़ की हिस्ट्री हटाओ")) {
            getSharedPreferences("rs_ai_voice_history", Context.MODE_PRIVATE).edit().clear().apply()
            return "Voice history साफ कर दी गई।"
        }
        if (q.contains("आखिरी नोट हटाओ") || q.contains("delete last note")) {
            val notes = featurePrefs.getString("voice_notes", "").orEmpty().split("\u001E").filter { it.isNotBlank() }
            featurePrefs.edit().putString("voice_notes", notes.dropLast(1).joinToString("\u001E")).apply()
            return if (notes.isEmpty()) "हटाने के लिए कोई नोट नहीं है।" else "आखिरी voice note हटा दिया गया।"
        }
        if (q.startsWith("गणना करो ") || q.startsWith("calculate ")) {
            val expression = input.substringAfter(" ").trim().replace("×", "*").replace("÷", "/")
            val result = evaluateBasicExpression(expression)
            return result ?: "गणना नहीं हो पाई। उदाहरण: calculate 12 + 5 * 2"
        }
        if (q.startsWith("टाइमर लगाओ ") || q.startsWith("set timer ")) {
            val seconds = Regex("(\\d+)").find(q)?.value?.toIntOrNull()
            if (seconds != null && seconds in 1..86400) {
                return openExternal(Intent(android.provider.AlarmClock.ACTION_SET_TIMER)
                    .putExtra(android.provider.AlarmClock.EXTRA_LENGTH, seconds)
                    .putExtra(android.provider.AlarmClock.EXTRA_MESSAGE, "RS AI Timer")
                    .putExtra(android.provider.AlarmClock.EXTRA_SKIP_UI, false), "Timer")
            }
            return "टाइमर की अवधि सेकंड में बोलें, जैसे set timer 300 seconds।"
        }
        if (q.contains("स्टॉपवॉच खोलो") || q.contains("open stopwatch")) {
            return openExternal(Intent(android.provider.AlarmClock.ACTION_SHOW_TIMERS), "Clock timers")
        }
        if (q.contains("ब्राइटनेस सेटिंग") || q.contains("brightness settings")) {
            return openExternal(Intent(android.provider.Settings.ACTION_DISPLAY_SETTINGS), "Display settings")
        }
        if (q.contains("आवाज़ सेटिंग") || q.contains("sound settings")) {
            return openExternal(Intent(android.provider.Settings.ACTION_SOUND_SETTINGS), "Sound settings")
        }
        if (q.contains("बैटरी सेटिंग") || q.contains("battery settings")) {
            return openExternal(Intent(android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS), "Battery settings")
        }
        if (q.contains("लोकेशन सेटिंग") || q.contains("location settings")) {
            return openExternal(Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS), "Location settings")
        }
        if (q.contains("ऐप जानकारी") || q.contains("app info")) {
            return openExternal(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.parse("package:" + packageName)), "RS AI app info")
        }
        if (q.startsWith("नोट लिखो ") || q.startsWith("note ")) {
            val note = input.substringAfter(" ", "").trim()
            if (note.isNotBlank()) {
                val old = featurePrefs.getString("voice_notes", "").orEmpty()
                featurePrefs.edit().putString("voice_notes", (old + "\u001E" + note).takeLast(12000)).apply()
                return "आपका नोट सेव हो गया।"
            }
        }
        if (q.contains("मेरे नोट पढ़ो") || q.contains("read my notes")) {
            val notes = featurePrefs.getString("voice_notes", "").orEmpty().split("\u001E").filter { it.isNotBlank() }.takeLast(5)
            return if (notes.isEmpty()) "अभी कोई voice note सेव नहीं है।" else "आपके हाल के नोट: " + notes.joinToString("। ")
        }
        if (q.startsWith("वेब पर खोजो ") || q.startsWith("search for ") || q.startsWith("गूगल पर खोजो ")) {
            val query = input.substringAfter(" ").trim()
            if (query.isNotBlank()) return openExternal(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com/search?q=" + android.net.Uri.encode(query))), "वेब खोज")
        }
        if (q.startsWith("अलार्म लगाओ ") || q.startsWith("set alarm ")) {
            val match = Regex("(\\d{1,2})(?::|\\s)(\\d{2})").find(q)
            if (match != null) {
                val hour = match.groupValues[1].toIntOrNull()
                val minute = match.groupValues[2].toIntOrNull()
                if (hour != null && minute != null && hour in 0..23 && minute in 0..59) {
                    return try {
                        startActivity(Intent(android.provider.AlarmClock.ACTION_SET_ALARM).putExtra(android.provider.AlarmClock.EXTRA_HOUR, hour).putExtra(android.provider.AlarmClock.EXTRA_MINUTES, minute).putExtra(android.provider.AlarmClock.EXTRA_MESSAGE, "RS AI Reminder").putExtra(android.provider.AlarmClock.EXTRA_SKIP_UI, false))
                        "अलार्म सेट करने के लिए Clock स्क्रीन खोल रहा हूँ।"
                    } catch (_: Exception) { "Clock ऐप नहीं खुल पाया।" }
                }
            }
            return "समय 24-hour format में बोलें, जैसे अलार्म लगाओ 07:30।"
        }
        if (q.contains("आज का ब्रीफिंग") || q.contains("daily briefing") || q.contains("दिन की जानकारी")) {
            val date = java.text.SimpleDateFormat("EEEE, dd MMMM", Locale("hi", "IN")).format(now.time)
            val time = java.text.SimpleDateFormat("hh:mm a", Locale("hi", "IN")).format(now.time)
            val battery = registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = battery?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
            return "आज $date है। अभी समय $time है। " + if (level >= 0) "फ़ोन की बैटरी $level प्रतिशत है। आपका दिन अच्छा रहे।" else "आपका दिन अच्छा रहे।"
        }
        return when {
            listOf("समय", "टाइम", "time", "बजे").any { q.contains(it) } -> {
                val fmt = java.text.SimpleDateFormat("hh:mm a", Locale("hi", "IN"))
                "अभी समय ${fmt.format(now.time)} है।"
            }
            listOf("तारीख", "आज कौन सा दिन", "date", "आज की डेट", "दिनांक").any { q.contains(it) } -> {
                val fmt = java.text.SimpleDateFormat("EEEE, dd MMMM yyyy", Locale("hi", "IN"))
                "आज ${fmt.format(now.time)} है।"
            }
            listOf("बैटरी", "battery", "चार्ज कितना").any { q.contains(it) } -> {
                val battery = registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val level = battery?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = battery?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
                if (level >= 0 && scale > 0) "फ़ोन की बैटरी ${level * 100 / scale} प्रतिशत है।"
                else "अभी बैटरी की जानकारी नहीं मिल पाई।"
            }
            listOf("वाई फाई", "वाईफाई", "wi-fi", "wifi").any { q.contains(it) } -> {
                startActivity(Intent(android.provider.Settings.ACTION_WIFI_SETTINGS))
                "Wi-Fi Settings खोल रहा हूँ।"
            }
            listOf("ब्लूटूथ", "bluetooth").any { q.contains(it) } -> {
                startActivity(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS))
                "Bluetooth Settings खोल रहा हूँ।"
            }
            listOf("सेटिंग खोल", "सेटिंग्स खोल", "open settings", "फोन सेटिंग").any { q.contains(it) } -> {
                startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
                "फ़ोन Settings खोल रहा हूँ।"
            }
            listOf("अलार्म खोल", "अलार्म लगाना", "alarm", "घड़ी खोल").any { q.contains(it) } -> {
                startActivity(Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS))
                "Alarm स्क्रीन खोल रहा हूँ।"
            }
            listOf("कैमरा खोल", "कैमरा", "camera", "take a photo").any { q.contains(it) } -> {
                openExternal(Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE), "कैमरा")
            }
            // Photo actions use Android's system picker; deletion always goes through Android confirmation.
            q.contains("फोटो भेजो") || q.contains("photo share") || q.contains("तस्वीर भेजो") -> {
                photoSharePicker.launch("image/*")
                "फोटो चुनें। इसके बाद Android शेयर स्क्रीन खुलेगी; भेजने से पहले प्राप्तकर्ता और फोटो जाँच लें।"
            }
            q.contains("फोटो हटाओ") || q.contains("photo delete") || q.contains("तस्वीर हटाओ") -> {
                photoDeletePicker.launch("image/*")
                "हटाने वाली फोटो चुनें। Android की अगली स्क्रीन पर डिलीट की पुष्टि करनी होगी।"
            }
            q.contains("जनवरी की फोटो") || q.contains("1 jan की फोटो") || q.contains("पहली जनवरी की फोटो") ||
                q.contains("gallery खोलो") || q.contains("गैलरी खोलो") || q.contains("photos दिखाओ") -> {
                photoSharePicker.launch("image/*")
                "फोटो पिकर खोल रहा हूँ। तारीख के अनुसार फोटो देखने के लिए पिकर में तारीख या एल्बम से चुनें।"
            }
            q.contains("कॉन्टैक्ट चुनो") || q.contains("contact चुनो") || q.contains("किसी का नंबर दिखाओ") -> {
                openExternal(Intent(Intent.ACTION_PICK, android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI), "कॉन्टैक्ट चुनें")
            }
            q.startsWith("नंबर मिलाओ ") || q.startsWith("call number ") || q.startsWith("कॉल करो ") -> {
                val number = input.substringAfter(" ").trim().replace(Regex("[^+0-9]"), "")
                if (number.isBlank()) "किस नंबर पर कॉल करनी है?"
                else openExternal(Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:$number")), "कॉल करने से पहले नंबर जाँचें")
            }
            q.contains("कॉन्टैक्ट खोलो") || q.contains("contacts खोलो") || q == "contacts" -> {
                openExternal(Intent(Intent.ACTION_VIEW, android.provider.ContactsContract.Contacts.CONTENT_URI), "Contacts")
            }
            q.contains("फाइल चुनो") || q.contains("फाइल खोलो") || q.contains("choose file") || q.contains("open file") -> {
                val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                openExternal(pick, "फ़ाइल चुनें")
            }
            q.contains("डाउनलोड खोलो") || q.contains("downloads खोलो") || q.contains("download folder") -> {
                val downloads = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(android.net.Uri.parse("content://com.android.providers.downloads.documents/root/downloads"), "*/*")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                openExternal(downloads, "Downloads")
            }
            q.startsWith("कैलेंडर में इवेंट जोड़ो ") || q.startsWith("calendar add event ") -> {
                val title = if (q.startsWith("कैलेंडर में इवेंट जोड़ो ")) input.substringAfter("कैलेंडर में इवेंट जोड़ो ").trim()
                    else input.substringAfter("calendar add event ").trim()
                if (title.isBlank()) "इवेंट का नाम बोलें।"
                else openExternal(Intent(Intent.ACTION_INSERT, android.provider.CalendarContract.Events.CONTENT_URI)
                    .putExtra(android.provider.CalendarContract.Events.TITLE, title)
                    .putExtra(android.provider.CalendarContract.Events.DESCRIPTION, "RS AI द्वारा बनाया गया इवेंट"), "Calendar में इवेंट जाँचकर सेव करें")
            }
            q.startsWith("रिमाइंडर लगाओ ") || q.startsWith("remind me ") -> {
                val reminder = if (q.startsWith("रिमाइंडर लगाओ ")) input.substringAfter("रिमाइंडर लगाओ ").trim()
                    else input.substringAfter("remind me ").trim()
                if (reminder.isBlank()) "किस बात का रिमाइंडर लगाना है?"
                else openExternal(Intent(Intent.ACTION_INSERT, android.provider.CalendarContract.Events.CONTENT_URI)
                    .putExtra(android.provider.CalendarContract.Events.TITLE, reminder)
                    .putExtra(android.provider.CalendarContract.Events.DESCRIPTION, "RS AI Reminder"), "Calendar में reminder का समय चुनें और सेव करें")
            }
            // Open a named WhatsApp chat and type the requested draft using the user's explicitly enabled Accessibility Service.
            // Instagram DM draft: Instagram opens its share/recipient flow; the user chooses the recipient and sends manually.
            q.contains(" को instagram पर मैसेज भेजो कि ") || q.contains(" को इंस्टाग्राम पर मैसेज भेजो कि ") -> {
                val match = Regex("(?i)^(.+?) को (?:instagram|इंस्टाग्राम) पर मैसेज भेजो कि (.+)$").matchEntire(input.trim())
                    ?: return "इस तरह बोलें: राहुल को Instagram पर मैसेज भेजो कि नमस्ते।"
                val contact = match.groupValues[1].trim()
                val message = match.groupValues[2].trim()
                if (contact.isBlank() || message.isBlank()) return "नाम और मैसेज दोनों बोलें।"
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                    setPackage("com.instagram.android")
                }
                return try {
                    startActivity(share)
                    "$contact के लिए Instagram शेयर स्क्रीन खुली है। DM में सही व्यक्ति चुनें, मैसेज जाँचें और Send खुद दबाएँ।"
                } catch (_: Exception) {
                    openExternal(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage("com.instagram.android"), "Instagram")
                    "Instagram खुल गया। $contact की चैट खोलकर मैसेज खुद पेस्ट करें और जाँचकर भेजें।"
                }
            }
            // Generic message command means SMS; user chooses the contact and confirms sending.
            q.contains(" को मैसेज भेजो कि ") || q.contains(" को sms भेजो कि ") -> {
                val match = Regex("(?i)^(.+?) को (?:मैसेज|sms) भेजो कि (.+)$").matchEntire(input.trim())
                    ?: return "इस तरह बोलें: राहुल को मैसेज भेजो कि मैं पहुँच गया हूँ।"
                val contact = match.groupValues[1].trim()
                val message = match.groupValues[2].trim()
                if (contact.isBlank() || message.isBlank()) return "संपर्क का नाम और मैसेज दोनों बोलें।"
                getSharedPreferences("rs_ai_sms_draft", Context.MODE_PRIVATE).edit().putString("contact", contact).putString("message", message).apply()
                smsContactPicker.launch(null)
                return "$contact का संपर्क चुनें। SMS ड्राफ्ट खुलेगा; भेजने से पहले जाँचकर Send दबाएँ।"
            }
            q.contains(" को whatsapp पर मैसेज भेजो कि ") || q.contains(" को व्हाट्सएप पर मैसेज भेजो कि ") -> {
                val match = Regex("(?i)^(.+?) को (?:whatsapp|व्हाट्सएप) पर मैसेज भेजो कि (.+)$").matchEntire(input.trim())
                    ?: return "इस तरह बोलें: राहुल को WhatsApp पर मैसेज भेजो कि मैं पहुँच गया हूँ।"
                val contact = match.groupValues[1].trim()
                val message = match.groupValues[2].trim()
                if (contact.isBlank() || message.isBlank()) return "नाम और मैसेज दोनों बोलें।"
                val prefs = getSharedPreferences("rs_ai_whatsapp_draft", Context.MODE_PRIVATE)
                prefs.edit().putString("contact", contact).putString("message", message).putBoolean("pending", true).putInt("stage", 0).apply()
                val enabled = android.provider.Settings.Secure.getString(contentResolver, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
                val serviceEnabled = enabled.contains("$packageName/.WhatsAppDraftAccessibilityService") || enabled.contains("$packageName/in.ritik.rsai.WhatsAppDraftAccessibilityService")
                if (!serviceEnabled) {
                    try { startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    catch (_: Exception) { return "पहले Android Settings में RS AI WhatsApp Draft Service चालू करें।" }
                    return "RS AI की Accessibility Service चालू करें। फिर वही कमांड दोबारा बोलें।"
                }
                val launch = packageManager.getLaunchIntentForPackage("com.whatsapp")
                    ?: return "WhatsApp इंस्टॉल नहीं है।"
                startActivity(launch)
                return "$contact की WhatsApp चैट खोलकर मैसेज टाइप करने की कोशिश करूँगा। Send तुम दबाना।"
            }
            // Legacy share-style command remains available.
            q.startsWith("whatsapp पर मैसेज लिखो ") || q.startsWith("whatsapp message ") || q.startsWith("व्हाट्सएप पर मैसेज लिखो ") -> {
                val message = when {
                    q.startsWith("whatsapp पर मैसेज लिखो ") -> input.substringAfter("whatsapp पर मैसेज लिखो ").trim()
                    q.startsWith("व्हाट्सएप पर मैसेज लिखो ") -> input.substringAfter("व्हाट्सएप पर मैसेज लिखो ").trim()
                    else -> input.substringAfter("whatsapp message ").trim()
                }
                if (message.isBlank()) "WhatsApp पर क्या मैसेज लिखना है?"
                else {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, message)
                        setPackage("com.whatsapp")
                    }
                    if (share.resolveActivity(packageManager) == null) "WhatsApp इंस्टॉल नहीं है।"
                    else openExternal(share, "WhatsApp में मैसेज तैयार करें")
                }
            }
            q.startsWith("gmail में ईमेल लिखो ") || q.startsWith("email लिखो ") -> {
                val recipient = input.substringAfter("ईमेल लिखो ", "").trim()
                    .ifBlank { input.substringAfter("email लिखो ", "").trim() }
                if (recipient.isBlank()) "ईमेल किस पते पर लिखना है?"
                else {
                    val address = recipient.substringBefore(" विषय ").trim()
                    val subject = recipient.substringAfter(" विषय ", "").substringBefore(" संदेश ").trim()
                    val body = recipient.substringAfter(" संदेश ", "").trim()
                    val mail = Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:" + android.net.Uri.encode(address))).apply {
                        if (subject.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, subject)
                        if (body.isNotBlank()) putExtra(Intent.EXTRA_TEXT, body)
                    }
                    openExternal(mail, "Gmail में ईमेल ड्राफ्ट")
                }
            }
            q.startsWith("chrome में ") || q.startsWith("क्रोम में ") -> {
                val raw = input.substringAfter("में ").trim()
                    .replace(Regex("(?i)\\s*(खोलो|open)$"), "").trim()
                if (raw.isBlank()) "Chrome में कौन-सी वेबसाइट या क्या खोजना है?"
                else {
                    val hasScheme = raw.startsWith("http://", true) || raw.startsWith("https://", true)
                    val looksLikeDomain = raw.matches(Regex("(?i)[a-z0-9-]+(\\.[a-z0-9-]+)+(?:/.*)?"))
                    val url = if (hasScheme) raw else if (looksLikeDomain) "https://$raw"
                        else "https://www.google.com/search?q=" + android.net.Uri.encode(raw)
                    val chrome = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).setPackage("com.android.chrome")
                    if (chrome.resolveActivity(packageManager) != null) openExternal(chrome, "Chrome में $raw")
                    else openExternal(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)), "Browser में $raw")
                }
            }
            q.startsWith("instagram पर खोजो ") || q.startsWith("इंस्टाग्राम पर खोजो ") -> {
                val term = input.substringAfter("खोजो ").trim()
                if (term.isBlank()) "Instagram पर क्या खोजना है?"
                else openExternal(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.instagram.com/explore/tags/" + android.net.Uri.encode(term.replace(" ", "")) + "/")), "Instagram खोज")
            }
            q.startsWith("instagram प्रोफाइल ") || q.startsWith("इंस्टाग्राम प्रोफाइल ") -> {
                val username = input.substringAfter("प्रोफाइल ").trim().removePrefix("@")
                if (username.isBlank()) "Instagram username बोलें।"
                else openExternal(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.instagram.com/" + android.net.Uri.encode(username) + "/")), "Instagram प्रोफाइल")
            }
            q.startsWith("रास्ता बताओ ") || q.startsWith("नेविगेशन शुरू करो ") -> {
                val prefix = if (q.startsWith("रास्ता बताओ ")) "रास्ता बताओ " else "नेविगेशन शुरू करो "
                val destination = input.substringAfter(prefix).trim()
                if (destination.isBlank()) "कहाँ जाना है?"
                else openExternal(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("google.navigation:q=" + android.net.Uri.encode(destination))), "Maps Navigation")
            }
            q.contains("google photos खोलो") || q.contains("गूगल फोटो खोलो") || q == "photos खोलो" -> {
                launchInstalledAppByVoice("Google Photos")
            }
            // Natural Hindi shortcuts for searching videos and songs on YouTube.
            q.startsWith("वीडियो लगाओ ") || q.startsWith("वीडियो खोजो ") ||
                q.startsWith("गाना चलाओ ") || q.startsWith("गाना खोजो ") -> {
                val prefix = listOf("वीडियो लगाओ ", "वीडियो खोजो ", "गाना चलाओ ", "गाना खोजो ").first { q.startsWith(it) }
                val searchText = input.substring(prefix.length).trim()
                if (searchText.isBlank()) "कौन-सा वीडियो या गाना खोजना है?"
                else openExternal(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.youtube.com/results?search_query=" + android.net.Uri.encode(searchText))), "YouTube में $searchText खोज")
            }
            q.endsWith(" यूट्यूब पर लगाओ") || q.endsWith(" youtube पर लगाओ") -> {
                val searchText = input.replace(Regex("(?i)\\s+(यूट्यूब|youtube) पर लगाओ$"), "").trim()
                if (searchText.isBlank()) "YouTube पर क्या खोजना है?"
                else openExternal(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.youtube.com/results?search_query=" + android.net.Uri.encode(searchText))), "YouTube में $searchText खोज")
            }
            listOf("मोटू पतलू लगाओ", "मोटू पतलू चलाओ", "तारक मेहता लगाओ", "तारक मेहता चलाओ").any { q == it } -> {
                val searchText = input.trim().replace(Regex("(?i)\\s+(लगाओ|चलाओ)$"), "")
                openExternal(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.youtube.com/results?search_query=" + android.net.Uri.encode(searchText))), "YouTube में $searchText खोज")
            }
            listOf("youtube में ", "यूट्यूब में ", "youtube पर ", "यूट्यूब पर ", "youtube search ", "यूट्यूब सर्च ").any { q.startsWith(it) } -> {
                val prefix = listOf("youtube में ", "यूट्यूब में ", "youtube पर ", "यूट्यूब पर ", "youtube search ", "यूट्यूब सर्च ").first { q.startsWith(it) }
                val searchText = input.substring(prefix.length).trim()
                    .replace(Regex("(?i)\\s*(लगाओ|चलाओ|खोजो|सर्च करो|search|play)$"), "").trim()
                if (searchText.isBlank()) "YouTube पर क्या खोजना है, वह भी बोलें।"
                else openExternal(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.youtube.com/results?search_query=" + android.net.Uri.encode(searchText))), "YouTube में $searchText खोज")
            }
            listOf("यूट्यूब खोल", "यूट्यूब", "youtube").any { q.contains(it) } -> {
                openExternal(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.youtube.com")), "YouTube")
            }
            listOf("maps में ", "मैप्स में ", "google maps में ", "नक्शे में ").any { q.startsWith(it) } -> {
                val prefix = listOf("maps में ", "मैप्स में ", "google maps में ", "नक्शे में ").first { q.startsWith(it) }
                val place = input.substring(prefix.length).trim()
                    .replace(Regex("(?i)\\s*(खोजो|ढूंढो|दिखाओ|search|खोलो)$"), "").trim()
                if (place.isBlank()) "Maps में कौन-सी जगह खोजनी है?"
                else openExternal(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("geo:0,0?q=" + android.net.Uri.encode(place))), "Maps में $place")
            }
            listOf("मैप खोल", "मैप्स", "नक्शा", "maps", "google maps").any { q.contains(it) } -> {
                openExternal(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("geo:0,0?q=nearby places")), "Google Maps")
            }
            listOf("ब्राउज़र खोल", "इंटरनेट खोल", "browser", "open internet").any { q.contains(it) } -> {
                openExternal(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com")), "Browser")
            }
            listOf("कैलकुलेटर खोल", "calculator", "गणना").any { q.contains(it) } -> openExternal(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR), "Calculator")
            listOf("कैलेंडर खोल", "calendar").any { q.contains(it) } -> openExternal(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR), "Calendar")
            listOf("कॉन्टैक्ट खोल", "contacts", "संपर्क खोल").any { q.contains(it) } -> openExternal(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("content://contacts/people/")), "Contacts")
            listOf("मैसेज खोल", "messages", "संदेश खोल").any { q.contains(it) } -> openExternal(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING), "Messages")
            listOf("फोन खोल", "डायलर खोल", "dialer", "phone app").any { q.contains(it) } -> openExternal(Intent(Intent.ACTION_DIAL), "Phone dialer")
            listOf("सेल्फी", "फ्रंट कैमरा", "front camera").any { q.contains(it) } -> openExternal(Intent("android.media.action.IMAGE_CAPTURE").putExtra("android.intent.extras.CAMERA_FACING", 1), "Front camera")
            q.startsWith("ऐप खोलो ") || q.startsWith("app खोलो ") || q.startsWith("open app ") || q.startsWith("खोलो ") ||
                q.endsWith(" खोलो") || q.endsWith(" open") || q.endsWith(" launch") -> {
                val appName = when {
                    q.startsWith("ऐप खोलो ") -> input.substringAfter("ऐप खोलो ").trim()
                    q.startsWith("app खोलो ") -> input.substringAfter("app खोलो ").trim()
                    q.startsWith("open app ") -> input.substringAfter("open app ").trim()
                    q.startsWith("खोलो ") -> input.substringAfter("खोलो ").trim()
                    q.endsWith(" खोलो") -> input.dropLast(" खोलो".length).trim()
                    q.endsWith(" open") -> input.dropLast(" open".length).trim()
                    else -> input.dropLast(" launch".length).trim()
                }
                launchInstalledAppByVoice(appName)
            }
            listOf("नमस्ते", "हेलो", "hello", "hi ").any { q.contains(it) } -> "नमस्ते! बताइए, मैं आपकी क्या मदद करूँ?"
            listOf("धन्यवाद", "थैंक यू", "thank you").any { q.contains(it) } -> "आपका स्वागत है!"
            else -> "यह कमांड अभी मेरी ऑफलाइन सूची में नहीं है। समय, तारीख, बैटरी, Wi-Fi, Bluetooth, Settings या Alarm पूछकर देखें।"
        }
    }

    private fun evaluateBasicExpression(expression: String): String? {
        val cleaned = expression.replace(" ", "")
        if (cleaned.isBlank() || cleaned.length > 60 || !cleaned.matches(Regex("[0-9.+*/()\\-]+"))) return null
        return try {
            val tokens = Regex("\\d+(?:\\.\\d+)?|[()+*/-]").findAll(cleaned).map { it.value }.toList()
            if (tokens.joinToString("") != cleaned) return null
            val values = java.util.ArrayDeque<Double>()
            val ops = java.util.ArrayDeque<Char>()
            fun precedence(op: Char) = if (op == '+' || op == '-') 1 else 2
            fun apply() {
                val b = values.removeLast()
                val a = values.removeLast()
                val op = ops.removeLast()
                values.addLast(when (op) {
                    '+' -> a + b
                    '-' -> a - b
                    '*' -> a * b
                    '/' -> if (b == 0.0) throw ArithmeticException("divide by zero") else a / b
                    else -> throw IllegalArgumentException("operator")
                })
            }
            var expectNumber = true
            for (token in tokens) {
                when {
                    token.toDoubleOrNull() != null -> { values.addLast(token.toDouble()); expectNumber = false }
                    token == "(" -> { ops.addLast('('); expectNumber = true }
                    token == ")" -> {
                        while (ops.isNotEmpty() && ops.last() != '(') apply()
                        if (ops.isEmpty()) return null
                        ops.removeLast(); expectNumber = false
                    }
                    token.length == 1 && token[0] in "+-*/" -> {
                        val op = token[0]
                        if (expectNumber && op == '-') { values.addLast(0.0) }
                        else if (expectNumber) return null
                        while (ops.isNotEmpty() && ops.last() != '(' && precedence(ops.last()) >= precedence(op)) apply()
                        ops.addLast(op); expectNumber = true
                    }
                    else -> return null
                }
            }
            if (expectNumber) return null
            while (ops.isNotEmpty()) { if (ops.last() == '(') return null; apply() }
            if (values.size != 1) return null
            val result = values.removeLast()
            if (!result.isFinite()) null else java.math.BigDecimal.valueOf(result).stripTrailingZeros().toPlainString()
        } catch (_: Exception) { null }
    }

    private fun checkAiServer(endpoint: String, callback: (String) -> Unit) {
        Thread {
            var connection: HttpURLConnection? = null
            val result = try {
                val url = URL(endpoint.trim().trimEnd('/') + "/health")
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10000
                    readTimeout = 10000
                }
                val code = connection.responseCode
                val body = if (code in 200..299) connection.inputStream.bufferedReader().use { it.readText() } else ""
                val aiReady = if (body.isNotBlank()) JSONObject(body).optBoolean("aiConfigured", false) else false
                if (code in 200..299 && aiReady) "कनेक्शन सफल है। RS AI Worker और AI binding तैयार हैं।"
                else if (code in 200..299) "Worker चल रहा है, लेकिन Cloudflare AI binding सेट नहीं है।"
                else "Server ने HTTP $code जवाब दिया। Worker settings जाँचें।"
            } catch (_: Exception) {
                "Server से कनेक्शन नहीं हो पाया। URL और इंटरनेट जाँचें।"
            } finally {
                connection?.disconnect()
            }
            runOnUiThread { callback(result) }
        }.start()
    }

    private fun askGenerativeAi(endpoint: String, prompt: String, callback: (String) -> Unit) {
        Thread {
            var connection: HttpURLConnection? = null
            val result = try {
                val url = URL(endpoint.trim().trimEnd('/') + "/chat")
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 45000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                val payload = JSONObject().put("message", prompt).toString()
                connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (code in 200..299) {
                    val json = JSONObject(body)
                    json.optString("response").ifBlank { "AI से जवाब नहीं मिला।" }
                } else {
                    "AI सेवा से जवाब नहीं मिला (HTTP $code)। बाद में फिर कोशिश करें।"
                }
            } catch (_: java.net.SocketTimeoutException) {
                "AI सेवा का जवाब आने में अधिक समय लगा। इंटरनेट जाँचकर दोबारा कोशिश करें।"
            } catch (_: Exception) {
                "AI सेवा से कनेक्शन नहीं हो पाया। Worker URL और इंटरनेट जाँचें।"
            } finally {
                connection?.disconnect()
            }
            callback(result)
        }.start()
    }

    private fun sendDisciplineCommand(action: String, value: String = "", index: Int = 0, time: String = "", message: String = ""): String {
        val pairCode = getSharedPreferences("rs_ai_app_settings", Context.MODE_PRIVATE)
            .getString("discipline_pair_code", "").orEmpty().trim()
        if (pairCode.isBlank()) return "पहले MY DISCIPLINE में Settings खोलकर RS AI Pairing Code बनाएँ, फिर उसे RS AI Settings में सेव करें।"
        val command = Intent().setClassName("com.ritik.mydiscipline", "com.ritik.mydiscipline.MainActivity").apply {
            this.action = "com.ritik.mydiscipline.RSAI_CONTROL"
            putExtra("rsai_pair_code", pairCode)
            putExtra("rsai_action", action)
            putExtra("rsai_value", value)
            putExtra("rsai_index", index)
            putExtra("rsai_time", time)
            putExtra("rsai_message", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        return openExternal(command, "MY DISCIPLINE command")
    }

    private fun launchInstalledAppByVoice(appName: String): String {
        if (appName.isBlank()) return "किस ऐप को खोलना है, उसका नाम बोलें।"
        return try {
            val aliases = mapOf(
                "whatsapp" to "com.whatsapp", "व्हाट्सएप" to "com.whatsapp",
                "instagram" to "com.instagram.android", "इंस्टाग्राम" to "com.instagram.android",
                "youtube" to "com.google.android.youtube", "यूट्यूब" to "com.google.android.youtube",
                "maps" to "com.google.android.apps.maps", "मैप्स" to "com.google.android.apps.maps",
                "google maps" to "com.google.android.apps.maps",
                "chrome" to "com.android.chrome", "क्रोम" to "com.android.chrome",
                "gmail" to "com.google.android.gm", "जीमेल" to "com.google.android.gm",
                "photos" to "com.google.android.apps.photos", "google photos" to "com.google.android.apps.photos"
            )
            val wanted = appName.trim().lowercase(Locale.ROOT)
            val packageName = aliases[wanted]
            if (packageName != null) {
                val direct = packageManager.getLaunchIntentForPackage(packageName)
                if (direct != null) return openExternal(direct, appName)
            }
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val matches = packageManager.queryIntentActivities(launcherIntent, 0)
            val app = matches.firstOrNull {
                it.loadLabel(packageManager).toString().trim().lowercase(Locale.ROOT) == wanted
            } ?: matches.firstOrNull {
                val label = it.loadLabel(packageManager).toString().trim().lowercase(Locale.ROOT)
                label.startsWith(wanted) || wanted.startsWith(label)
            }
            if (app == null) return "इस नाम का ऐप नहीं मिला। ऐप का नाम साफ़ बोलकर फिर कोशिश करें।"
            val launch = packageManager.getLaunchIntentForPackage(app.activityInfo.packageName)
                ?: return "इस ऐप को सीधे खोलने की अनुमति उपलब्ध नहीं है।"
            openExternal(launch, app.loadLabel(packageManager).toString())
        } catch (_: Exception) {
            "ऐप खोलने में समस्या आई।"
        }
    }

    private fun openExternal(intent: Intent, label: String): String {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
            "$label भेज रहा हूँ।"
        } catch (_: Exception) {
            "$label खोलने के लिए MY DISCIPLINE इंस्टॉल होना चाहिए।"
        }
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
private fun RsAiApp(onProcessCommand: (String) -> String, onAskAi: (String, String, (String) -> Unit) -> Unit, onCheckAi: (String, (String) -> Unit) -> Unit, onSpeak: (String) -> Unit, onSpeechRateChange: (Float) -> Unit,
    onSpeechPitchChange: (Float) -> Unit,
    onStopSpeaking: () -> Unit,
    autoListenOnStart: Boolean,
    voiceOptions: () -> List<VoiceOption>,
    selectedVoiceName: () -> String,
    onSelectVoice: (String) -> Unit,
    credentialsConfigured: Boolean,
    onSaveCredentials: (String, String, String, String) -> Boolean
) {
    val context = LocalContext.current
    val appPrefs = remember { context.getSharedPreferences("rs_ai_app_settings", Context.MODE_PRIVATE) }
    var assistantOn by remember { mutableStateOf(appPrefs.getBoolean("assistant_on", true)) }
    var wakeWordOn by remember { mutableStateOf(appPrefs.getBoolean("wake_word_on", false)) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && assistantOn) {
            try {
                context.startForegroundService(Intent(context, WakeWordService::class.java))
                wakeWordOn = true
                appPrefs.edit().putBoolean("wake_word_on", true).apply()
                if (android.os.Build.VERSION.SDK_INT >= 33 &&
                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } catch (_: Exception) {
                wakeWordOn = false
                appPrefs.edit().putBoolean("wake_word_on", false).apply()
            }
        } else {
            wakeWordOn = false
            appPrefs.edit().putBoolean("wake_word_on", false).apply()
        }
    }
    var recognizedText by remember { mutableStateOf("नमस्ते! मैं RS AI हूँ।") }
    var listening by remember { mutableStateOf(false) }
    var currentPage by remember { mutableStateOf("Home") }
    var speechRate by remember { mutableStateOf(appPrefs.getFloat("speech_rate", 1.0f)) }
    var speechPitch by remember { mutableStateOf(appPrefs.getFloat("speech_pitch", 1.0f)) }
    var speechLanguage by remember { mutableStateOf(appPrefs.getString("speech_language", "hi-IN").orEmpty()) }
        var disciplinePairCode by remember { mutableStateOf(appPrefs.getString("discipline_pair_code", "").orEmpty()) }
    val historyPrefs = remember { context.getSharedPreferences("rs_ai_voice_history", Context.MODE_PRIVATE) }
    val history = remember {
        mutableStateListOf<String>().apply {
            addAll(historyPrefs.getString("items", "").orEmpty().split("\u001F").filter { it.isNotBlank() }.take(50))
        }
    }

    val taskPrefs = remember { context.getSharedPreferences("rs_ai_voice_features", Context.MODE_PRIVATE) }
    val tasks = remember {
        mutableStateListOf<String>().apply {
            addAll(taskPrefs.getString("voice_tasks", "").orEmpty().split("\u001E").filter { it.isNotBlank() })
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        listening = false
        val spoken = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            val offlineResponse = onProcessCommand(spoken)
            if (spoken.contains("हिंदी voice चुनो", true) || spoken.contains("switch voice to hindi", true)) speechLanguage = "hi-IN"
            if (spoken.contains("english voice चुनो", true) || spoken.contains("switch voice to english", true)) speechLanguage = "en-IN"
            val notHandled = offlineResponse.startsWith("यह कमांड अभी मेरी ऑफलाइन सूची में नहीं है।")
            if (notHandled) {
                val cloudPrefs = context.getSharedPreferences("rs_ai_cloud", Context.MODE_PRIVATE)
                val endpoint = cloudPrefs.getString("worker_url", "").orEmpty().trim().trimEnd('/')
                if (endpoint.startsWith("https://") && endpoint.endsWith(".workers.dev")) {
                    recognizedText = "आपका सवाल समझ गया। AI जवाब तैयार कर रहा है…"
                    onAskAi(endpoint, "आप RS AI हैं। सरल हिंदी में उपयोगी और सुरक्षित जवाब दें। उपयोगकर्ता का सवाल: $spoken") { aiResponse ->
                        recognizedText = aiResponse
                        history.add(0, "आप: $spoken\\nRS AI: $aiResponse")
                        while (history.size > 50) history.removeAt(history.lastIndex)
                        historyPrefs.edit().putString("items", history.joinToString("\u001F")).apply()
                        onSpeak(aiResponse)
                    }
                } else {
                    val response = "यह सवाल ऑनलाइन AI से पूछना होगा। पहले AI Chat में Cloudflare Worker URL सेव करें।"
                    recognizedText = response
                    history.add(0, "आप: $spoken\\nRS AI: $response")
                    while (history.size > 50) history.removeAt(history.lastIndex)
                    historyPrefs.edit().putString("items", history.joinToString("\u001F")).apply()
                    onSpeak(response)
                }
            } else {
                recognizedText = offlineResponse
                history.add(0, "आप: $spoken\\nRS AI: $offlineResponse")
                while (history.size > 50) history.removeAt(history.lastIndex)
                historyPrefs.edit().putString("items", history.joinToString("\u001F")).apply()
                onSpeak(offlineResponse)
            }
        } else {
            recognizedText = "आवाज़ समझ नहीं आई। दोबारा कोशिश करें।"
        }
        // The wake-word service pauses while the foreground speech recognizer handles the command.
        // Resume it after the one-shot command capture finishes.
        if (wakeWordOn && assistantOn &&
            context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            try {
                context.startForegroundService(Intent(context, WakeWordService::class.java))
            } catch (_: Exception) {
                recognizedText = "Hey RS सेवा फिर शुरू नहीं हो सकी। RS AI खोलकर Hey RS सेटिंग जाँचें।"
            }
        }
    }

    LaunchedEffect(Unit) {
        // Restore the user's saved choice when RS AI is opened again.
        if (wakeWordOn && assistantOn &&
            context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            try {
                context.startForegroundService(Intent(context, WakeWordService::class.java))
            } catch (_: Exception) {
                wakeWordOn = false
                appPrefs.edit().putBoolean("wake_word_on", false).apply()
            }
        }
    }

    LaunchedEffect(autoListenOnStart) {
        if (autoListenOnStart && assistantOn) {
            currentPage = "Home"
            recognizedText = "Hey RS! बताइए, मैं सुन रहा हूँ…"
            listening = true
            val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLanguage)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "RS AI से अपना सवाल बोलें")
            }
            try {
                speechLauncher.launch(request)
            } catch (_: Exception) {
                listening = false
                recognizedText = "Speech Recognition उपलब्ध नहीं है।"
            }
        }
    }

    BackHandler(enabled = currentPage != "Home") {
        currentPage = "Home"
    }

    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = Night) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF111B36), Night, Color(0xFF130D27))))
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (currentPage != "Home") {
                            Button(
                                onClick = { currentPage = "Home" },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF243653))
                            ) {
                                Icon(Icons.Default.ArrowBack, contentDescription = "वापस जाएँ")
                            }
                            Spacer(Modifier.size(8.dp))
                        }
                        Column {
                            Text("RITIK APP STUDIO", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text("RS AI", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    Text("SMART ASSISTANT", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(18.dp))
                when (currentPage) {
                    "Settings" -> SettingsPage(
                        assistantOn = assistantOn,
                        onAssistantChange = { assistantOn = it; appPrefs.edit().putBoolean("assistant_on", it).apply(); if (!it) { listening = false; context.stopService(Intent(context, WakeWordService::class.java)); wakeWordOn = false; appPrefs.edit().putBoolean("wake_word_on", false).apply() } },
                        wakeWordOn = wakeWordOn,
                        onWakeWordChange = { enabled ->
                            if (!enabled) {
                                context.stopService(Intent(context, WakeWordService::class.java))
                                wakeWordOn = false
                                appPrefs.edit().putBoolean("wake_word_on", false).apply()
                            } else if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                if (android.os.Build.VERSION.SDK_INT >= 33 &&
                                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                try {
                                    context.startForegroundService(Intent(context, WakeWordService::class.java))
                                    wakeWordOn = true
                                    appPrefs.edit().putBoolean("wake_word_on", true).apply()
                                } catch (_: Exception) {
                                    wakeWordOn = false
                                    appPrefs.edit().putBoolean("wake_word_on", false).apply()
                                }
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        speechRate = speechRate,
                        onRateChange = { speechRate = it; appPrefs.edit().putFloat("speech_rate", it).apply(); onSpeechRateChange(it) },
                        speechPitch = speechPitch,
                        onPitchChange = { speechPitch = it; appPrefs.edit().putFloat("speech_pitch", it).apply(); onSpeechPitchChange(it) },
                        credentialsConfigured = credentialsConfigured,
                        onSaveCredentials = onSaveCredentials,
                        speechLanguage = speechLanguage,
                        onLanguageChange = { speechLanguage = it; appPrefs.edit().putString("speech_language", it).apply() },
                        onStopSpeaking = onStopSpeaking,
                        voiceOptions = voiceOptions(),
                        selectedVoiceName = selectedVoiceName(),
                        onSelectVoice = onSelectVoice,
                        onPreviewVoice = { onSpeak(if (speechLanguage == "hi-IN") "नमस्ते! यह RS AI की चुनी हुई आवाज़ का नमूना है।" else "Hello! This is a preview of the selected RS AI voice.") },
                        onClearLocalData = {
                            history.clear()
                            historyPrefs.edit().remove("items").apply()
                            context.getSharedPreferences("rs_ai_cloud", Context.MODE_PRIVATE).edit().remove("chat_history").apply()
                        },
                        disciplinePairCode = disciplinePairCode,
                        onDisciplinePairCodeChange = { value ->
                            val cleaned = value.uppercase(Locale.ROOT).filter { it.isLetterOrDigit() }.take(12)
                            disciplinePairCode = cleaned
                            appPrefs.edit().putString("discipline_pair_code", cleaned).apply()
                        }
                    )
                    "Tasks" -> TasksPage(tasks = tasks, onAdd = { task ->
                        tasks.add(task)
                        while (tasks.size > 100) tasks.removeAt(0)
                        taskPrefs.edit().putString("voice_tasks", tasks.joinToString("\u001E")).apply()
                    }, onComplete = { index ->
                        if (index in tasks.indices) {
                            tasks.removeAt(index)
                            taskPrefs.edit().putString("voice_tasks", tasks.joinToString("\u001E")).apply()
                        }
                    }, onDelete = { index ->
                        if (index in tasks.indices) {
                            tasks.removeAt(index)
                            taskPrefs.edit().putString("voice_tasks", tasks.joinToString("\u001E")).apply()
                        }
                    })
                    "History" -> HistoryPage(history, onClear = {
                        history.clear()
                        historyPrefs.edit().remove("items").apply()
                    })
                    "AI Chat" -> AiChatPage(onSpeak = onSpeak, onAskAi = onAskAi, onCheckAi = onCheckAi, speechLanguage = speechLanguage)
                    else -> HomePage(
                        assistantOn = assistantOn,
                        listening = listening,
                        recognizedText = recognizedText,
                        onTalk = {
                            if (assistantOn) {
                                listening = true
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLanguage)
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "RS AI से बोलकर पूछें")
                                }
                                try {
                                    speechLauncher.launch(intent)
                                } catch (_: Exception) {
                                    listening = false
                                    recognizedText = "इस फ़ोन में Speech Recognition उपलब्ध नहीं है।"
                                }
                            }
                        }
                    )
                }

                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NavItem("Home", currentPage == "Home", { currentPage = "Home" }) {
                        Icon(Icons.Default.Home, contentDescription = null)
                    }
                    NavItem("Tasks", currentPage == "Tasks", { currentPage = "Tasks" }) {
                        Text("✓", color = if (currentPage == "Tasks") Gold else Muted, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                    NavItem("History", currentPage == "History", { currentPage = "History" }) {
                        Icon(Icons.Default.History, contentDescription = null)
                    }
                    NavItem("AI", currentPage == "AI Chat", { currentPage = "AI Chat" }) {
                        Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    NavItem("Settings", currentPage == "Settings", { currentPage = "Settings" }) {
                        Icon(Icons.Default.Settings, contentDescription = null)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Version 1.1.0 • RITIK APP STUDIO", color = Color(0xFF65718C), fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}

@Composable
private fun TasksPage(
    tasks: List<String>,
    onAdd: (String) -> Unit,
    onComplete: (Int) -> Unit,
    onDelete: (Int) -> Unit
) {
    var taskText by remember { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("MY TASKS", color = Gold, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Text("अपने काम जोड़ें और पूरे होने पर टिक करें। ये सूची इसी फ़ोन में सेव रहती है।", color = Muted, fontSize = 13.sp)
        OutlinedTextField(
            value = taskText,
            onValueChange = { taskText = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("नया टास्क लिखें") },
            singleLine = true
        )
        Button(
            onClick = {
                val value = taskText.trim()
                if (value.isNotEmpty()) {
                    onAdd(value)
                    taskText = ""
                }
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF254B70))
        ) { Text("＋  टास्क जोड़ें", color = Color.White) }
        Text("बाकी टास्क: ${tasks.size}", color = Cyan, fontWeight = FontWeight.Bold)
        if (tasks.isEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth()) {
                Text("अभी कोई टास्क नहीं है। ऊपर से पहला टास्क जोड़ें या बोलें: टास्क जोड़ो Maths revision", color = Muted, modifier = Modifier.padding(16.dp))
            }
        } else {
            tasks.forEachIndexed { index, task ->
                Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${index + 1}. $task", color = Color.White, modifier = Modifier.weight(1f), fontSize = 14.sp)
                        TextButton(onClick = { onComplete(index) }) { Text("पूरा", color = Cyan) }
                        TextButton(onClick = { onDelete(index) }) { Text("हटाएँ", color = Color(0xFFFF8585)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomePage(
    assistantOn: Boolean,
    listening: Boolean,
    recognizedText: String,
    onTalk: () -> Unit
) {
    val orbScale by animateFloatAsState(
        targetValue = if (listening) 1.10f else 1.0f,
        animationSpec = tween(durationMillis = 420),
        label = "rs_ai_orb_scale"
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier.size(178.dp).graphicsLayer(scaleX = orbScale, scaleY = orbScale).background(
                Brush.radialGradient(listOf(Color(0xFFB9F8FF), Color(0xFF4A8DFF), Color(0xFF7139C9), Color.Transparent)),
                CircleShape
            ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier.size(120.dp).background(
                    Brush.linearGradient(listOf(Color(0xFF8DEBFF), Color(0xFFB18BFF), Color(0xFFFFB6D9))),
                    CircleShape
                ),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Mic, contentDescription = "RS AI microphone", tint = Color.White, modifier = Modifier.size(52.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(if (listening) "LISTENING…" else "YOUR SMART VOICE ASSISTANT", color = Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Panel)
        ) {
            Column(Modifier.padding(17.dp)) {
                Text("RS AI", color = Gold, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(recognizedText, color = Color.White, fontSize = 16.sp)
            }
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onTalk,
            enabled = assistantOn,
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2766C8), disabledContainerColor = Color.DarkGray),
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) {
            Icon(Icons.Default.Mic, contentDescription = null)
            Text("  TAP TO TALK", fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
        Spacer(Modifier.height(18.dp))
        Text(if (assistantOn) "Assistant is ON" else "Assistant is OFF", color = if (assistantOn) Cyan else Muted, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        Text("Hindi speech input • Hindi voice response", color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun SettingsPage(
    assistantOn: Boolean,
    onAssistantChange: (Boolean) -> Unit,
    wakeWordOn: Boolean,
    onWakeWordChange: (Boolean) -> Unit,
    speechRate: Float,
    onRateChange: (Float) -> Unit,
    speechPitch: Float,
    onPitchChange: (Float) -> Unit,
    credentialsConfigured: Boolean,
    onSaveCredentials: (String, String, String, String) -> Boolean,
    speechLanguage: String,
    onLanguageChange: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    voiceOptions: List<VoiceOption>,
    selectedVoiceName: String,
    onSelectVoice: (String) -> Unit,
    onPreviewVoice: () -> Unit,
    onClearLocalData: () -> Unit,
    disciplinePairCode: String,
    onDisciplinePairCodeChange: (String) -> Unit
) {
    var showClearDataConfirm by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Text("SETTINGS", color = Gold, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Text("Assistant और voice preferences", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(18.dp))
        SettingRow("Assistant", "मुख्य असिस्टेंट चालू / बंद", assistantOn, onAssistantChange)
        SettingRow("Hey RS", "माइक अनुमति के साथ notification में background wake word सुनना", wakeWordOn, onWakeWordChange)
        Spacer(Modifier.height(16.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Panel)
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Voice Speed", color = Color.White, fontWeight = FontWeight.Bold)
                Text("बोलने की गति: ${String.format(Locale.US, "%.1f", speechRate)}x", color = Cyan, fontSize = 12.sp)
                Slider(value = speechRate, onValueChange = onRateChange, valueRange = 0.7f..1.4f)
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("Speech Language", color = Color.White, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onLanguageChange("hi-IN") }) { Text("हिंदी") }
            Button(onClick = { onLanguageChange("en-IN") }) { Text("English") }
        }
        Spacer(Modifier.height(14.dp))
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
            Column(Modifier.padding(16.dp)) {
                Text("Voice Pitch", color = Color.White, fontWeight = FontWeight.Bold)
                Text("Pitch: " + String.format(Locale.US, "%.1f", speechPitch), color = Cyan, fontSize = 12.sp)
                Slider(value = speechPitch, onValueChange = onPitchChange, valueRange = 0.7f..1.3f)
            }
        }
        Spacer(Modifier.height(12.dp))
        VoiceSelectionSection(voiceOptions, selectedVoiceName, onSelectVoice, onPreviewVoice)
        Spacer(Modifier.height(12.dp))
        VoiceSecuritySection(credentialsConfigured, onSaveCredentials)
        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
            Column(Modifier.padding(14.dp)) {
                Text("MY DISCIPLINE CONNECTION", color = Gold, fontWeight = FontWeight.Bold)
                Text("MY DISCIPLINE के Settings से Pairing Code बनाकर यहाँ डालें।", color = Muted, fontSize = 11.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = disciplinePairCode,
                    onValueChange = onDisciplinePairCodeChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("12-character pairing code") },
                    singleLine = true
                )
                Text("Pairing के बाद RS AI चुनिंदा Task और Alarm commands भेज सकेगा।", color = Muted, fontSize = 10.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = onStopSpeaking, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B2940))) { Text("STOP VOICE") }
        Spacer(Modifier.height(10.dp))
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
            Column(Modifier.padding(14.dp)) {
                Text("PRIVACY & LOCAL DATA", color = Gold, fontWeight = FontWeight.Bold)
                Text("Voice history और AI chat history इस फ़ोन में सेव होती हैं। इन्हें यहाँ से एक साथ साफ कर सकते हैं।", color = Muted, fontSize = 11.sp)
                Spacer(Modifier.height(8.dp))
                Button(onClick = { showClearDataConfirm = true }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B2940))) {
                    Text("CLEAR LOCAL CHAT & VOICE HISTORY")
                }
            }
        }
        if (showClearDataConfirm) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showClearDataConfirm = false },
                title = { Text("Clear local history?") },
                text = { Text("AI chat और voice history इस फ़ोन से साफ हो जाएगी। यह action वापस नहीं होगा।") },
                confirmButton = {
                    TextButton(onClick = {
                        onClearLocalData()
                        showClearDataConfirm = false
                    }) { Text("CLEAR") }
                },
                dismissButton = {
                    TextButton(onClick = { showClearDataConfirm = false }) { Text("CANCEL") }
                }
            )
        }
        InfoCard("Microphone privacy", "Hey RS चालू करने पर माइक्रोफोन foreground notification के साथ wake word सुनता है। Wake word मिलने पर ऐप अगला सवाल अपने आप सुनने की कोशिश करेगा। सामान्य सवालों के AI जवाब के लिए AI Chat में Cloudflare Worker URL सेव होना ज़रूरी है। इसे बंद करने के लिए Hey RS switch OFF करें।")
    }
}

@Composable
private fun VoiceSelectionSection(
    voices: List<VoiceOption>,
    selectedVoiceName: String,
    onSelectVoice: (String) -> Unit,
    onPreviewVoice: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.padding(14.dp)) {
            Text("VOICE SELECTION", color = Gold, fontWeight = FontWeight.Bold)
            Text("यहाँ केवल फ़ोन में उपलब्ध Hindi/English voices दिखाई देंगी।", color = Muted, fontSize = 11.sp)
            Spacer(Modifier.height(8.dp))
            if (voices.isEmpty()) {
                Text("Voice list लोड हो रही है या इस फ़ोन में अतिरिक्त voice उपलब्ध नहीं है।", color = Muted, fontSize = 12.sp)
            } else {
                val current = voices.firstOrNull { it.name == selectedVoiceName } ?: voices.first()
                Button(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                    Text(current.label, maxLines = 1)
                }
                if (expanded) {
                    voices.take(12).forEach { voice ->
                        TextButton(onClick = { onSelectVoice(voice.name); expanded = false }, modifier = Modifier.fillMaxWidth()) {
                            Text(voice.label, color = if (voice.name == selectedVoiceName) Cyan else Color.White)
                        }
                    }
                }
                Button(onClick = onPreviewVoice, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2766C8))) {
                    Icon(Icons.Default.VolumeUp, contentDescription = null)
                    Text("  PREVIEW VOICE")
                }
            }
        }
    }
}

@Composable
private fun VoiceSecuritySection(
    configured: Boolean,
    onSave: (String, String, String, String) -> Boolean
) {
    var oldPin by remember { mutableStateOf("") }
    var oldPassword by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.padding(14.dp)) {
            Text("VOICE SECURITY", color = Gold, fontWeight = FontWeight.Bold)
            Text(if (configured) "PIN और password बदलने के लिए पुराने दोनों credentials डालें।" else "Voice settings की सुरक्षा के लिए 8-digit PIN और 8-character password सेट करें।", color = Muted, fontSize = 11.sp)
            if (configured) {
                OutlinedTextField(value = oldPin, onValueChange = { oldPin = it.filter(Char::isDigit).take(8) }, label = { Text("पुराना 8-digit PIN") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = oldPassword, onValueChange = { oldPassword = it.take(8) }, label = { Text("पुराना 8-character password") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
            }
            OutlinedTextField(value = pin, onValueChange = { pin = it.filter(Char::isDigit).take(8) }, label = { Text("नया 8-digit PIN") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = confirmPin, onValueChange = { confirmPin = it.filter(Char::isDigit).take(8) }, label = { Text("PIN दोबारा लिखें") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = password, onValueChange = { password = it.take(8) }, label = { Text("नया 8-character password") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = confirmPassword, onValueChange = { confirmPassword = it.take(8) }, label = { Text("Password दोबारा लिखें") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
            if (message.isNotBlank()) Text(message, color = Cyan, fontSize = 11.sp)
            Button(onClick = {
                message = when {
                    pin.length != 8 -> "PIN ठीक 8 अंकों का होना चाहिए।"
                    confirmPin != pin -> "दोनों PIN एक जैसे नहीं हैं।"
                    password.length != 8 -> "Password ठीक 8 characters का होना चाहिए।"
                    confirmPassword != password -> "दोनों password एक जैसे नहीं हैं।"
                    !onSave(oldPin, oldPassword, pin, password) -> "पुराना PIN या password गलत है।"
                    else -> {
                        oldPin = ""; oldPassword = ""; pin = ""; confirmPin = ""; password = ""; confirmPassword = ""
                        "Voice Security credentials सुरक्षित रूप से सेव हो गए।"
                    }
                }
            }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2766C8))) {
                Text(if (configured) "UPDATE SECURITY" else "SET VOICE SECURITY")
            }
            Text("Credentials Android Keystore key से सुरक्षित HMAC रूप में रखे जाते हैं; plain text में सेव नहीं होते।", color = Muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun AiChatPage(onSpeak: (String) -> Unit, onAskAi: (String, String, (String) -> Unit) -> Unit, onCheckAi: (String, (String) -> Unit) -> Unit, speechLanguage: String) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("rs_ai_cloud", Context.MODE_PRIVATE) }
    var endpoint by remember { mutableStateOf(prefs.getString("worker_url", "").orEmpty()) }
    var question by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("ऑनलाइन AI से बात करने के लिए अपना Worker URL सेव करें।") }
    val conversation = remember { mutableStateListOf<Pair<String, String>>().apply {
        prefs.getString("chat_history", "").orEmpty().split("\u001E").filter { it.contains("\u001F") }.takeLast(40).forEach {
            val parts = it.split("\u001F", limit = 2)
            add(parts[0] to parts[1])
        }
    } }
    var mode by remember { mutableStateOf(prefs.getString("chat_mode", "General AI").orEmpty()) }
    var loading by remember { mutableStateOf(false) }
    var autoSpeak by remember { mutableStateOf(prefs.getBoolean("auto_speak", true)) }

    fun submitQuestion(rawQuestion: String) {
        val q = rawQuestion.trim()
        val url = endpoint.trim().trimEnd('/')
        if (!url.startsWith("https://") || !url.endsWith(".workers.dev")) {
            answer = "पहले सही Cloudflare Worker URL सेव करें।"
        } else if (q.isNotEmpty() && !loading) {
            val contextPrompt = buildString {
                append("You are RS AI, a safe educational assistant for a teenager. Never ask for passwords, OTPs or private information. ")
                append(when (mode) {
                    "Study" -> "Explain simply in Hindi with definition, key points and an example. "
                    "Translate" -> "Translate Hindi to English or English to Hindi. Give only the translation. "
                    "Summarize" -> "Summarize the supplied text in simple Hindi with key points. "
                    "Quiz" -> "Create five practice questions on this topic and provide answers after them. "
                    "Writing" -> "Create a clear, polite useful draft without inventing facts. "
                    "Explain" -> "Explain the topic step by step in simple Hindi, define difficult terms and give one everyday example. "
                    "Coding" -> "Help with beginner-friendly programming. Explain the logic, provide a small correct example, and point out common errors. "
                    "Grammar" -> "Correct grammar and spelling in the supplied text, then briefly explain the important corrections in Hindi. "
                    "Notes" -> "Turn the supplied topic into neat college-style notes with Definition, Key Points, English Terms and Example. "
                    "Ideas" -> "Suggest practical, original ideas and organize them into clear steps. Do not invent facts. "
                    "Interview" -> "Run a beginner-friendly practice interview: ask one question at a time and give constructive feedback on the user's answer. "
                    "Daily Planner" -> "Create a realistic day plan from the user's tasks and available time. Ask for missing details; do not assume commitments. "
                    "Weather Guide" -> "Help interpret weather information the user provides. You do not have live weather access; clearly say so and never invent current conditions or forecasts. "
                    "Web Research" -> "Help structure research and explain pasted sources. You do not have live web browsing in this app; never claim to have searched the internet or invent citations. "
                    "Calculator Pro" -> "Solve the user's arithmetic and algebra carefully, show steps, check the result, and state assumptions. "
                    "Translate Pro" -> "Translate accurately between Hindi and English, preserve tone, and explain ambiguous phrases briefly when needed. "
                    "Document Reader" -> "Analyze only the document text the user pastes into the chat. Summarize, extract key points, and answer from supplied text; never claim to have opened a file. "
                    "Notification Summary" -> "Summarize notification text only if the user manually pastes it. Remind them to remove names, codes, and private details first. "
                    "Learning Tutor" -> "Teach one step at a time, use simple Hindi, check understanding with a short practice question, and give constructive feedback. "
                    "App Launcher" -> "Explain how to find and open apps on Android. You cannot launch apps from this chat mode; do not claim to control the phone. "
                    "Smart Memory" -> "Use only the conversation context included in this request. Do not claim permanent memory or store sensitive personal details. "
                    "Focus Coach" -> "Help the user break a task into small, balanced steps with reasonable breaks. Avoid pressure or extreme schedules. "
                    "Creative Studio" -> "Help brainstorm original, age-appropriate ideas, scripts, captions, and project concepts. "
                    else -> "Answer helpfully in simple Hindi or English. "
                })
                conversation.takeLast(5).forEach { (oldQ, oldA) ->
                    append("User: ").append(oldQ).append("\nAssistant: ").append(oldA).append("\n")
                }
                append("User: ").append(q)
            }
            loading = true
            question = ""
            onAskAi(url, contextPrompt) { response ->
                answer = response
                conversation.add(q to response)
                while (conversation.size > 40) conversation.removeAt(0)
                prefs.edit().putString("chat_history", conversation.joinToString("\u001E") { it.first + "\u001F" + it.second }).apply()
                loading = false
                if (autoSpeak) onSpeak(response)
            }
        }
    }

    val voiceQuestionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            question = spoken
            submitQuestion(spoken)
        } else {
            answer = "आवाज़ समझ नहीं आई। माइक्रोफोन दबाकर दोबारा कोशिश करें।"
        }
    }

    Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Text("RS AI • GENERATIVE CHAT", color = Gold, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Text("24 AI modes • Planning • Research • Learning • Translation • Productivity", color = Muted, fontSize = 11.sp)
        Spacer(Modifier.height(8.dp))
        listOf(
            listOf("General AI", "Study", "Translate"),
            listOf("Summarize", "Quiz", "Writing"),
            listOf("Explain", "Coding", "Grammar"),
            listOf("Notes", "Ideas", "Interview"),
            listOf("Daily Planner", "Weather Guide", "Web Research"),
            listOf("Calculator Pro", "Translate Pro", "Document Reader"),
            listOf("Notification Summary", "Learning Tutor", "App Launcher"),
            listOf("Smart Memory", "Focus Coach", "Creative Studio")
        ).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                rowItems.forEach { item ->
                    Button(
                        onClick = { mode = item; prefs.edit().putString("chat_mode", item).apply() },
                        modifier = Modifier.weight(1f),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 3.dp, vertical = 7.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (mode == item) Color(0xFF2766C8) else Color(0xFF24314D)
                        )
                    ) {
                        Text(item, fontSize = 9.sp, maxLines = 1)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("SMART SUGGESTIONS • $mode", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        val suggestions = when (mode) {
            "Study", "Notes" -> listOf("इस topic के short notes बनाओ", "एक आसान example दो", "मुख्य points समझाओ")
            "Coding" -> listOf("एक beginner code example दो", "इस code की गलती समझाओ", "मुझे step-by-step सिखाओ")
            "Translate" -> listOf("इसे English में translate करो", "इसे Hindi में translate करो", "इसका आसान अर्थ बताओ")
            "Interview" -> listOf("मेरा practice interview शुरू करो", "मेरे जवाब पर feedback दो", "एक आसान सवाल पूछो")
            "Grammar", "Writing" -> listOf("इस text को सुधारो", "इसे professional बनाओ", "इसे सरल Hindi में लिखो")
            "Daily Planner" -> listOf("आज का realistic plan बनाओ", "मेरे tasks को priority दो", "पढ़ाई और breaks का schedule बनाओ")
            "Weather Guide" -> listOf("मौसम की जानकारी कैसे समझूँ?", "मैं forecast text paste करूँगा", "बारिश की तैयारी की checklist दो")
            "Web Research" -> listOf("इस topic पर research outline बनाओ", "इन sources का comparison करो", "इस जानकारी के सवाल बनाओ")
            "Calculator Pro" -> listOf("इस calculation को steps में हल करो", "मेरे answer को verify करो", "percentage और ratio समझाओ")
            "Translate Pro" -> listOf("इसे natural English में बदलो", "इसका सरल Hindi अर्थ बताओ", "formal translation करो")
            "Document Reader" -> listOf("इस pasted text का summary बनाओ", "मुख्य facts निकालो", "इस text से सवालों के जवाब दो")
            "Notification Summary" -> listOf("इस text का छोटा summary बनाओ", "जरूरी reminders अलग करो", "लंबे message को सरल करो")
            "Learning Tutor" -> listOf("मुझे beginner की तरह सिखाओ", "एक practice question दो", "मेरी गलती समझाओ")
            "App Launcher" -> listOf("Android में app कैसे खोलूँ?", "ऐप permission समझाओ", "फोन में app ढूँढने का तरीका बताओ")
            "Smart Memory" -> listOf("इस chat का recap दो", "इस बातचीत के goals बताओ", "इस session के key points निकालो")
            "Focus Coach" -> listOf("मेरे task को छोटे steps में बाँटो", "एक balanced study session बनाओ", "break के साथ focus plan दो")
            "Creative Studio" -> listOf("एक original short-video idea दो", "professional caption बनाओ", "project के नाम सुझाओ")
            else -> listOf("आज का छोटा plan बनाओ", "इसे आसान भाषा में समझाओ", "तीन उपयोगी सुझाव दो")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            suggestions.forEach { suggestion ->
                Button(onClick = { question = suggestion }, modifier = Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 6.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF24314D))) {
                    Text(suggestion, fontSize = 9.sp, maxLines = 3)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        SettingRow("AUTO SPEAK AI REPLIES", "AI का जवाब अपने आप आवाज़ में सुनें", autoSpeak, {
            autoSpeak = it
            prefs.edit().putBoolean("auto_speak", it).apply()
        })
        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
            Column(Modifier.padding(14.dp)) {
                Text("CLOUD AI", color = Cyan, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(answer, color = Color.White, fontSize = 14.sp)
                conversation.takeLast(6).forEach { pair ->
                    Spacer(Modifier.height(10.dp))
                    Text("आप: " + pair.first, color = Gold, fontSize = 12.sp)
                    Text("RS AI: " + pair.second, color = Color.White, fontSize = 13.sp)
                }
                if (loading) {
                    Spacer(Modifier.height(8.dp))
                    Text("RS AI जवाब तैयार कर रहा है…", color = Cyan, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(value = endpoint, onValueChange = { endpoint = it }, label = { Text("Cloudflare Worker URL") }, placeholder = { Text("https://your-worker.workers.dev") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Button(
            onClick = {
                val clean = endpoint.trim().trimEnd('/')
                if (clean.startsWith("https://") && clean.endsWith(".workers.dev")) {
                    onCheckAi(clean) { answer = it }
                } else answer = "पहले सही HTTPS Worker URL सेव करें।"
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF167A70))
        ) { Text("TEST AI SERVER CONNECTION") }
        Button(
            onClick = {
                val clean = endpoint.trim().trimEnd('/')
                if (clean.startsWith("https://") && clean.endsWith(".workers.dev")) {
                    endpoint = clean
                    prefs.edit().putString("worker_url", clean).apply()
                    answer = "Worker URL सेव हो गया। अब अपना सवाल लिखें या बोलें।"
                } else answer = "कृपया सही HTTPS Cloudflare Worker URL डालें।"
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF37547D))
        ) { Text("SAVE AI SERVER URL") }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = question, onValueChange = { question = it.take(2000) }, label = { Text("$mode में सवाल या text लिखें") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLanguage)
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "RS AI से अपना सवाल बोलें")
                    }
                    try { voiceQuestionLauncher.launch(intent) }
                    catch (_: Exception) { answer = "इस फ़ोन में Voice Recognition सेवा उपलब्ध नहीं है।" }
                },
                enabled = !loading,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF37547D))
            ) { Icon(Icons.Default.Mic, contentDescription = null); Text("  बोलकर पूछें", fontSize = 12.sp) }
            Button(onClick = { submitQuestion(question) }, enabled = question.isNotBlank() && !loading, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2766C8))) {
                Text(if (loading) "PLEASE WAIT…" else "ASK AI", fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                val transcript = buildString {
                    appendLine("RS AI CHAT EXPORT")
                    appendLine("Mode: $mode")
                    appendLine()
                    conversation.forEach { (userText, aiText) ->
                        appendLine("आप: $userText")
                        appendLine("RS AI: $aiText")
                        appendLine()
                    }
                }
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "RS AI Chat - $mode")
                    putExtra(Intent.EXTRA_TEXT, transcript)
                }
                try { context.startActivity(Intent.createChooser(shareIntent, "Chat export करें")) }
                catch (_: Exception) { answer = "Chat export अभी उपलब्ध नहीं है।" }
            },
            enabled = conversation.isNotEmpty() && !loading,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF167A70))
        ) { Text("EXPORT CHAT • TXT / SHARE") }
        Button(
            onClick = {
                if (!loading) {
                    conversation.clear()
                    prefs.edit().remove("chat_history").apply()
                    answer = "AI chat memory साफ कर दी गई।"
                    question = ""
                }
            },
            enabled = !loading,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B2940))
        ) { Text("CLEAR AI CHAT MEMORY") }
        Spacer(Modifier.height(10.dp))
        Text("आपका सवाल Cloudflare AI सेवा तक भेजा जाएगा। Password, OTP या निजी जानकारी न भेजें।", color = Muted, fontSize = 10.sp)
    }
}

@Composable
private fun HistoryPage(history: List<String>, onClear: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text("VOICE HISTORY", color = Gold, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Text("इस session में पहचाने गए वाक्य", color = Muted, fontSize = 12.sp)
        if (history.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Button(onClick = onClear, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B2940))) {
                Text("CLEAR VOICE HISTORY")
            }
        }
        Spacer(Modifier.height(14.dp))
        if (history.isEmpty()) {
            InfoCard("अभी कोई history नहीं", "आपकी voice requests यहाँ दिखाई देंगी।")
        } else {
            history.take(20).forEachIndexed { index, item ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Panel)
                ) {
                    Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${index + 1}.", color = Gold, fontWeight = FontWeight.Bold)
                        Text("  $item", color = Color.White, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoCard(title: String, description: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Column(Modifier.padding(15.dp)) {
            Text(title, color = Gold, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(5.dp))
            Text(description, color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun NavItem(label: String, selected: Boolean, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) Color(0xFF254F91) else Color(0xFF17213A)
        ),
        shape = RoundedCornerShape(14.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 7.dp, vertical = 8.dp)
    ) {
        icon()
        Text(" $label", fontSize = 10.sp, maxLines = 1)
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
