package com.sahbiai.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.sahbiai.app.ui.theme.SahbiAITheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

private data class ChatMessage(val user: String, val assistant: String)

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false

    private var heardText by mutableStateOf("اضغط على الميكرو و احكي معايا.")
    private var answerText by mutableStateOf("أنا Assiliano، صاحبتك الذكية. نبدأو بالأوامر الأساسية من غير إنترنت.")
    private var listening by mutableStateOf(false)
    private var statusText by mutableStateOf("جاهزة")
    private var draftText by mutableStateOf("")
    private val chatHistory = mutableStateListOf<ChatMessage>()
    private val memory by lazy { getSharedPreferences("sahbi_local_memory", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        heardText = memory.getString("last_user_message", "اضغط على الميكرو و احكي معايا.") ?: "اضغط على الميكرو و احكي معايا."
        answerText = memory.getString("last_assistant_reply", "أنا Assiliano، صاحبتك الذكية. نبدأو بالأوامر الأساسية من غير إنترنت.") ?: "أنا Assiliano، صاحبتك الذكية."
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
                    heardText = spoken
                    answerText = offlineReply(spoken)
                    saveExchange(heardText, answerText)
                    statusText = "جاهزة"
                    speak(answerText)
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
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Sahbi AI", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(8.dp))
                        Text("Assiliano", fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                        Text("صاحبتك الذكية باللهجة التونسية")
                        Spacer(Modifier.height(20.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(Modifier.padding(18.dp)) {
                                Text(statusText, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(10.dp))
                                LazyColumn(
                                    modifier = Modifier.fillMaxWidth().height(260.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    items(chatHistory) { entry ->
                                        Column {
                                            Text("إنت قلت:", fontWeight = FontWeight.Bold)
                                            Text(entry.user, fontWeight = FontWeight.Medium)
                                            Spacer(Modifier.height(6.dp))
                                            Text("Assiliano تجاوبك:", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                            Text(entry.assistant)
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(18.dp))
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
                            enabled = draftText.isNotBlank()
                        ) { Text("ابعث رسالة") }
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = {
                                if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
                                    startListening()
                                else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            modifier = Modifier.fillMaxWidth().height(54.dp),
                            enabled = !listening
                        ) { Text(if (listening) "نسمع فيك..." else "🎙 احكي مع Assiliano") }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = { speak(answerText) }) { Text("🔊 عاود الجواب") }
                            OutlinedButton(onClick = {
                                heardText = "اضغط على الميكرو و احكي معايا."
                                answerText = "أنا Assiliano، صاحبتك الذكية."
                                draftText = ""
                                chatHistory.clear()
                                memory.edit().remove("last_user_message").remove("last_assistant_reply").remove("chat_history").apply()
                                statusText = "جاهزة"
                            }) { Text("مسح") }
                        }
                        Spacer(Modifier.height(18.dp))
                        Text("الوضع الحالي: أوامر أساسية تعمل دون إنترنت", style = MaterialTheme.typography.bodySmall)
                        Text("المحادثة الذكية عبر الإنترنت نضيفولها الربط الآمن في المرحلة القادمة.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }

    private fun loadChatHistory() {
        chatHistory.clear()
        val saved = memory.getString("chat_history", null)
        if (!saved.isNullOrBlank()) {
            try {
                val array = JSONArray(saved)
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    chatHistory.add(ChatMessage(item.optString("user"), item.optString("assistant")))
                }
            } catch (_: Exception) {
                chatHistory.clear()
            }
        }
        if (chatHistory.isEmpty() && heardText != "اضغط على الميكرو و احكي معايا.") {
            chatHistory.add(ChatMessage(heardText, answerText))
        }
    }

    private fun saveExchange(user: String, assistant: String) {
        chatHistory.add(ChatMessage(user, assistant))
        while (chatHistory.size > 50) chatHistory.removeAt(0)
        val array = JSONArray()
        chatHistory.forEach { entry ->
            array.put(JSONObject().put("user", entry.user).put("assistant", entry.assistant))
        }
        memory.edit()
            .putString("last_user_message", user)
            .putString("last_assistant_reply", assistant)
            .putString("chat_history", array.toString())
            .apply()
    }

    private fun sendTextMessage() {
        val message = draftText.trim()
        if (message.isEmpty()) return
        heardText = message
        answerText = offlineReply(message)
        draftText = ""
        saveExchange(heardText, answerText)
        statusText = "جاهزة"
        speak(answerText)
    }

    private fun startListening() {
        val recognizer = speechRecognizer ?: run { statusText = "خدمة التعرّف على الصوت غير متاحة."; return }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-TN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-TN")
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        try { recognizer.startListening(intent) }
        catch (_: Exception) { listening = false; statusText = "تعذّر تشغيل الميكروفون." }
    }

    private fun offlineReply(raw: String): String {
        val text = raw.lowercase(Locale("ar"))
        return when {
            text.contains("سلام") || text.contains("عسلامة") || text.contains("مرحبا") -> "عسلامة بيك! شنوة حوالك؟"
            text.contains("اسمك") || text.contains("شكون") -> "أنا Assiliano، صاحبتك الذكية."
            text.contains("وقت") || text.contains("ساعة") -> "الوقت توّا ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())}."
            text.contains("تاريخ") || text.contains("نهار") -> "اليوم ${SimpleDateFormat("EEEE، d MMMM yyyy", Locale("ar", "TN")).format(Date())}."
            text.contains("افتح الإعدادات") || text.contains("افتح الاعدادات") -> {
                try { startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) } catch (_: Exception) {}
                "باش نفتحلك إعدادات الهاتف."
            }
            text.contains("شكرا") || text.contains("يعطيك الصحة") -> "بالصحة! ديما موجودة معاك."
            else -> "سمعتك: «$raw». نجم نجاوبك على التحية والوقت والتاريخ وبعض الأوامر من غير إنترنت. للسؤال هذا نحتاج نفعّل الذكاء الاصطناعي عبر الإنترنت."
        }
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
        val tunisianFemale = arabicVoices.firstOrNull {
            it.locale.toLanguageTag().equals("ar-TN", true) &&
                listOf("female", "woman", "fem").any { marker -> it.name.contains(marker, ignoreCase = true) }
        }
        val arabicFemale = arabicVoices.firstOrNull {
            listOf("female", "woman", "fem").any { marker -> it.name.contains(marker, ignoreCase = true) }
        }
        val tunisianVoice = arabicVoices.firstOrNull {
            it.locale.toLanguageTag().equals("ar-TN", true)
        }
        val selectedVoice = tunisianFemale ?: arabicFemale ?: tunisianVoice ?: arabicVoices.firstOrNull()

        if (selectedVoice != null) {
            textToSpeech?.voice = selectedVoice
            textToSpeech?.setLanguage(selectedVoice.locale)
            statusText = if (selectedVoice.locale.toLanguageTag().equals("ar-TN", true)) {
                "الصوت التونسي متوفر"
            } else if (listOf("female", "woman", "fem").any { selectedVoice.name.contains(it, ignoreCase = true) }) {
                "اخترت صوت عربي نسائي. اللهجة التونسية تتوقف على الصوت المتوفر."
            } else {
                "اخترت صوت عربي متوفر في الهاتف. تنجم تبدلو من إعدادات الصوت."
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
