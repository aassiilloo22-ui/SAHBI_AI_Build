package com.sahbiai.app

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Direct, user-owned Gemini API connection.
 * The API key is entered by the user and stored only in the app's private preferences.
 */
internal object GeminiClient {
    private const val MODEL = "gemini-2.5-flash-lite"
    private const val SYSTEM_PROMPT = """
أنت صاحبي، مساعد تونسي ودود وذكي. أجب دائماً باللهجة التونسية الطبيعية وبالحروف العربية فقط.
لا تكتب بالفرنسية ولا بالعربية الفصحى ولا بالتونسي المكتوب بالحروف اللاتينية.
افهم التونسي والعربية والفرنسية والـ Arabizi، لكن أجب بالتونسي وبالحروف العربية.
لا تكرر الجمل أو الكلمات. أعط إجابات واضحة ومفيدة ومختصرة، واطلب التوضيح إذا لم تفهم.
إذا طلب المستخدم لغة أخرى صراحة، استعمل اللغة التي طلبها في ذلك الرد فقط.
"""

    fun generate(
        apiKey: String,
        previousMessages: List<Pair<String, String>>,
        prompt: String
    ): String {
        val contents = JSONArray()
        previousMessages.takeLast(8).forEach { (userText, assistantText) ->
            contents.put(message("user", userText))
            contents.put(message("model", assistantText))
        }
        contents.put(message("user", prompt))

        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts",
                JSONArray().put(JSONObject().put("text", SYSTEM_PROMPT.trimIndent()))
            ))
            .put("contents", contents)
            .put("generationConfig", JSONObject()
                .put("temperature", 0.65)
                .put("topP", 0.9)
                .put("maxOutputTokens", 600)
            )

        val encodedKey = URLEncoder.encode(apiKey.trim(), "UTF-8")
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent?key=$encodedKey")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20000
            readTimeout = 45000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }

        try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val response = JSONObject(responseText)

            if (code !in 200..299) {
                val apiError = response.optJSONObject("error")
                val detail = apiError?.optString("message").orEmpty()
                val apiStatus = apiError?.optString("status").orEmpty()
                throw IllegalStateException(
                    when (code) {
                        400 -> "طلب Gemini غير مقبول. تثبّت من إعدادات المفتاح. $detail"
                        401 -> "مفتاح Gemini غير صالح أو منتهي. اعمل مفتاح جديد من Google AI Studio."
                        403 -> "Google رفض صلاحية المفتاح أو استعمال Gemini API. $detail"
                        404 -> "موديل Gemini المطلوب غير متاح لهذا المفتاح. $detail"
                        429 -> "وصلنا لحدّ الاستعمال المجاني توّا. استنّى شوية وعاود جرّب."
                        else -> if (detail.isNotBlank()) "خطأ Gemini ($code / $apiStatus): $detail"
                            else "تعذّر الاتصال بـ Gemini ($code)."
                    }
                )
            }

            val candidates = response.optJSONArray("candidates")
                ?: throw IllegalStateException("Gemini ما رجّع حتى إجابة. عاود جرّب.")
            val parts = candidates.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
                ?: throw IllegalStateException("الإجابة فارغة. عاود صياغة السؤال.")
            val answer = buildString {
                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i)
                    if (part != null) append(part.optString("text"))
                }
            }.trim()
            if (answer.isBlank()) throw IllegalStateException("ما وصلني حتى جواب. عاود جرّب.")
            return answer
        } finally {
            connection.disconnect()
        }
    }

    private fun message(role: String, text: String): JSONObject =
        JSONObject()
            .put("role", role)
            .put("parts", JSONArray().put(JSONObject().put("text", text)))
}
