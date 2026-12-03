package com.sahbiai.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.sahbiai.app.ui.theme.SahbiAITheme
import java.util.Locale

private data class ChatMessage(val user: String, val assistant: String)

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false

    private var heardText by mutableStateOf("")
    private var answerText by mutableStateOf("عسلامة! أنا Assiliano.")
    private var listening by mutableStateOf(false)
    private var sending by mutableStateOf(false)
    private var statusText by mutableStateOf("")
    private var apiKeyDraft by mutableStateOf("")
    private var showSettings by mutableStateOf(false)
    private val chatHistory = mutableStateListOf<ChatMessage>()
    private val memory by lazy { getSharedPreferences("sahbi_local_memory", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        )

        apiKeyDraft = memory.getString("gemini_api_key", "") ?: ""
        loadChatHistory()
        textToSpeech = TextToSpeech(this, this)

        if (SpeechRecognizer.isRecognitionAvailable(this)) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    listening = true
                    statusText = "نسمع فيك..."
                }
                override fun onBeginningOfSpeech() {
                    statusText = "تفضّل، كمّل كلامك"
                }
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    listening = false
                    statusText = "نحلّل في كلامك..."
                }
                override fun onError(error: Int) {
                    listening = false
                    statusText = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "الميكروفون ما خدمش. تثبّت من الإذن."
                        SpeechRecognizer.ERROR_CLIENT -> "توقّف التسجيل. المس الشاشة وعاود."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "يلزم تسمح باستعمال الميكروفون."
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "الإنترنت أو خدمة التعرّف على الكلام فيها مشكل."
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "ما فهمتش الكلام. قرّب للتلفون وعاود."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "خدمة الصوت مشغولة. استنّى لحظة."
                        SpeechRecognizer.ERROR_SERVER -> "خدمة التعرّف على الصوت ما جاوبتش."
                        else -> "صار خطأ في التعرّف على الصوت. جرّب من جديد."
                    }
                }
                override fun onResults(results: Bundle?) {
                    listening = false
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (spoken.isNotBlank()) {
                        heardText = spoken
                        askGemini(spoken)
                    } else {
                        statusText = "ما وصلنيش كلام واضح. عاود جرّب."
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        } else {
            statusText = "التعرّف على الصوت غير متوفر في الهاتف."
        }

        setContent {
            SahbiAITheme {
                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) startListening()
                    else statusText = "لازم تسمح باستعمال الميكروفون."
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFFF7E8DC),
                                    Color(0xFFE8D6D0),
                                    Color(0xFFD9E6E3),
                                    Color(0xFFF4EDE4)
                                )
                            )
                        )
                ) {
                    Assiliano3DStage(modifier = Modifier.fillMaxSize())

                    // The screen itself is the only control: tap to talk, long-press for setup.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = {
                                        if (listening || sending) return@detectTapGestures
                                        if (memory.getString("gemini_api_key", "").isNullOrBlank()) {
                                            showSettings = true
                                        } else if (ContextCompat.checkSelfPermission(
                                                this@MainActivity,
                                                Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                        ) {
                                            startListening()
                                        } else {
                                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    onLongPress = {
                                        showSettings = true
                                    }
                                )
                            }
                    )

                    if (listening || sending || statusText.isNotBlank()) {
                        Text(
                            text = when {
                                listening -> "نسمع فيك..."
                                sending -> "نخمّم في إجابتك..."
                                else -> statusText
                            },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 30.dp, start = 20.dp, end = 20.dp),
                            color = Color(0xFF344054),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (showSettings) {
                        AlertDialog(
                            onDismissRequest = { showSettings = false },
                            title = { Text("ربط Assiliano بـ Gemini") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("حطّ مفتاح Gemini متاعك. يتحفظ في الهاتف فقط.")
                                    OutlinedTextField(
                                        value = apiKeyDraft,
                                        onValueChange = { apiKeyDraft = it },
                                        singleLine = true,
                                        label = { Text("Gemini API key") }
                                    )
                                    TextButton(
                                        onClick = {
                                            try {
                                                startActivity(
                                                    Intent(
                                                        Intent.ACTION_VIEW,
                                                        Uri.parse("https://aistudio.google.com/app/apikey")
                                                    )
                                                )
                                            } catch (_: Exception) {
                                                statusText = "ما نجمتش نفتح صفحة Google."
                                            }
                                        }
                                    ) {
                                        Text("الحصول على مفتاح مجاني")
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        saveApiKey()
                                        if (memory.getString("gemini_api_key", "").isNullOrBlank().not()) {
                                            showSettings = false
                                            speak("عسلامة، أنا Assiliano. المس الشاشة واحكي معايا.")
                                        }
                                    }
                                ) { Text("حفظ") }
                            },
                            dismissButton = {
                                TextButton(onClick = { showSettings = false }) { Text("إلغاء") }
                            }
                        )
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
        statusText = ""
    }

    private fun loadChatHistory() {
        chatHistory.clear()
        val saved = memory.getString("chat_history", null)
        if (!saved.isNullOrBlank()) {
            try {
                val array = org.json.JSONArray(saved)
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    chatHistory.add(
                        ChatMessage(item.optString("user"), item.optString("assistant"))
                    )
                }
            } catch (_: Exception) {
                chatHistory.clear()
            }
        }
    }

    private fun saveExchange(user: String, assistant: String) {
        chatHistory.add(ChatMessage(user, assistant))
        while (chatHistory.size > 40) chatHistory.removeAt(0)
        val array = org.json.JSONArray()
        chatHistory.forEach { entry ->
            array.put(
                org.json.JSONObject()
                    .put("user", entry.user)
                    .put("assistant", entry.assistant)
            )
        }
        memory.edit()
            .putString("last_user_message", user)
            .putString("last_assistant_reply", assistant)
            .putString("chat_history", array.toString())
            .apply()
    }

    private fun askGemini(message: String) {
        val apiKey = memory.getString("gemini_api_key", "").orEmpty()
        if (apiKey.isBlank()) {
            statusText = "يلزم إعداد مفتاح Gemini."
            showSettings = true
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
                    statusText = ""
                    speak(reply)
                }
            } catch (error: Exception) {
                runOnUiThread {
                    answerText = error.message ?: "صار مشكل في الاتصال. عاود جرّب."
                    sending = false
                    statusText = answerText
                    speak(answerText)
                }
            }
        }.start()
    }

    private fun startListening() {
        val recognizer = speechRecognizer ?: run {
            statusText = "خدمة التعرّف على الصوت غير متاحة."
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            // Standard Arabic is accepted by more Huawei speech providers than ar-TN.
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar")
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        try {
            recognizer.startListening(intent)
        } catch (_: Exception) {
            listening = false
            statusText = "تعذّر تشغيل الميكروفون."
        }
    }

    private fun speak(message: String) {
        val engine = textToSpeech
        if (!ttsReady || engine == null || message.isBlank()) {
            statusText = "الصوت مازال موش جاهز. تثبّت من محرّك تحويل النص إلى كلام."
            return
        }
        // Force audible speech output instead of relying on a possibly muted notification stream.
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }
        val result = engine.speak(message, TextToSpeech.QUEUE_FLUSH, params, "assiliano_reply")
        if (result == TextToSpeech.ERROR) {
            statusText = "محرك الصوت رفض تشغيل الكلام. افتح إعدادات الصوت وجرّب محرّك آخر."
        }
    }

    private fun requestArabicVoiceData() {
        statusText = "الصوت العربي ناقص. باش نفتح إعدادات تثبيت بيانات الصوت."
        try {
            startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
        } catch (_: Exception) {
            try {
                startActivity(Intent("com.android.settings.TTS_SETTINGS"))
            } catch (_: Exception) {
                statusText = "فعّل محرّك تحويل النص إلى كلام من إعدادات الهاتف."
            }
        }
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            ttsReady = false
            statusText = "تعذّر تشغيل محرّك النطق. فعّل محرّك تحويل النص إلى كلام في إعدادات Huawei."
            return
        }

        val engine = textToSpeech ?: run {
            statusText = "محرّك الصوت غير متاح."
            return
        }
        engine.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )

        // Prefer a supported Arabic locale; never mark TTS ready if the engine rejected it.
        var languageResult = engine.setLanguage(Locale("ar"))
        if (languageResult < TextToSpeech.LANG_AVAILABLE) {
            val arabicVoice = engine.voices.orEmpty().firstOrNull {
                it.locale.language.equals("ar", ignoreCase = true)
            }
            if (arabicVoice != null) {
                engine.voice = arabicVoice
                languageResult = engine.setLanguage(arabicVoice.locale)
            }
        }

        if (languageResult < TextToSpeech.LANG_AVAILABLE) {
            ttsReady = false
            requestArabicVoiceData()
            return
        }

        engine.setSpeechRate(0.94f)
        engine.setPitch(1.04f)
        ttsReady = true
        statusText = ""
        speak("عسلامة، أنا Assiliano. المس الشاشة واحكي معايا.")
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        super.onDestroy()
    }
}
