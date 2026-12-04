package com.sahbiai.app

import android.Manifest
import android.app.AlertDialog
import android.text.InputType
import android.widget.EditText
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebChromeClient
import android.webkit.JavascriptInterface
import android.speech.tts.UtteranceProgressListener
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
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
import androidx.compose.ui.viewinterop.AndroidView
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
    private var avatarWebView: WebView? = null
    private var requestMicPermission: (() -> Unit)? = null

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
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        )
        heardText = memory.getString("last_user_message", "اضغط على الميكرو واحكي معايا.") ?: "اضغط على الميكرو واحكي معايا."
        answerText = memory.getString("last_assistant_reply", "عسلامة! أنا صاحبي، مساعدك الذكي بالتونسي.") ?: "عسلامة! أنا صاحبي."
        apiKeyDraft = memory.getString("gemini_api_key", "") ?: ""
        loadChatHistory()
        textToSpeech = TextToSpeech(this, this)

        if (SpeechRecognizer.isRecognitionAvailable(this)) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { listening = true; statusText = "نسمع فيك..."; updateAvatarStatus(statusText) }
                override fun onBeginningOfSpeech() { statusText = "تفضّل، كمّل كلامك"; updateAvatarStatus(statusText) }
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { listening = false; statusText = "نحلّل في كلامك..."; updateAvatarStatus(statusText) }
                override fun onError(error: Int) { listening = false; statusText = "ما سمعتكش مليح. عاود جرّب."; updateAvatarStatus(statusText) }
                override fun onResults(results: Bundle?) {
                    listening = false
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    if (spoken.isNotBlank()) {
                        heardText = spoken
                        avatarWebView?.evaluateJavascript("window.setUserText(${org.json.JSONObject.quote(spoken)})", null)
                        askGemini(spoken)
                    } else statusText = "ما وصلنيش كلام واضح. عاود جرّب."
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        } else statusText = "التعرّف على الصوت غير متوفر في الهاتف"

        setContent {
            SahbiAITheme {
                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) startListening()
                    else { statusText = "لازم تسمح باستعمال الميكروفون."; updateAvatarStatus(statusText) }
                }
                requestMicPermission = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        WebView(context).apply {
                            setBackgroundColor(android.graphics.Color.rgb(23, 13, 44))
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = true
                            settings.allowContentAccess = true
                            settings.allowFileAccessFromFileURLs = true
                            settings.allowUniversalAccessFromFileURLs = true
                            settings.mediaPlaybackRequiresUserGesture = true
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView, url: String) {
                                    avatarWebView = view
                                    view.evaluateJavascript("window.setAssistantText(${org.json.JSONObject.quote(answerText)})", null)
                                    view.evaluateJavascript("window.setStatus(${org.json.JSONObject.quote(statusText)})", null)
                                }
                            }
                            addJavascriptInterface(AvatarBridge(), "Sahbi")
                            setLayerType(View.LAYER_TYPE_HARDWARE, null)
                            avatarWebView = this
                            loadUrl("file:///android_asset/assiliano.html")
                        }
                    },
                    update = { avatarWebView = it }
                )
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
            answerText = "يلزمني مفتاح Gemini باش نجاوبك. افتح إعدادات التطبيق وأضف المفتاح أول مرة."
            avatarWebView?.evaluateJavascript("window.setAssistantText(${org.json.JSONObject.quote(answerText)})", null)
            statusText = "يلزم إعداد مفتاح Gemini"
            updateAvatarStatus(statusText)
            speak(answerText)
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
                    avatarWebView?.evaluateJavascript("window.setAssistantText(${org.json.JSONObject.quote(reply)})", null)
                    saveExchange(message, reply)
                    sending = false
                    statusText = "موجود معاك"
                    updateAvatarStatus(statusText)
                    speak(reply)
                }
            } catch (error: Exception) {
                runOnUiThread {
                    answerText = error.message ?: "صار مشكل في الاتصال. عاود جرّب."
                    avatarWebView?.evaluateJavascript("window.setAssistantText(${org.json.JSONObject.quote(answerText)})", null)
                    sending = false
                    statusText = "ما نجّمش نتصل بـ Gemini"
                    updateAvatarStatus(statusText)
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

    private fun updateAvatarStatus(value: String) {
        avatarWebView?.evaluateJavascript("window.setStatus(${org.json.JSONObject.quote(value)})", null)
    }

    private inner class AvatarBridge {
        @JavascriptInterface fun sendText(text: String) {
            runOnUiThread {
                val message = text.trim()
                if (message.isNotEmpty() && !sending) {
                    heardText = message
                    askGemini(message)
                }
            }
        }

        @JavascriptInterface fun startListening() {
            runOnUiThread {
                if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    this@MainActivity.startListening()
                } else {
                    requestMicPermission?.invoke()
                }
            }
        }

        @JavascriptInterface fun openSettings() {
            runOnUiThread {
                val keyInput = EditText(this@MainActivity).apply {
                    hint = "Gemini API key"
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                    setText(memory.getString("gemini_api_key", "").orEmpty())
                }
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("إعداد Assiliano")
                    .setMessage("حط مفتاح Gemini باش Assiliano تنجم تجاوبك.")
                    .setView(keyInput)
                    .setNegativeButton("إلغاء", null)
                    .setPositiveButton("حفظ") { _, _ ->
                        val key = keyInput.text.toString().trim()
                        if (key.isNotBlank()) {
                            memory.edit().putString("gemini_api_key", key).apply()
                            statusText = "تحفظ المفتاح. Assiliano حاضرة!"
                            updateAvatarStatus(statusText)
                        }
                    }
                    .show()
            }
        }
    }


    private fun speak(message: String) {
        if (ttsReady) {
            avatarWebView?.evaluateJavascript("window.setSpeaking(true)", null)
            textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) { runOnUiThread { avatarWebView?.evaluateJavascript("window.setSpeaking(false)", null) } }
                override fun onError(utteranceId: String?) { runOnUiThread { avatarWebView?.evaluateJavascript("window.setSpeaking(false)", null) } }
            })
            textToSpeech?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "sahbi_reply")
        }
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
        speak("عسلامة، أنا Assiliano. كي تحب تحكي معايا، المس الشاشة واحكي.")
    }

    override fun onDestroy() {
        avatarWebView?.apply { stopLoading(); removeJavascriptInterface("Sahbi"); destroy() }
        avatarWebView = null
        speechRecognizer?.destroy()
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        super.onDestroy()
    }
}
