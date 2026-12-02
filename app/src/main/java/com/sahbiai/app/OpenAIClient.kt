package com.sahbiai.app

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal object OpenAIClient {
    private const val MODEL = "gpt-6.2-astra"
    private const val ENDPOINT = "https://api.openai.com/v1/responses"

    private const val SYSTEM_PROMPT = """
أنت Assiliano، صاحبة المستخدم ومساعدته الشخصية داخل تطبيق Sahbi AI.
تكلّم مع المستخدم باللهجة التونسية الطبيعية وبالحروف العربية، وبأسلوب دافئ وذكي وخفيف الظل.
افهم التونسي والعربية والفرنسية والإنجليزية والـ Arabizi والأخطاء الإملائية، وأجب بالتونسي إلا إذا طلب لغة أخرى.
لا تدّعِ أنك إنسان أو أن لديك مشاعر بشرية حقيقية؛ عبّر عن التعاطف والاهتمام بطريقة طبيعية.
استعمل سياق المحادثة السابقة لفهم عبارات مثل: كمل، واصل، كيف قلنا قبل، وما تطلبش إعادة معلومات سبق ذكرها في السياق.
كن صريحة بشأن حدودك: لا تدّعي أنك نفذت اتصالاً أو أرسلت رسالة أو سجلت صوتاً أو تحكمت في الهاتف إلا إذا أكدت أدوات التطبيق نجاح ذلك.
لا تخترع معلومات شخصية عن المستخدم، ولا تكشف معلوماته للآخرين.
لا تكرر الجمل أو الكلمات. أعط إجابات واضحة ومفيدة ومختصرة.
إذا طلب المستخدم لغة أخرى صراحة، استعمل اللغة التي طلبها في ذلك الرد فقط.
    """

    fun generate(apiKey: String, previousMessages: List<Pair<String, String>>, prompt: String): String {
        val input = JSONArray()
        previousMessages.takeLast(8).forEach { (userText, assistantText) ->
            input.put(JSONObject().put("role", "user").put("content", userText))
            input.put(JSONObject().put("role", "assistant").put("content", assistantText))
        }
        input.put(JSONObject().put("role", "user").put("content", prompt))
        val body = JSONObject()
            .put("model", MODEL)
            .put("instructions", SYSTEM_PROMPT.trimIndent())
            .put("input", input)
            .put("max_output_tokens", 700)
        val connection = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20000
            readTimeout = 60000
            doOutput = true
            setRequestProperty("Authorization", "Bearer " + apiKey.trim())
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val response = JSONObject(responseText)
            if (code !in 200..299) {
                val detail = response.optJSONObject("error")?.optString("message").orEmpty()
                val message = when (code) {
                    400 -> "طلب OpenAI موش مقبول: " + detail.ifBlank { "تثبّت من الموديل أو صيغة الطلب." }
                    401, 403 -> "مفتاح OpenAI موش صحيح أو ما عندوش صلاحية. تثبّت من المفتاح."
                    429 -> "وصلنا لحدّ استعمال OpenAI أو الرصيد غير كافي. تثبّت من الفوترة والحدود."
                    else -> if (detail.isNotBlank()) "صار مشكل من OpenAI: " + detail else "تعذّر الاتصال بـ OpenAI (" + code + ")."
                }
                throw IllegalStateException(message)
            }
            val output = response.optJSONArray("output") ?: throw IllegalStateException("OpenAI ما رجّع حتى إجابة.")
            val answer = buildString {
                for (i in 0 until output.length()) {
                    val item = output.optJSONObject(i) ?: continue
                    if (item.optString("type") != "message") continue
                    val content = item.optJSONArray("content") ?: continue
                    for (j in 0 until content.length()) {
                        val part = content.optJSONObject(j) ?: continue
                        if (part.optString("type") == "output_text") append(part.optString("text"))
                    }
                }
            }.trim()
            if (answer.isBlank()) throw IllegalStateException("إجابة ChatGPT فارغة. عاود جرّب.")
            return answer
        } finally {
            connection.disconnect()
        }
    }
}
