package com.hrd.jarvisai

import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

private val Night = Color(0xFF07111F)
private val Panel = Color(0xFF10243A)
private val Cyan = Color(0xFF36D9F5)

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        setContent { JarvisScreen(::speak) }
    }
    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) tts?.language = Locale("hi", "IN")
    }
    private fun speak(text: String) { tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply") }
    override fun onDestroy() { tts?.stop(); tts?.shutdown(); super.onDestroy() }
}

private data class ChatLine(val text: String, val fromUser: Boolean)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JarvisScreen(speak: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember {
        val master = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(
            context, "jarvis_secure",
            master,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }
    var apiKey by remember { mutableStateOf(prefs.getString("api_key", "") ?: "") }
    var model by remember { mutableStateOf(prefs.getString("model", "openai/gpt-4o-mini") ?: "openai/gpt-4o-mini") }
    var endpoint by remember { mutableStateOf(prefs.getString("endpoint", "https://openrouter.ai/api/v1/chat/completions") ?: "") }
    var showSettings by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val messages = remember { mutableStateListOf(ChatLine("नमस्ते! मैं JARVIS हूँ। मुझसे हिंदी या English में बात करें। API जोड़ने के लिए ⚙ दबाएँ।", false)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) input = spoken
    }

    fun sendMessage() {
        val prompt = input.trim()
        if (prompt.isEmpty() || busy) return
        messages.add(ChatLine(prompt, true))
        input = ""
        busy = true
        scope.launch {
            val answer = withContext(Dispatchers.IO) {
                if (apiKey.isBlank()) {
                    "अभी AI API कनेक्ट नहीं है। ⚙ Settings में अपना API endpoint, model और key जोड़ें। बिना API के मैं अभी सीमित demo mode में हूँ।"
                } else {
                    try {
                        val history = JSONArray()
                        history.put(JSONObject().put("role", "system").put("content", "You are JARVIS, a helpful Android voice assistant. Reply in the user's language, preferably Hindi. Be concise and clear."))
                        messages.takeLast(12).forEach { line ->
                            history.put(JSONObject().put("role", if (line.fromUser) "user" else "assistant").put("content", line.text))
                        }
                        val body = JSONObject().put("model", model).put("messages", history).toString()
                        val request = Request.Builder().url(endpoint)
                            .addHeader("Authorization", "Bearer $apiKey")
                            .addHeader("Content-Type", "application/json")
                            .post(body.toRequestBody("application/json".toMediaType())).build()
                        OkHttpClient.Builder().callTimeout(60, TimeUnit.SECONDS).build().newCall(request).execute().use { response ->
                            val raw = response.body?.string().orEmpty()
                            if (!response.isSuccessful) "API error (${response.code}): ${raw.take(300)}"
                            else JSONObject(raw).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
                        }
                    } catch (e: Exception) {
                        "कनेक्शन में समस्या: ${e.message ?: "Unknown error"}"
                    }
                }
            }
            messages.add(ChatLine(answer, false))
            busy = false
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Cyan, background = Night, surface = Panel,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(containerColor = Night, topBar = {
            TopAppBar(
                title = { Column { Text("J.A.R.V.I.S", color = Cyan, fontWeight = FontWeight.Bold, letterSpacing = 3.sp); Text("PERSONAL AI ASSISTANT", color = Color.LightGray, fontSize = 10.sp, letterSpacing = 2.sp) } },
                actions = { TextButton(onClick = { showSettings = true }) { Text("⚙", color = Cyan, fontSize = 23.sp) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Night)
            )
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 14.dp)) {
                Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("◉", color = Cyan, fontSize = 56.sp)
                        Text(if (busy) "PROCESSING..." else "SYSTEM ONLINE", color = Cyan, fontSize = 11.sp, letterSpacing = 3.sp)
                    }
                }
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), reverseLayout = false, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(messages) { line ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (line.fromUser) Arrangement.End else Arrangement.Start) {
                            Surface(color = if (line.fromUser) Color(0xFF123B54) else Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.widthIn(max = 310.dp)) {
                                Text(line.text, Modifier.padding(13.dp), color = Color.White, fontSize = 15.sp)
                            }
                        }
                    }
                    if (busy) item { Text("JARVIS सोच रहा है…", color = Cyan, fontSize = 13.sp) }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f),
                        placeholder = { Text("JARVIS से पूछें…") }, maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Cyan, unfocusedBorderColor = Color(0xFF36516A), focusedTextColor = Color.White, unfocusedTextColor = Color.White)
                    )
                    Spacer(Modifier.width(6.dp))
                    IconButton(onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "JARVIS से बोलें")
                        }
                        runCatching { launcher.launch(intent) }
                    }) { Text("🎙", fontSize = 22.sp) }
                    Button(onClick = { sendMessage() }, enabled = !busy && input.isNotBlank()) { Text("➤") }
                }
            }
        }
        if (showSettings) {
            AlertDialog(
                onDismissRequest = { showSettings = false },
                title = { Text("AI कनेक्शन सेटिंग्स") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("OpenAI-compatible API details भरें। Free model/provider की उपलब्धता बदल सकती है।", fontSize = 12.sp)
                        OutlinedTextField(endpoint, { endpoint = it }, label = { Text("API Endpoint") }, singleLine = true)
                        OutlinedTextField(model, { model = it }, label = { Text("Model ID") }, singleLine = true)
                        OutlinedTextField(apiKey, { apiKey = it }, label = { Text("API Key") }, singleLine = true)
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        prefs.edit().putString("endpoint", endpoint.trim()).putString("model", model.trim()).putString("api_key", apiKey.trim()).apply()
                        showSettings = false
                    }) { Text("SAVE") }
                },
                dismissButton = { TextButton(onClick = { showSettings = false }) { Text("CANCEL") } }
            )
        }
    }
}
