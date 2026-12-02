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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.sahbiai.app.ui.theme.SahbiAITheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


@androidx.compose.runtime.Composable
private fun AssilianoAvatar(listening: Boolean, thinking: Boolean) {
    val ring = when {
        listening -> Color(0xFF34D399)
        thinking -> Color(0xFFA78BFA)
        else -> Color(0xFF67E8F9)
    }
    Box(Modifier.size(174.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(166.dp)
            .background(Brush.radialGradient(listOf(ring.copy(alpha = 0.28f), Color(0xFF172554), Color(0x0007111F))), CircleShape)
            .border(2.dp, ring.copy(alpha = 0.72f), CircleShape))
        Box(Modifier.size(132.dp)
            .background(Brush.linearGradient(listOf(Color(0xFF172554), Color(0xFF312E81), Color(0xFF164E63))), RoundedCornerShape(64.dp))
            .border(2.dp, Color(0xFFBAE6FD).copy(alpha = 0.75f), RoundedCornerShape(64.dp)))
        // Stylized luminous female digital face, drawn natively with Compose.
        Box(Modifier.size(width = 92.dp, height = 116.dp).offset(y = 5.dp)
            .background(Brush.verticalGradient(listOf(Color(0xFF172554), Color(0xFF0F172A), Color(0xFF312E81))),
                RoundedCornerShape(topStart = 48.dp, topEnd = 48.dp, bottomStart = 36.dp, bottomEnd = 36.dp)))
        Box(Modifier.size(width = 68.dp, height = 86.dp).offset(y = 5.dp)
            .background(Brush.linearGradient(listOf(Color(0xFFFFE0D2), Color(0xFFE9B9C2), Color(0xFFB9C8F5))),
                RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp, bottomStart = 30.dp, bottomEnd = 30.dp))
            .border(1.dp, Color(0xFFFFF1F2).copy(alpha = 0.8f), RoundedCornerShape(34.dp)))
        Row(Modifier.offset(y = 1.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp, 4.dp).background(Color(0xFF26345F), RoundedCornerShape(50)))
            Box(Modifier.size(7.dp, 4.dp).background(Color(0xFF26345F), RoundedCornerShape(50)))
        }
        Box(Modifier.size(12.dp, 3.dp).offset(y = 28.dp).background(Color(0xFFB45375), RoundedCornerShape(50)))
        Row(Modifier.offset(y = 48.dp), horizontalArrangement = Arrangement.spacedBy(62.dp)) {
            Box(Modifier.size(8.dp).background(Color(0xFF67E8F9), CircleShape))
            Box(Modifier.size(8.dp).background(Color(0xFFA78BFA), CircleShape))
        }
    }
}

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
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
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
                override fun onError(error: Int) {
                    listening = false
                    statusText = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "الميكروفون ما خدمش. تثبّت من إذن الصوت."
                        SpeechRecognizer.ERROR_CLIENT -> "توقّف التسجيل. عاود اضغط على الميكرو."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "يلزم تسمح للتطبيق باستعمال الميكروفون."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "الإنترنت أو خدمة التعرّف على الكلام فيها مشكل."
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "ما فهمتش الكلام. قرّب للتلفون وعاود."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "خدمة الصوت مشغولة. استنّى لحظة وعاود."
                        SpeechRecognizer.ERROR_SERVER -> "خدمة التعرّف على الصوت ما جاوبتش."
                        else -> "صار خطأ في التعرّف على الصوت ($error). جرّب من جديد."
                    }
                }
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
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF07111F)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .imePadding()
                            .padding(horizontal = 18.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "SAHBI AI",
                            fontSize = 13.sp,
                            letterSpacing = 3.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF7DD3FC)
                        )
                        Spacer(Modifier.height(12.dp))
                        AssilianoAvatar(listening = listening, thinking = sending)
                        Spacer(Modifier.height(14.dp))
                        Text("Assiliano", fontSize = 29.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("صاحبك الذكي • يحكي تونسي ويفهمك", fontSize = 15.sp, color = Color(0xFFB8C7DA))
                        Spacer(Modifier.height(12.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier
                                .background(Color(0xFF102B35), RoundedCornerShape(50))
                                .padding(horizontal = 13.dp, vertical = 7.dp)
                        ) {
                            Box(Modifier.size(7.dp).background(Color(0xFF34D399), CircleShape))
                            Text(statusText, color = Color(0xFFA7F3D0), fontSize = 12.sp)
                        }

                        Spacer(Modifier.height(20.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF111F32))
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text("نحكيوا؟", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(10.dp))
                                if (chatHistory.isEmpty()) {
                                    Text(
                                        "عسلامة بيك! أنا Assiliano، صاحبك. احكيلي على راحتك، نسمعك ونعاونك.",
                                        color = Color(0xFFE2E8F0),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Color(0xFF1D3550), RoundedCornerShape(18.dp))
                                            .padding(14.dp)
                                    )
                                } else {
                                    chatHistory.forEach { entry ->
                                        Column(Modifier.fillMaxWidth()) {
                                            Text("إنت", color = Color(0xFF7DD3FC), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            Text(
                                                entry.user,
                                                color = Color.White,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(Color(0xFF18324B), RoundedCornerShape(16.dp))
                                                    .padding(12.dp)
                                            )
                                            Spacer(Modifier.height(8.dp))
                                            Text("Assiliano", color = Color(0xFFC4B5FD), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            Text(
                                                entry.assistant,
                                                color = Color(0xFFF1F5F9),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(Color(0xFF24223F), RoundedCornerShape(16.dp))
                                                    .padding(12.dp)
                                            )
                                        }
                                        Spacer(Modifier.height(14.dp))
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        OutlinedTextField(
                            value = draftText,
                            onValueChange = { draftText = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("اكتبلي شنوة في بالك", color = Color(0xFFB8C7DA)) },
                            maxLines = 4,
                            shape = RoundedCornerShape(18.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Send),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color(0xFFE2E8F0),
                                cursorColor = Color(0xFF67E8F9),
                                focusedBorderColor = Color(0xFF67E8F9),
                                unfocusedBorderColor = Color(0xFF52647C),
                                focusedContainerColor = Color(0xFF14243A),
                                unfocusedContainerColor = Color(0xFF14243A),
                                focusedLabelColor = Color(0xFF67E8F9),
                                unfocusedLabelColor = Color(0xFFB8C7DA)
                            )
                        )
                        Spacer(Modifier.height(9.dp))
                        Button(
                            onClick = { sendTextMessage() },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            enabled = draftText.isNotBlank() && !sending,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(if (sending) "نخمّم في إجابتك..." else "ابعث لصاحبك")
                        }
                        Spacer(Modifier.height(9.dp))
                        Button(
                            onClick = {
                                if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
                                    startListening()
                                else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            modifier = Modifier.fillMaxWidth().height(54.dp),
                            enabled = !listening && !sending,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(if (listening) "نسمع فيك..." else "🎙 احكي مع Assiliano")
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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

                        Spacer(Modifier.height(18.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF111F32))
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Text("إعداد ربط Gemini", color = Color.White, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = apiKeyDraft,
                                    onValueChange = { apiKeyDraft = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("مفتاح Gemini المجاني") },
                                    placeholder = { Text("الصق المفتاح هنا") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color(0xFFE2E8F0),
                                        cursorColor = Color(0xFF67E8F9),
                                        focusedBorderColor = Color(0xFF67E8F9),
                                        unfocusedBorderColor = Color(0xFF52647C),
                                        focusedContainerColor = Color(0xFF14243A),
                                        unfocusedContainerColor = Color(0xFF14243A),
                                        focusedLabelColor = Color(0xFF67E8F9),
                                        unfocusedLabelColor = Color(0xFFB8C7DA),
                                        focusedPlaceholderColor = Color(0xFF94A3B8),
                                        unfocusedPlaceholderColor = Color(0xFF94A3B8)
                                    )
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { saveApiKey() }, enabled = apiKeyDraft.isNotBlank()) { Text("حفظ المفتاح") }
                                    OutlinedButton(onClick = {
                                        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/app/apikey"))) }
                                        catch (_: Exception) { statusText = "ما نجمتش نفتح صفحة Google." }
                                    }) { Text("مفتاح مجاني") }
                                }
                                Text(
                                    "المفتاح يتحفظ في الهاتف وما يلزمكش تبعثهولي.",
                                    color = Color(0xFF94A3B8),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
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
            // "ar-TN" is not supported by every Huawei speech provider.
            // Use standard Arabic so the installed recognizer can choose its closest dialect.
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar")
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
