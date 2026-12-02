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
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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

    private var heardText by mutableStateOf("اضغط على الميكرو واحكي معايا.")
    private var answerText by mutableStateOf("عسلامة! أنا صاحبي، مساعدك الذكي بالتونسي.")
    private var listening by mutableStateOf(false)
    private var sending by mutableStateOf(false)
    private var statusText by mutableStateOf("موجود")
    private var draftText by mutableStateOf("")
    private var apiKeyDraft by mutableStateOf("")
    private val chatHistory = mutableStateListOf<ChatMessage>()
    private val memory by lazy { getSharedPreferences("sahbi_local_memory", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        heardText = memory.getString("last_user_message", "اضغط على الميكرو واحكي معايا.") ?: "اضغط على الميكرو واحكي معايا."
        answerText = memory.getString("last_assistant_reply", "عسلامة! أنا صاحبي، مساعدك الذكي بالتونسي.") ?: "عسلامة! أنا صاحبي."
        apiKeyDraft = memory.getString("gemini_api_key", "") ?: ""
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
                        askGemini(spoken)
                    } else statusText = "ما وصلنيش كلام واضح. عاود جرّب."
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        } else statusText = "التعرّف على الصوت غير متوفر في الهاتف"

        setContent {
            SahbiAITheme {
                val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                    if (granted) startListening() else statusText = "لازم تسمح باستعمال الميكروفون."
                }
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(20.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Sahbi AI", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text("Assiliano • صاحبي", fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                        Text("مساعدك الذكي باللهجة التونسية")
                        Spacer(Modifier.height(12.dp))

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(8.dp)) {
                                Text(
                                    "Assiliano • الشخصية ثلاثية الأبعاد",
                                    modifier = Modifier.align(Alignment.CenterHorizontally),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Assiliano3DStage(
                                    modifier = Modifier.fillMaxWidth().height(250.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))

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
                            }) { Text("مفتاح مجاني") }
                        }
                        Text("المفتاح يتحفظ في الهاتف وما يلزمكش تبعثهولي.", style = MaterialTheme.typography.bodySmall)

                        Spacer(Modifier.height(12.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Text(statusText, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(8.dp))
                                LazyColumn(
                                    modifier = Modifier.fillMaxWidth().height(230.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(chatHistory) { entry ->
                                        Column {
                                            Text("إنت قلت:", fontWeight = FontWeight.Bold)
                                            Text(entry.user)
                                            Spacer(Modifier.height(4.dp))
                                            Text("صاحبي يجاوبك:", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                            Text(entry.assistant)
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = draftText,
                            onValueChange = { draftText = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("اكتبلي شنوة تحب تقول...") },
                            maxLines = 3
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { sendTextMessage() },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = draftText.isNotBlank() && !sending
                        ) { Text(if (sending) "نخمّم..." else "ابعث رسالة") }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
                                    startListening()
                                else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            enabled = !listening && !sending
                        ) { Text(if (listening) "نسمع فيك..." else "🎙 احكي مع صاحبي") }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { speak(answerText) }) { Text("🔊 عاود الجواب") }
                            OutlinedButton(onClick = {
                                heardText = "اضغط على الميكرو واحكي معايا."
                                answerText = "عسلامة! أنا صاحبي."
                                draftText = ""
                                chatHistory.clear()
                                memory.edit().remove("last_user_message").remove("last_assistant_reply").remove("chat_history").apply()
                                statusText = "تمسحت المحادثة"
                            }) { Text("مسح المحادثة") }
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
        askGemini(message)
    }

    private fun askGemini(message: String) {
        val apiKey = memory.getString("gemini_api_key", "").orEmpty()
        if (apiKey.isBlank()) {
            answerText = "باش نربطك بـ Gemini، حطّ مفتاحك المجاني في الخانة اللي فوق."
            statusText = "يلزم مفتاح Gemini مجاني"
            return
        }
        if (sending) return
        sending = true
        statusText = "صاحبي يفكّر..."
        val previous = chatHistory.map { it.user to it.assistant }
        Thread {
            try {
                val reply = GeminiClient.generate(apiKey, previous, message)
                runOnUiThread {
                    answerText = reply
                    saveExchange(message, reply)
                    sending = false
                    statusText = "موجود معاك"
                    speak(reply)
                }
            } catch (error: Exception) {
                runOnUiThread {
                    answerText = error.message ?: "صار مشكل في الاتصال. عاود جرّب."
                    sending = false
                    statusText = "ما نجّمش نتصل بـ Gemini"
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
