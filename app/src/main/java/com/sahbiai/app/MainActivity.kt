package com.sahbiai.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.sahbiai.app.ui.theme.SahbiAITheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class ChatMessage(val user: String, val assistant: String)

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var speaking by mutableStateOf(false)

    private var heardText by mutableStateOf("اضغط على الميكرو واحكي معايا.")
    private var answerText by mutableStateOf("عسلامة! أنا صاحبي، مساعدك الذكي بالتونسي.")
    private var listening by mutableStateOf(false)
    private var sending by mutableStateOf(false)
    private var statusText by mutableStateOf("موجود")
    private var draftText by mutableStateOf("")
    private var apiKeyDraft by mutableStateOf("")
    private var openAiApiKeyDraft by mutableStateOf("")
    private var selectedProvider by mutableStateOf("openai")
    private val chatHistory = mutableStateListOf<ChatMessage>()
    private val memory by lazy { getSharedPreferences("sahbi_local_memory", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        heardText = memory.getString("last_user_message", "اضغط على الميكرو واحكي معايا.") ?: "اضغط على الميكرو واحكي معايا."
        answerText = memory.getString("last_assistant_reply", "عسلامة! أنا صاحبي، مساعدك الذكي بالتونسي.") ?: "عسلامة! أنا صاحبي."
        apiKeyDraft = memory.getString("gemini_api_key", "") ?: ""
        openAiApiKeyDraft = memory.getString("openai_api_key", "") ?: ""
        selectedProvider = memory.getString("ai_provider", "openai") ?: "openai"
        loadChatHistory()
        textToSpeech = TextToSpeech(this, this)

        if (SpeechRecognizer.isRecognitionAvailable(this)) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { listening = true; statusText = "نسمع فيك..." }
                override fun onBeginningOfSpeech() { statusText = "تفضّل، كمّل كلامك" }
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { listening = false; statusText = "نحلّل في كلامك..." }
                override fun onError(error: Int) { listening = false; statusText = "ما سمعتكش مليح. عاود جرّب." }
                override fun onResults(results: Bundle?) {
                    listening = false
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    if (spoken.isNotBlank()) {
                        heardText = spoken
                        askAssistant(spoken)
                    } else statusText = "ما وصلنيش كلام واضح. عاود جرّب."
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        } else statusText = "التعرّف على الصوت غير متوفر في الهاتف"

        setContent {
            SahbiAITheme {
                val showSettings = androidx.compose.runtime.remember { mutableStateOf(false) }
                val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                    if (granted) startListening() else statusText = "لازم تسمح باستعمال الميكروفون."
                }
                Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF090D1B)) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color(0xFF151B35), Color(0xFF090D1B), Color(0xFF070A13))))
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("SAHBI AI", color = Color(0xFF9D8BFF), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text("Assiliano", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = { showSettings.value = !showSettings.value }) {
                                Text(if (showSettings.value) "إخفاء الإعدادات" else "الإعدادات", color = Color.White)
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        Text("صاحبك الذكي، ديما قريب", color = Color(0xFFB8C0D8), fontSize = 14.sp)
                        Spacer(Modifier.height(4.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.92f),
                            contentAlignment = Alignment.Center
                        ) {
                            Assiliano3DStage(
                                isSpeaking = speaking,
                                onAvatarTap = {
                                    if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                        startListening()
                                    } else {
                                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                onAvatarReady = { statusText = "Assiliano 3D جاهزة" },
                                onAvatarError = { statusText = "مشكلة في 3D: $it" },
                                modifier = Modifier.fillMaxSize()
                            )
                            Text(
                                when {
                                    listening -> "نسمع فيك..."
                                    speaking -> "نحكيلك..."
                                    sending -> "نخمّم في إجابتك..."
                                    else -> "المس Assiliano واحكي معاها"
                                },
                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp),
                                color = Color(0xFFC5CBE0),
                                fontSize = 13.sp
                            )
                        }

                        Card(
                            modifier = Modifier.fillMaxWidth().weight(0.78f),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xCC171E34))
                        ) {
                            Column(Modifier.fillMaxSize().padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .height(8.dp)
                                            .fillMaxWidth(0.035f)
                                            .background(if (listening) Color(0xFF42D9C8) else Color(0xFF9B86FF), RoundedCornerShape(8.dp))
                                    )
                                    Spacer(Modifier.height(1.dp))
                                    Text(statusText, color = Color(0xFFD6D9E8), fontSize = 13.sp)
                                }
                                Spacer(Modifier.height(8.dp))
                                if (chatHistory.isEmpty()) {
                                    Spacer(Modifier.height(12.dp))
                                    Text("عسلامة! أنا Assiliano. المس الشخصية وابدأ أحكي معايا.", color = Color.White, fontSize = 16.sp)
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(chatHistory) { entry ->
                                            Column {
                                                Text("إنت", color = Color(0xFF9D8BFF), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                Text(entry.user, color = Color.White)
                                                Spacer(Modifier.height(5.dp))
                                                Text("Assiliano", color = Color(0xFF55D8CE), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                Text(entry.assistant, color = Color(0xFFE3E6F2))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (showSettings.value) {
                            Spacer(Modifier.height(10.dp))
                            Text("اختار العقل اللي تحب Assiliano تستعملو", color = Color.White, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { selectedProvider = "gemini"; memory.edit().putString("ai_provider", "gemini").apply(); statusText = "اخترت Gemini" }) { Text(if (selectedProvider == "gemini") "✓ Gemini" else "Gemini") }
                                OutlinedButton(onClick = { selectedProvider = "openai"; memory.edit().putString("ai_provider", "openai").apply(); statusText = "اخترت ChatGPT" }) { Text(if (selectedProvider == "openai") "✓ ChatGPT" else "ChatGPT") }
                            }
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = apiKeyDraft,
                                onValueChange = { apiKeyDraft = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("مفتاح Gemini المجاني") },
                                placeholder = { Text("الصق المفتاح هنا") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { saveApiKey() }, enabled = apiKeyDraft.isNotBlank()) { Text("حفظ المفتاح") }
                                OutlinedButton(onClick = {
                                    try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/app/apikey"))) }
                                    catch (_: Exception) { statusText = "ما نجمتش نفتح صفحة Google." }
                                }) { Text("الحصول على مفتاح") }
                            }
                            OutlinedTextField(
                                value = openAiApiKeyDraft,
                                onValueChange = { openAiApiKeyDraft = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("مفتاح OpenAI API متاع ChatGPT") },
                                placeholder = { Text("sk-...") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { saveOpenAiApiKey() }, enabled = openAiApiKeyDraft.isNotBlank()) { Text("حفظ مفتاح OpenAI") }
                                OutlinedButton(onClick = {
                                    try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://platform.openai.com/api-keys"))) }
                                    catch (_: Exception) { statusText = "ما نجمتش نفتح صفحة OpenAI." }
                                }) { Text("إنشاء مفتاح") }
                            }
                            Text("اختار Gemini أو ChatGPT. كل واحد يستعمل مفتاحه الخاص. المفاتيح محفوظة محلياً في بيانات التطبيق؛ لا تشاركها مع أي شخص.", color = Color(0xFFAEB7D0), fontSize = 11.sp)
                        }

                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = draftText,
                            onValueChange = { draftText = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("اكتبلي إذا تحب، أو احكي مع الشخصية") },
                            maxLines = 2,
                            shape = RoundedCornerShape(18.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { sendTextMessage() },
                                modifier = Modifier.weight(1f).height(50.dp),
                                enabled = draftText.isNotBlank() && !sending,
                                shape = RoundedCornerShape(16.dp)
                            ) { Text(if (sending) "نخمّم..." else "إرسال") }
                            OutlinedButton(
                                onClick = {
                                    heardText = "اضغط على الشخصية واحكي معايا."
                                    answerText = "عسلامة! أنا صاحبي."
                                    draftText = ""
                                    chatHistory.clear()
                                    memory.edit().remove("last_user_message").remove("last_assistant_reply").remove("chat_history").apply()
                                    statusText = "تمسحت المحادثة"
                                },
                                shape = RoundedCornerShape(16.dp)
                            ) { Text("مسح") }
                        }
                    }
                }
            }
        }
    }

    private fun saveApiKey() {
        val key = apiKeyDraft.trim()
        if (key.isBlank()) {
            statusText = "اكتب مفتاح Gemini قبل الحفظ."
            return
        }
        memory.edit().putString("gemini_api_key", key).apply()
        apiKeyDraft = key
        statusText = "تحفظ المفتاح. صاحبي حاضر!"
    }

    private fun loadChatHistory() {
        chatHistory.clear()
        val saved = memory.getString("chat_history", null)
        if (!saved.isNullOrBlank()) {
            try {
                val array = org.json.JSONArray(saved)
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    chatHistory.add(ChatMessage(item.optString("user"), item.optString("assistant")))
                }
            } catch (_: Exception) { chatHistory.clear() }
        }
        if (chatHistory.isEmpty() && heardText != "اضغط على الميكرو واحكي معايا.") {
            chatHistory.add(ChatMessage(heardText, answerText))
        }
    }

    private fun saveExchange(user: String, assistant: String) {
        chatHistory.add(ChatMessage(user, assistant))
        while (chatHistory.size > 40) chatHistory.removeAt(0)
        val array = org.json.JSONArray()
        chatHistory.forEach { entry ->
            array.put(org.json.JSONObject().put("user", entry.user).put("assistant", entry.assistant))
        }
        memory.edit()
            .putString("last_user_message", user)
            .putString("last_assistant_reply", assistant)
            .putString("chat_history", array.toString())
            .apply()
    }

    private fun sendTextMessage() {
        val message = draftText.trim()
        if (message.isEmpty() || sending) return
        draftText = ""
        heardText = message
        askAssistant(message)
    }

    private fun saveOpenAiApiKey() {
        val key = openAiApiKeyDraft.trim()
        if (key.isBlank()) {
            statusText = "اكتب مفتاح OpenAI قبل الحفظ."
            return
        }
        memory.edit().putString("openai_api_key", key).putString("ai_provider", "openai").apply()
        openAiApiKeyDraft = key
        selectedProvider = "openai"
        statusText = "تحفظ مفتاح OpenAI واخترنا ChatGPT."
    }

    private fun askAssistant(message: String) {
        val provider = memory.getString("ai_provider", selectedProvider).orEmpty().ifBlank { "openai" }
        val openAiKey = memory.getString("openai_api_key", "").orEmpty()
        val geminiKey = memory.getString("gemini_api_key", "").orEmpty()

        if (provider == "openai" && openAiKey.isBlank() && geminiKey.isBlank()) {
            answerText = "باش تستعمل ChatGPT، حطّ مفتاح OpenAI API في الإعدادات. وتنجم تزيد مفتاح Gemini كاحتياطي."
            statusText = "يلزم مفتاح OpenAI API"
            return
        }
        if (provider == "gemini" && geminiKey.isBlank()) {
            answerText = "حطّ مفتاح Gemini في الإعدادات، أو اختار ChatGPT إذا مفتاح OpenAI موجود."
            statusText = "يلزم مفتاح Gemini"
            return
        }
        if (sending) return
        sending = true
        statusText = if (provider == "openai") "ChatGPT يفكّر..." else "Gemini يفكّر..."
        val previous = chatHistory.map { it.user to it.assistant }
        Thread {
            try {
                val reply: String
                var usedFallback = false
                if (provider == "openai") {
                    reply = try {
                        if (openAiKey.isBlank()) throw IllegalStateException("مفتاح OpenAI موش موجود.")
                        OpenAIClient.generate(openAiKey, previous, message)
                    } catch (openAiError: Exception) {
                        if (geminiKey.isBlank()) throw openAiError
                        usedFallback = true
                        GeminiClient.generate(geminiKey, previous, message)
                    }
                } else {
                    reply = GeminiClient.generate(geminiKey, previous, message)
                }
                runOnUiThread {
                    answerText = reply
                    saveExchange(message, reply)
                    sending = false
                    statusText = if (usedFallback) "ChatGPT موش متاح؛ Gemini خدم كاحتياطي" else "موجود معاك"
                    speak(reply)
                }
            } catch (error: Exception) {
                runOnUiThread {
                    answerText = error.message ?: "صار مشكل في الاتصال. عاود جرّب."
                    sending = false
                    statusText = if (provider == "openai") "ChatGPT وGemini موش متاحين" else "ما نجّمش نتصل بـ Gemini"
                }
            }
        }.start()
    }

    private fun startListening() {
        val recognizer = speechRecognizer ?: run { statusText = "خدمة التعرّف على الصوت غير متاحة."; return }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-TN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-TN")
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        try { recognizer.startListening(intent) }
        catch (_: Exception) { listening = false; statusText = "تعذّر تشغيل الميكروفون." }
    }

    private fun speak(message: String) {
        if (ttsReady) textToSpeech?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "sahbi_reply")
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            ttsReady = false
            statusText = "خدمة الصوت ما خدمتش. تثبّت من إعدادات تحويل النص إلى كلام."
            return
        }

        textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) { runOnUiThread { speaking = true } }
            override fun onDone(utteranceId: String?) { runOnUiThread { speaking = false } }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { runOnUiThread { speaking = false } }
        })
        val voices = textToSpeech?.voices.orEmpty()
        val arabicVoices = voices.filter { it.locale.language.equals("ar", true) }
        val femaleMarkers = listOf("female", "woman", "fem", "feminine")
        val tunisianFemale = arabicVoices.firstOrNull {
            it.locale.toLanguageTag().equals("ar-TN", true) &&
                femaleMarkers.any { marker -> it.name.contains(marker, ignoreCase = true) }
        }
        val arabicFemale = arabicVoices.firstOrNull {
            femaleMarkers.any { marker -> it.name.contains(marker, ignoreCase = true) }
        }
        val tunisianVoice = arabicVoices.firstOrNull { it.locale.toLanguageTag().equals("ar-TN", true) }
        val selectedVoice = tunisianFemale ?: arabicFemale ?: tunisianVoice ?: arabicVoices.firstOrNull()

        if (selectedVoice != null) {
            textToSpeech?.voice = selectedVoice
            textToSpeech?.setLanguage(selectedVoice.locale)
            statusText = if (femaleMarkers.any { selectedVoice.name.contains(it, ignoreCase = true) }) {
                "الصوت العربي النسائي جاهز"
            } else {
                "الصوت العربي متوفر. اختيار الصوت النسائي يتوقف على الأصوات المثبتة في الهاتف."
            }
        } else {
            textToSpeech?.language = Locale("ar")
            statusText = "ما لقيتش صوت عربي مثبت. ثبّت صوت عربي من إعدادات الهاتف."
        }
        textToSpeech?.setSpeechRate(0.94f)
        textToSpeech?.setPitch(1.04f)
        ttsReady = true
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        super.onDestroy()
    }
}
